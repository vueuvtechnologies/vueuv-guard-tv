package com.vueuv.guardtv

import android.app.*
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.webkit.WebView
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/**
 * Connects to a Guard box's LAN push feed (SSE at /events) and, on each driveway alert, pops a
 * WebView card on the right edge: the snapshot photo first, then the ~30s live clip, then it closes.
 * Everything stays on the local network — the box relays the camera, so no credentials reach here.
 */
class OverlayService : Service() {

    private val handler = Handler(Looper.getMainLooper())
    private var card: View? = null
    private lateinit var wm: WindowManager
    @Volatile private var running = true
    private var thread: Thread? = null

    private val PORT = 8787
    private val CARD_MS = 34_000L   // photo (~4s) then live (~30s)

    override fun onCreate() {
        super.onCreate()
        wm = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        startForeground(1, buildNotification())
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == "TEST") {
            showCard(sampleHtml(), 10_000L)
            return START_STICKY
        }
        val sp = getSharedPreferences("guardtv", MODE_PRIVATE)
        val ip = sp.getString("ip", null)
        val code = sp.getString("code", "") ?: ""
        if (ip.isNullOrBlank()) { stopSelf(); return START_NOT_STICKY }
        if (thread == null) {
            running = true
            thread = Thread { listen(ip, code) }.also { it.start() }
        }
        return START_STICKY
    }

    // ---- SSE listener (reconnects on drop) ----
    private fun listen(ip: String, code: String) {
        val base = "http://$ip:$PORT"
        val eventsUrl = if (code.isBlank()) "$base/events" else "$base/events?t=$code"
        while (running) {
            try {
                val c = URL(eventsUrl).openConnection() as HttpURLConnection
                c.connectTimeout = 5000; c.readTimeout = 0
                c.setRequestProperty("Accept", "text/event-stream")
                val reader = c.inputStream.bufferedReader()
                var line = reader.readLine()
                while (running && line != null) {
                    if (line.startsWith("data:")) {
                        val json = line.substring(5).trim()
                        if (json.isNotEmpty()) onAlert(base, json)
                    }
                    line = reader.readLine()
                }
                reader.close()
            } catch (e: Exception) {
                // box asleep / network blip — wait and retry
            }
            if (running) try { Thread.sleep(3000) } catch (_: InterruptedException) {}
        }
    }

    private fun onAlert(base: String, json: String) {
        try {
            val o = JSONObject(json)
            val zone = o.optString("zone", "")
            val head = o.optString("headline", "")
            val line = o.optString("line", "")
            val snap = o.optString("snap", "").let { if (it.isBlank()) "" else base + it }
            val live = o.optString("live", "").let { if (it.isBlank()) "" else base + it }
            handler.post { showCard(cardHtml(zone, head, line, snap, live), CARD_MS) }
        } catch (_: Exception) {}
    }

    // ---- overlay card ----
    private fun overlayType(): Int =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O)
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        else @Suppress("DEPRECATION") WindowManager.LayoutParams.TYPE_PHONE

    private fun dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()

    private fun showCard(html: String, durationMs: Long) {
        removeCard()
        val web = WebView(this).apply {
            setBackgroundColor(Color.TRANSPARENT)
            settings.javaScriptEnabled = true
            settings.mediaPlaybackRequiresUserGesture = false
            settings.loadWithOverviewMode = false
            isFocusable = false; isFocusableInTouchMode = false
            loadDataWithBaseURL(null, html, "text/html", "utf-8", null)
        }
        val lp = WindowManager.LayoutParams(
            dp(320), dp(268),
            overlayType(),
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.END or Gravity.TOP
            x = dp(24); y = dp(40)
        }
        try {
            wm.addView(web, lp); card = web
            handler.postDelayed({ removeCard() }, durationMs)
        } catch (e: Exception) {
            android.widget.Toast.makeText(this, "Overlay blocked by the system", android.widget.Toast.LENGTH_LONG).show()
        }
    }

    private fun removeCard() {
        card?.let {
            try { wm.removeView(it) } catch (_: Exception) {}
            try { (it as? WebView)?.destroy() } catch (_: Exception) {}
        }
        card = null
    }

    // ---- card markup ----
    private fun esc(s: String) = s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
        .replace("\"", "&quot;")

    private fun cardHtml(zone: String, head: String, line: String, snap: String, live: String): String {
        val lineHtml = if (line.isBlank()) "" else "<div class=line>${esc(line)}</div>"
        return """
<!DOCTYPE html><html><head><meta name="viewport" content="width=320">
<style>
 html,body{margin:0;background:transparent}
 *{font-family:sans-serif;-webkit-user-select:none}
 .card{width:300px;background:rgba(11,18,32,.96);border:2px solid #E11D48;border-radius:16px;overflow:hidden}
 .wrap{position:relative;width:300px;height:170px;background:#131c28}
 .media{width:300px;height:170px;object-fit:cover;display:block}
 .badge{position:absolute;top:8px;left:8px;background:#E11D48;color:#fff;font-size:11px;font-weight:bold;
        padding:2px 7px;border-radius:5px;display:none}
 .t{padding:9px 13px 12px}
 .zone{color:#9FB0C3;font-size:13px;letter-spacing:.3px}
 .head{color:#fff;font-size:18px;font-weight:600;margin-top:2px}
 .line{color:#C9D3DF;font-size:13px;margin-top:3px}
</style></head><body>
 <div class="card">
   <div class="wrap">
     <span class="badge" id="badge">● LIVE</span>
     <img class="media" id="media" src="${esc(snap)}">
   </div>
   <div class="t">
     <div class="zone">${esc(zone)}</div>
     <div class="head">${esc(head)}</div>
     $lineHtml
   </div>
 </div>
 <script>
   var live="${esc(live)}";
   if(live){ setTimeout(function(){
     document.getElementById('media').src=live;
     document.getElementById('badge').style.display='inline-block';
   }, 4000); }
 </script>
</body></html>""".trimIndent()
    }

    private fun sampleHtml() = cardHtml("Driveway", "Vehicle parked", "test card — box not required", "", "")

    private fun buildNotification(): Notification {
        val chId = "guardtv"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val ch = NotificationChannel(chId, "Guard TV", NotificationManager.IMPORTANCE_LOW)
            (getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager).createNotificationChannel(ch)
        }
        val b = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O)
            Notification.Builder(this, chId) else @Suppress("DEPRECATION") Notification.Builder(this)
        return b.setContentTitle("Guard TV")
            .setContentText("Watching for driveway alerts")
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .build()
    }

    override fun onDestroy() {
        running = false
        thread?.interrupt()
        handler.removeCallbacksAndMessages(null)
        removeCard()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}

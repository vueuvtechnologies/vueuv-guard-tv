package com.vueuv.guardtv

import android.app.*
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.TextView

/**
 * Foreground service that pops a sample "Guard alert" card on the right edge every ~12s for ~6s, so
 * you can leave this app, open Netflix/live TV, and see whether the overlay appears over the video.
 */
class OverlayService : Service() {

    private val handler = Handler(Looper.getMainLooper())
    private var card: View? = null
    private lateinit var wm: WindowManager
    private var count = 0

    private val tick = object : Runnable {
        override fun run() {
            showCard()
            handler.postDelayed({ removeCard() }, 6000)   // visible 6s
            handler.postDelayed(this, 12000)               // repeat every 12s
        }
    }

    override fun onCreate() {
        super.onCreate()
        wm = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        startForeground(1, buildNotification())
        handler.post(tick)
    }

    private fun buildNotification(): Notification {
        val chId = "guardtv"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val ch = NotificationChannel(chId, "Guard TV", NotificationManager.IMPORTANCE_LOW)
            (getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager).createNotificationChannel(ch)
        }
        val b = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O)
            Notification.Builder(this, chId) else @Suppress("DEPRECATION") Notification.Builder(this)
        return b.setContentTitle("Guard TV test running")
            .setContentText("Showing a test card every 12s")
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .build()
    }

    private fun overlayType(): Int =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O)
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        else @Suppress("DEPRECATION") WindowManager.LayoutParams.TYPE_PHONE

    private fun dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()

    private fun showCard() {
        if (card != null) return
        count++
        val bg = GradientDrawable().apply {
            setColor(Color.parseColor("#F20B1220")); cornerRadius = dp(14).toFloat()
            setStroke(dp(2), Color.parseColor("#E11D48"))
        }
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = bg
            setPadding(dp(14), dp(12), dp(14), dp(12))
        }
        // a stand-in "photo": a solid block (the real app puts the alert snapshot here)
        val photo = View(this).apply {
            background = GradientDrawable().apply { setColor(Color.parseColor("#1B2430")); cornerRadius = dp(8).toFloat() }
        }
        box.addView(photo, LinearLayout.LayoutParams(dp(220), dp(124)))
        box.addView(TextView(this).apply {
            text = "Driveway"; setTextColor(Color.parseColor("#9FB0C3")); textSize = 13f
            setPadding(0, dp(8), 0, 0)
        })
        box.addView(TextView(this).apply {
            text = "Vehicle parked  ·  test #$count"; setTextColor(Color.WHITE); textSize = 17f
        })

        val lp = WindowManager.LayoutParams(
            dp(250), WindowManager.LayoutParams.WRAP_CONTENT,
            overlayType(),
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            android.graphics.PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.END or Gravity.CENTER_VERTICAL
            x = dp(24); y = 0
        }
        try {
            wm.addView(box, lp); card = box
        } catch (e: Exception) {
            android.widget.Toast.makeText(this, "Overlay blocked by the system", android.widget.Toast.LENGTH_LONG).show()
        }
    }

    private fun removeCard() {
        card?.let { try { wm.removeView(it) } catch (_: Exception) {} }
        card = null
    }

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        removeCard()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}

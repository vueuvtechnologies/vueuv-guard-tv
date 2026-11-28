package com.vueuv.guardtv

import android.content.Intent
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.text.InputType
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import java.net.HttpURLConnection
import java.net.URL

/**
 * Vueuv Guard TV. Pairs this Fire TV to a Guard box on the same network, then an overlay card
 * (photo + text, then a ~30s live clip) pops over whatever's playing when the box fires a
 * driveway alert. Overlay permission on Fire TV is granted once per stick via ADB.
 */
class MainActivity : AppCompatActivity() {

    private lateinit var ipField: EditText
    private lateinit var codeField: EditText
    private lateinit var status: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val sp = getSharedPreferences("guardtv", MODE_PRIVATE)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.parseColor("#0B1220"))
            setPadding(80, 70, 80, 70)
        }
        fun label(text: String, size: Float, color: String) = TextView(this).apply {
            this.text = text; textSize = size; setTextColor(Color.parseColor(color)); setPadding(0, 8, 0, 8)
        }

        root.addView(label("Vueuv Guard TV", 26f, "#FFFFFF"))
        root.addView(label("Enter your Guard box's IP address, then Save & Connect. " +
            "When the box sees a vehicle in the driveway, a card pops here with the photo, then ~30s live.",
            16f, "#C9D3DF"))

        ipField = EditText(this).apply {
            setText(sp.getString("ip", "192.168.1."))
            hint = "Box IP (e.g. 192.168.1.40)"
            inputType = InputType.TYPE_CLASS_PHONE
            setTextColor(Color.WHITE); textSize = 20f
            isFocusable = true; isFocusableInTouchMode = true
        }
        root.addView(ipField, ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))

        codeField = EditText(this).apply {
            setText(sp.getString("code", ""))
            hint = "Pairing code (leave blank if none)"
            inputType = InputType.TYPE_CLASS_TEXT
            setTextColor(Color.WHITE); textSize = 20f
            isFocusable = true; isFocusableInTouchMode = true
        }
        root.addView(codeField, ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))

        val canDraw = Build.VERSION.SDK_INT < Build.VERSION_CODES.M || Settings.canDrawOverlays(this)
        status = label(
            if (canDraw) "Overlay permission: granted ✓" else "Overlay permission: not reported — will try anyway",
            15f, if (canDraw) "#34D399" else "#F59E0B")
        root.addView(status)

        val save = Button(this).apply {
            text = "Save & Connect"
            isFocusable = true; isFocusableInTouchMode = true
            setOnClickListener {
                val ip = ipField.text.toString().trim()
                if (ip.isEmpty()) { toast("Enter the box IP first"); return@setOnClickListener }
                sp.edit().putString("ip", ip).putString("code", codeField.text.toString().trim()).apply()
                startSvc(null)
                toast("Connecting to $ip…")
                probe(ip)
            }
        }
        val test = Button(this).apply {
            text = "Show test card"
            isFocusable = true
            setOnClickListener { startSvc("TEST"); toast("Test card on the right…") }
        }
        val stop = Button(this).apply {
            text = "Stop"
            isFocusable = true
            setOnClickListener { stopService(Intent(this@MainActivity, OverlayService::class.java)); toast("Stopped") }
        }
        root.addView(save, ViewGroup.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        root.addView(test, ViewGroup.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        root.addView(stop, ViewGroup.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        setContentView(root)
        save.requestFocus()
    }

    private fun startSvc(action: String?) {
        val i = Intent(this, OverlayService::class.java)
        if (action != null) i.action = action
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) startForegroundService(i) else startService(i)
    }

    /** Hit /hello so the user sees the box name and knows pairing worked. */
    private fun probe(ip: String) {
        Thread {
            val msg = try {
                val c = URL("http://$ip:8787/hello").openConnection() as HttpURLConnection
                c.connectTimeout = 3000; c.readTimeout = 3000
                val body = c.inputStream.bufferedReader().readText()
                val name = Regex("\"box\"\\s*:\\s*\"([^\"]*)\"").find(body)?.groupValues?.get(1) ?: "box"
                "Connected to \"$name\" ✓  Waiting for driveway alerts."
            } catch (e: Exception) {
                "Could not reach $ip:8787 — check the box is on and the IP is right."
            }
            runOnUiThread { status.text = msg }
        }.start()
    }

    private fun toast(s: String) = Toast.makeText(this, s, Toast.LENGTH_SHORT).show()
}

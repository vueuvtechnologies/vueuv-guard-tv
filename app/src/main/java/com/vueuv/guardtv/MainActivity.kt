package com.vueuv.guardtv

import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.view.ViewGroup
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity

/**
 * Test harness: proves whether a draw-over-other-apps overlay actually shows on THIS Fire TV stick,
 * including over Netflix / live TV. No Guard data yet — just a sample card on the right every few
 * seconds while the service runs. If the card appears over your video, the real version will too.
 */
class MainActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.parseColor("#0B1220"))
            setPadding(80, 80, 80, 80)
        }
        fun label(text: String, size: Float, color: String) = TextView(this).apply {
            this.text = text; textSize = size; setTextColor(Color.parseColor(color)); setPadding(0, 10, 0, 10)
        }
        root.addView(label("Vueuv Guard TV — overlay test", 26f, "#FFFFFF"))
        root.addView(label(
            "1) Allow \"display over other apps\" when asked.\n" +
            "2) Press Start. A red test card should appear on the right every ~12s.\n" +
            "3) Press Home, open Netflix or live TV, and watch the right edge.\n" +
            "If the card shows over your video, we can build the real one.", 18f, "#C9D3DF"))

        val start = Button(this).apply {
            text = "Start test overlay"
            isFocusable = true; isFocusableInTouchMode = true
            setOnClickListener { ensurePermissionThenStart() }
        }
        val stop = Button(this).apply {
            text = "Stop"
            isFocusable = true
            setOnClickListener { stopService(Intent(this@MainActivity, OverlayService::class.java)) }
        }
        root.addView(start, ViewGroup.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        root.addView(stop, ViewGroup.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        setContentView(root)
        start.requestFocus()
    }

    private fun canOverlay(): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.M || Settings.canDrawOverlays(this)

    private fun ensurePermissionThenStart() {
        if (!canOverlay()) {
            try {
                startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
            } catch (e: Exception) {
                startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION))
            }
            return
        }
        val i = Intent(this, OverlayService::class.java)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) startForegroundService(i) else startService(i)
    }

    override fun onResume() {
        super.onResume()
        if (canOverlay()) ensurePermissionThenStart()   // auto-start once permission is granted
    }
}

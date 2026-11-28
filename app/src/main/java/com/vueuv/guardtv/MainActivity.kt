package com.vueuv.guardtv

import android.content.Intent
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.ViewGroup
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity

/**
 * Overlay test for Fire TV. Fire TV has no "draw over other apps" settings screen, so we do NOT send
 * the user there (that just loops). We try to show the overlay directly — on Fire TV the permission is
 * usually granted to sideloaded apps at install. If the card shows, the real version will work too.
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
            "Press Start. A red test card should appear on the right every ~12s.\n" +
            "Then press Home, open Netflix / live TV, and watch the right edge.\n" +
            "If the card shows over your video, we can build the real one.", 18f, "#C9D3DF"))

        val canDraw = Build.VERSION.SDK_INT < Build.VERSION_CODES.M || Settings.canDrawOverlays(this)
        root.addView(label(
            if (canDraw) "Overlay permission: granted ✓" else "Overlay permission: not reported — trying anyway",
            15f, if (canDraw) "#34D399" else "#F59E0B"))

        val start = Button(this).apply {
            text = "Start test overlay"
            isFocusable = true; isFocusableInTouchMode = true
            setOnClickListener {
                val i = Intent(this@MainActivity, OverlayService::class.java)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) startForegroundService(i) else startService(i)
                Toast.makeText(this@MainActivity, "Watch the right edge…", Toast.LENGTH_SHORT).show()
            }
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
}

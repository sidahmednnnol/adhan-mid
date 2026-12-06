package com.me.adhan

import android.app.Activity
import android.app.AlarmManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import java.text.SimpleDateFormat
import java.util.Locale

class MainActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        if (Build.VERSION.SDK_INT >= 33) {
            requestPermissions(arrayOf("android.permission.POST_NOTIFICATIONS"), 1)
        }

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(40, 80, 40, 40)
            layoutDirection = View.LAYOUT_DIRECTION_RTL
        }
        val info = TextView(this).apply { textSize = 18f }

        fun button(text: String, action: () -> Unit) = Button(this).apply {
            this.text = text
            setOnClickListener { action() }
            root.addView(this)
        }

        root.addView(info)

        button("1) السماح بالمنبهات الدقيقة") {
            if (Build.VERSION.SDK_INT >= 31) {
                startActivity(
                    Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM)
                        .setData(Uri.parse("package:$packageName"))
                )
            }
        }
        button("2) استثناء من توفير البطارية") {
            startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
        }
        button("3) تشغيل الجدولة الآن") {
            Scheduler.scheduleNext(this)
            refresh(info)
        }
        button("تجربة الأذان الآن") {
            startForegroundService(Intent(this, AdhanService::class.java))
        }

        setContentView(ScrollView(this).apply { addView(root) })

        Scheduler.scheduleNext(this)
        refresh(info)
    }

    private fun refresh(tv: TextView) {
        val fmt = SimpleDateFormat("EEEE HH:mm", Locale("ar"))
        val lines = Scheduler.upcoming().take(5).joinToString("\n\n") {
            "${it.first}\n${fmt.format(it.second)}"
        }
        tv.text = "الأذان القادم:\n\n$lines"
    }
}


package com.me.adhan

import android.app.*
import android.content.*
import android.content.pm.ServiceInfo
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.MediaPlayer
import android.os.Build
import android.os.IBinder
import com.batoulapps.adhan.*
import com.batoulapps.adhan.data.DateComponents
import java.util.Date

object Scheduler {
    // الجزائر العاصمة
    private val coords = Coordinates(36.7538, 3.0588)

    val labels = listOf(
        "منتصف الفجر ↔ الشروق",
        "منتصف الشروق ↔ الظهر",
        "منتصف الظهر ↔ العصر",
        "منتصف العصر ↔ المغرب",
        "منتصف المغرب ↔ العشاء"
    )

    fun midpoints(date: Date): List<Long> {
        val params = CalculationMethod.MUSLIM_WORLD_LEAGUE.parameters
        params.madhab = Madhab.SHAFI // العصر بالظل المفرد (المعتمد في الجزائر)
        val p = PrayerTimes(coords, DateComponents.from(date), params)
        val t = listOf(p.fajr, p.sunrise, p.dhuhr, p.asr, p.maghrib, p.isha).map { it.time }
        return t.zipWithNext { a, b -> (a + b) / 2 }
    }

    /** قائمة (الاسم، الوقت) القادمة */
    fun upcoming(): List<Pair<String, Long>> {
        val now = System.currentTimeMillis()
        val d1 = Date(now)
        val d2 = Date(now + 24L * 3600 * 1000)
        val all = midpoints(d1).mapIndexed { i, t -> labels[i] to t } +
                  midpoints(d2).mapIndexed { i, t -> labels[i] to t }
        return all.filter { it.second > now }
    }

    fun scheduleNext(ctx: Context) {
        val next = upcoming().first().second
        val am = ctx.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        if (Build.VERSION.SDK_INT >= 31 && !am.canScheduleExactAlarms()) return
        val pi = PendingIntent.getBroadcast(
            ctx, 0, Intent(ctx, AdhanReceiver::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, next, pi)
    }
}

class AdhanReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent) {
        ctx.startForegroundService(Intent(ctx, AdhanService::class.java))
        Scheduler.scheduleNext(ctx)
    }
}

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent) {
        Scheduler.scheduleNext(ctx)
    }
}

class AdhanService : Service() {
    private var mp: MediaPlayer? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val channel = "adhan"
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel(channel, "الأذان", NotificationManager.IMPORTANCE_LOW)
        )
        val n = Notification.Builder(this, channel)
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setContentTitle("الأذان")
            .build()
        if (Build.VERSION.SDK_INT >= 29) {
            startForeground(1, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK)
        } else {
            startForeground(1, n)
        }

        mp?.release()
        val attrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_ALARM)
            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
            .build()
        mp = MediaPlayer.create(this, R.raw.adhan, attrs, AudioManager.AUDIO_SESSION_ID_GENERATE)
        mp?.setOnCompletionListener {
            it.release()
            mp = null
            stopSelf()
        }
        mp?.start()
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        mp?.release()
        super.onDestroy()
    }
}

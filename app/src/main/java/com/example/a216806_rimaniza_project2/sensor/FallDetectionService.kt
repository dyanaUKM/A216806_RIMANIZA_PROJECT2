package com.example.a216806_rimaniza_project2.sensor

// PROJECT 2: FALL DETECTION - SENSOR ACCELEROMETER (jalan walaupun app tutup)
//
// Kenapa guna SERVICE? Screen (Activity) berhenti bila app ditutup.
// Foreground service terus hidup di belakang, dengan notifikasi kecil "Fall protection is on".
//
// Aliran:
//  1) Sensor accelerometer kesan JATUH (jatuh bebas < 0.5g, lepas tu hentakan > 2.5g)
//  2) Phone BERGETAR + notifikasi "Are you okay?" dengan butang [I'm OK] [Call now]
//  3) Kira undur 1 minit (60 saat)
//  4) Ibu tekan "I'm OK"   -> berhenti, simpan rekod
//     Tak jawab 1 minit    -> app CALL emergency contact (dari Settings) secara automatik
//  5) Setiap kejadian disimpan dalam Room (table fall_events)

import android.Manifest
import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.IBinder
import android.os.VibrationEffect
import android.os.Vibrator
import android.telecom.TelecomManager
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.example.a216806_rimaniza_project2.BumpTrackerApplication
import com.example.a216806_rimaniza_project2.MainActivity
import com.example.a216806_rimaniza_project2.data.DbValues
import com.example.a216806_rimaniza_project2.data.FallEventEntity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.sqrt

// ---------- Keadaan amaran, dikongsi dengan screen ----------
// Bila app terbuka, MainActivity baca ni dan tunjuk dialog "Are you okay?" yang sama.
data class FallAlert(val secondsLeft: Int, val contactName: String?)

object FallMonitor {
    private val _alert = MutableStateFlow<FallAlert?>(null)   // null = takde amaran
    val alert: StateFlow<FallAlert?> = _alert.asStateFlow()
    internal fun update(value: FallAlert?) { _alert.value = value }
}

private data class EmergencyContact(val name: String, val phone: String)

class FallDetectionService : Service(), SensorEventListener {

    companion object {
        const val ACTION_START = "fall.START"
        const val ACTION_IM_OK = "fall.IM_OK"
        const val ACTION_CALL_NOW = "fall.CALL_NOW"
        const val ACTION_TEST_FALL = "fall.TEST"

        private const val CHANNEL_MONITOR = "fall_monitor"
        private const val CHANNEL_ALERT = "fall_alert"
        private const val ID_MONITOR = 1001
        private const val ID_ALERT = 1002
        private const val ID_CALL_FALLBACK = 1003

        private const val COUNTDOWN_SECONDS = 60   // 1 minit untuk ibu jawab
        private const val FREE_FALL_THRESHOLD = 0.5f   // bawah ni = jatuh bebas
        private const val IMPACT_THRESHOLD = 2.5f      // atas ni = hentakan
        private const val IMPACT_WINDOW_MS = 1000L     // hentakan mesti dalam 1 saat lepas jatuh bebas
        private const val COOLDOWN_MS = 10_000L

        fun start(context: Context) {
            val intent = Intent(context, FallDetectionService::class.java).setAction(ACTION_START)
            runCatching { ContextCompat.startForegroundService(context, intent) }
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, FallDetectionService::class.java))
        }

        // Hantar arahan (I'm OK / Call now / Test) kepada service yang dah jalan.
        fun send(context: Context, action: String) {
            runCatching {
                context.startService(Intent(context, FallDetectionService::class.java).setAction(action))
            }
        }
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var countdownJob: Job? = null
    private var contact: EmergencyContact? = null

    private lateinit var sensorManager: SensorManager
    private var freeFallTime = 0L
    private var lastFallTime = 0L

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        createChannels()

        // Mesti panggil startForeground cepat lepas service dimulakan.
        val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_HEALTH
        } else 0
        try {
            ServiceCompat.startForeground(this, ID_MONITOR, monitorNotification(), type)
        } catch (e: Exception) {
            stopSelf()
            return
        }

        // Daftar sensor accelerometer.
        sensorManager = getSystemService(Context.SENSOR_SERVICE) as SensorManager
        sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)?.let {
            sensorManager.registerListener(this, it, SensorManager.SENSOR_DELAY_GAME)
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_IM_OK -> finishAlert(DbValues.FALL_OK)
            ACTION_CALL_NOW -> if (FallMonitor.alert.value != null) {
                contact?.let { placeCall(it) }
                finishAlert(DbValues.FALL_CALLED_NOW)
            }
            ACTION_TEST_FALL -> onFallDetected()
        }
        return START_STICKY   // kalau sistem bunuh service, hidupkan semula
    }

    override fun onDestroy() {
        if (::sensorManager.isInitialized) sensorManager.unregisterListener(this)
        stopVibration()
        FallMonitor.update(null)
        scope.cancel()
        super.onDestroy()
    }

    // ---------- 1) SENSOR ----------
    override fun onSensorChanged(event: SensorEvent) {
        val gX = event.values[0] / SensorManager.GRAVITY_EARTH
        val gY = event.values[1] / SensorManager.GRAVITY_EARTH
        val gZ = event.values[2] / SensorManager.GRAVITY_EARTH
        val gForce = sqrt(gX * gX + gY * gY + gZ * gZ)   // kekuatan keseluruhan (Pythagoras 3D)
        val now = System.currentTimeMillis()

        when {
            gForce < FREE_FALL_THRESHOLD -> freeFallTime = now                // fasa 1: jatuh bebas
            gForce > IMPACT_THRESHOLD &&
                    now - freeFallTime < IMPACT_WINDOW_MS &&
                    now - lastFallTime > COOLDOWN_MS -> {                        // fasa 2: hentakan
                lastFallTime = now
                freeFallTime = 0L
                onFallDetected()
            }
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit

    // ---------- 2) & 3) GETAR + NOTIFIKASI + KIRA UNDUR ----------
    private fun onFallDetected() {
        if (countdownJob?.isActive == true) return   // dah ada amaran berjalan
        countdownJob = scope.launch {
            contact = loadEmergencyContact()
            startVibration()
            for (seconds in COUNTDOWN_SECONDS downTo 1) {
                FallMonitor.update(FallAlert(seconds, contact?.name))
                showAlertNotification(seconds)
                delay(1000)
            }
            // ---------- 4) TAK JAWAB -> CALL ----------
            val saved = contact
            if (saved != null) {
                placeCall(saved)
                finishAlert(DbValues.FALL_CALLED)
            } else {
                finishAlert(DbValues.FALL_NO_CONTACT)
            }
        }
    }

    private fun finishAlert(response: String) {
        if (FallMonitor.alert.value == null && countdownJob?.isActive != true) return
        countdownJob?.cancel()
        stopVibration()
        FallMonitor.update(null)
        NotificationManagerCompat.from(this).cancel(ID_ALERT)
        saveEvent(response)
    }

    // ---------- 5) ROOM ----------
    private suspend fun loadEmergencyContact(): EmergencyContact? = withContext(Dispatchers.IO) {
        val repository = (application as BumpTrackerApplication).container.bumpTrackerRepository
        val email = repository.getSession()?.email ?: return@withContext null
        val user = repository.getUser(email) ?: return@withContext null
        if (user.emergencyPhone.isBlank()) null
        else EmergencyContact(user.emergencyName.ifBlank { "your emergency contact" }, user.emergencyPhone)
    }

    private fun saveEvent(response: String) {
        val repository = (application as BumpTrackerApplication).container.bumpTrackerRepository
        scope.launch(Dispatchers.IO) {
            val email = repository.getSession()?.email ?: return@launch
            repository.insertFallEvent(FallEventEntity(ownerEmail = email, response = response))
        }
    }

    // ---------- CALL ----------
    // TelecomManager.placeCall: buat panggilan terus (perlu permission CALL_PHONE).
    // Kalau tak dapat permission, tunjuk notifikasi "Tap to call" sebagai ganti.
    private fun placeCall(target: EmergencyContact) {
        val uri = Uri.fromParts("tel", target.phone, null)
        val allowed = ContextCompat.checkSelfPermission(this, Manifest.permission.CALL_PHONE) ==
                PackageManager.PERMISSION_GRANTED
        if (allowed) {
            try {
                getSystemService(TelecomManager::class.java)?.placeCall(uri, Bundle())
                return
            } catch (e: SecurityException) {
                // jatuh ke bawah: tunjuk notifikasi
            }
        }
        val dial = PendingIntent.getActivity(
            this, 3, Intent(Intent.ACTION_DIAL, uri), PendingIntent.FLAG_IMMUTABLE
        )
        notifySafely(
            ID_CALL_FALLBACK,
            NotificationCompat.Builder(this, CHANNEL_ALERT)
                .setSmallIcon(android.R.drawable.ic_menu_call)
                .setContentTitle("Call ${target.name}")
                .setContentText("Tap to call ${target.phone}")
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setContentIntent(dial)
                .setAutoCancel(true)
                .build()
        )
    }

    // ---------- NOTIFIKASI ----------
    private fun createChannels() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL_MONITOR, "Fall protection", NotificationManager.IMPORTANCE_LOW)
        )
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL_ALERT, "Fall alerts", NotificationManager.IMPORTANCE_HIGH)
        )
    }

    private fun openAppIntent(): PendingIntent = PendingIntent.getActivity(
        this, 0, Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
        PendingIntent.FLAG_IMMUTABLE
    )

    private fun actionIntent(action: String, requestCode: Int): PendingIntent = PendingIntent.getService(
        this, requestCode, Intent(this, FallDetectionService::class.java).setAction(action),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
    )

    // Notifikasi kecil tetap: tanda service tengah jaga ibu.
    private fun monitorNotification(): Notification =
        NotificationCompat.Builder(this, CHANNEL_MONITOR)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle("Fall protection is on")
            .setContentText("BumpTracker will check on you if you fall.")
            .setOngoing(true)
            .setContentIntent(openAppIntent())
            .build()

    // Notifikasi amaran: "Are you okay?" + kira undur + butang.
    private fun showAlertNotification(secondsLeft: Int) {
        val who = contact?.name
        val text = if (who != null) "We'll call $who in $secondsLeft s if you don't respond."
        else "No emergency contact set. Add one in Settings."
        val notification = NotificationCompat.Builder(this, CHANNEL_ALERT)
            .setSmallIcon(android.R.drawable.ic_dialog_alert)
            .setContentTitle("Are you okay?")
            .setContentText(text)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setOngoing(true)
            .setOnlyAlertOnce(true)   // bunyi sekali je, walaupun nombor kira undur berubah
            .setContentIntent(openAppIntent())
            .addAction(0, "I'm OK", actionIntent(ACTION_IM_OK, 1))
            .addAction(0, "Call now", actionIntent(ACTION_CALL_NOW, 2))
            .build()
        notifySafely(ID_ALERT, notification)
    }

    // Android 13+ perlukan permission POST_NOTIFICATIONS. Takde permission = tak tunjuk.
    @SuppressLint("MissingPermission")
    private fun notifySafely(id: Int, notification: Notification) {
        val canNotify = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
                ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) ==
                PackageManager.PERMISSION_GRANTED
        if (canNotify) NotificationManagerCompat.from(this).notify(id, notification)
    }

    // ---------- GETAR ----------
    @Suppress("DEPRECATION")
    private fun vibrator(): Vibrator? = getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator

    @Suppress("DEPRECATION")
    private fun startVibration() {
        val pattern = longArrayOf(0, 800, 400)   // getar 0.8s, rehat 0.4s, ulang
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            vibrator()?.vibrate(VibrationEffect.createWaveform(pattern, 0))
        } else {
            vibrator()?.vibrate(pattern, 0)
        }
    }

    private fun stopVibration() {
        vibrator()?.cancel()
    }
}

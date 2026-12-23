package io.github.toomuhtsh.cablepulse

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.SystemClock
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.getAndUpdate
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File

/** Suivi en cours et suivis gardés, partagés entre le service et l'écran. */
object ChargeTracker {
    data class State(
        val current: ChargeSession? = null,
        /** Temps restant estimé par Android, s'il le donne. */
        val remainingMs: Long? = null,
        /** Suivis terminés, du plus ancien au plus récent. */
        val done: List<ChargeSession> = emptyList(),
    )

    internal val mutable = MutableStateFlow(State())
    val state = mutable.asStateFlow()
    private var loaded = false

    @Synchronized
    fun load(context: Context) {
        if (loaded) return
        loaded = true
        val done = sessionsFromJson(runCatching { file(context).readText() }.getOrNull())
        mutable.update { it.copy(done = done) }
    }

    fun delete(context: Context, startMs: Long) = save(context) { list -> list.filterNot { it.startMs == startMs } }

    @Synchronized
    internal fun save(context: Context, change: (List<ChargeSession>) -> List<ChargeSession>) {
        val done = change(mutable.value.done).takeLast(KEPT_SESSIONS)
        mutable.update { it.copy(done = done) }
        runCatching { file(context).writeText(sessionsToJson(done)) }
    }

    private fun file(context: Context) = File(context.filesDir, "charges.json")
}

/**
 * Suit une charge jusqu'au bout, écran éteint compris. La notification montre
 * l'avancement et permet d'arrêter. S'arrête seul quand la batterie est pleine
 * ou que le téléphone reste débranché.
 */
class ChargeService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var running = false

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            finish()
            return START_NOT_STICKY
        }
        createChannel()
        ServiceCompat.startForeground(
            this,
            NOTIFICATION_ID,
            notification(null, null),
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            } else {
                0
            },
        )
        if (running) return START_NOT_STICKY
        running = true
        ChargeTracker.load(this)
        val session = ChargeSession(
            startMs = System.currentTimeMillis(),
            charger = intent?.getStringExtra(EXTRA_CHARGER),
            cable = intent?.getStringExtra(EXTRA_CABLE),
            announcedWatts = intent?.getIntExtra(EXTRA_WATTS, 0)?.takeIf { it > 0 },
            points = emptyList(),
        )
        ChargeTracker.mutable.update { it.copy(current = session, remainingMs = null) }
        scope.launch { follow() }
        return START_NOT_STICKY
    }

    private suspend fun follow() {
        val start = SystemClock.elapsedRealtime()
        var unpluggedSince: Long? = null
        while (scope.isActive) {
            val now = SystemClock.elapsedRealtime()
            val battery = readBattery()
            val unplugged = battery.plugged == "none"
            if (unplugged) {
                // Un faux contact ou un changement de prise ne termine pas le suivi.
                val since = unpluggedSince ?: now.also { unpluggedSince = it }
                if (now - since >= UNPLUGGED_LIMIT_MS) break
            } else {
                unpluggedSince = null
                val point = ChargePoint(
                    elapsedMs = now - start,
                    levelPercent = battery.levelPercent,
                    powerMw = powerMw(battery.currentUa, battery.voltageMv),
                    temperatureC = battery.temperatureC,
                )
                val remaining = timeToFullMs()
                ChargeTracker.mutable.update { s ->
                    // Une très longue charge garde sa forme, avec moins de détail.
                    val points = s.current?.points.orEmpty().let { if (it.size >= LIVE_POINTS) thin(it, LIVE_POINTS / 2) else it }
                    s.copy(current = s.current?.copy(points = points + point), remainingMs = remaining)
                }
                getSystemService(NotificationManager::class.java)
                    ?.notify(NOTIFICATION_ID, notification(battery, remaining))
                if (batteryFull()) break
            }
            delay(SAMPLE_MS)
        }
        finish()
    }

    private fun finish() {
        // Lecture et remise à zéro d'un seul geste : l'arrêt demandé et la fin
        // naturelle peuvent se croiser.
        val session = ChargeTracker.mutable.getAndUpdate { it.copy(current = null, remainingMs = null) }.current
        // Moins d'une minute de relevés ne dit rien d'une charge.
        if (session != null && session.durationMs >= MIN_SESSION_MS) {
            ChargeTracker.save(this) { it + session.copy(points = thin(session.points, KEPT_POINTS)) }
        }
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {
        scope.cancel()
        ChargeTracker.mutable.update { it.copy(current = null, remainingMs = null) }
    }

    private fun createChannel() {
        getSystemService(NotificationManager::class.java)?.createNotificationChannel(
            NotificationChannel(CHANNEL, "Suivi de charge", NotificationManager.IMPORTANCE_LOW),
        )
    }

    private fun notification(battery: BatteryReading?, remainingMs: Long?): Notification {
        val open = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE,
        )
        val stop = PendingIntent.getService(
            this,
            1,
            Intent(this, ChargeService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_IMMUTABLE,
        )
        val watts = battery?.let { powerMw(it.currentUa, it.voltageMv) }?.takeIf { it > 0 }
        val text = listOfNotNull(
            watts?.let { "≈ ${formatWatts(it / 1000.0)}" },
            remainingMs?.let { "pleine dans ${formatDuration(it)}" },
        ).joinToString(" · ").ifEmpty { "Suivi en cours" }
        val level = battery?.levelPercent
        return NotificationCompat.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_launcher_monochrome)
            .setContentTitle(level?.let { "Charge à $it\u00A0%" } ?: "Suivi de la charge")
            .setContentText(text)
            .setProgress(100, level ?: 0, level == null)
            .setContentIntent(open)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setCategory(NotificationCompat.CATEGORY_PROGRESS)
            .addAction(0, "Arrêter le suivi", stop)
            .build()
    }

    companion object {
        private const val ACTION_STOP = "io.github.toomuhtsh.cablepulse.STOP"
        private const val EXTRA_CHARGER = "charger"
        private const val EXTRA_CABLE = "cable"
        private const val EXTRA_WATTS = "watts"
        private const val CHANNEL = "charge"
        private const val NOTIFICATION_ID = 1
        private const val SAMPLE_MS = 10_000L
        private const val UNPLUGGED_LIMIT_MS = 30_000L
        private const val MIN_SESSION_MS = 60_000L

        fun start(context: Context, charger: String?, cable: String?, announcedWatts: Int?) {
            ContextCompat.startForegroundService(
                context,
                Intent(context, ChargeService::class.java)
                    .putExtra(EXTRA_CHARGER, charger)
                    .putExtra(EXTRA_CABLE, cable)
                    .putExtra(EXTRA_WATTS, announcedWatts ?: 0),
            )
        }

        fun stop(context: Context) {
            context.startService(Intent(context, ChargeService::class.java).setAction(ACTION_STOP))
        }
    }
}

private const val LIVE_POINTS = 4_000
private const val KEPT_POINTS = 240
private const val KEPT_SESSIONS = 20

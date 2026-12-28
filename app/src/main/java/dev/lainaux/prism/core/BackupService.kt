package dev.lainaux.prism.core

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import dev.lainaux.prism.MainActivity
import dev.lainaux.prism.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

sealed interface BackupState {
    data object Idle : BackupState
    data class Running(val progress: BackupProgress, val fileName: String) : BackupState
    data class Finished(val record: BackupRecord, val destination: String? = null) : BackupState
    data class Failed(val message: String) : BackupState
    data object Cancelled : BackupState
}

/**
 * The service owns the run; the UI only observes. Keeping the request here as
 * well as in the intent avoids putting a partition list through a Bundle.
 */
object BackupBus {
    private val _state = MutableStateFlow<BackupState>(BackupState.Idle)
    val state: StateFlow<BackupState> = _state.asStateFlow()

    internal var pending: BackupRequest? = null
    @Volatile
    internal var cancelRequested: Boolean = false

    internal fun publish(state: BackupState) {
        _state.value = state
    }

    fun dismiss() {
        if (_state.value !is BackupState.Running) _state.value = BackupState.Idle
    }

    fun cancel() {
        cancelRequested = true
    }
}

class BackupService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var job: Job? = null
    private var wakeLock: PowerManager.WakeLock? = null

    override fun onCreate() {
        super.onCreate()
        val manager = getSystemService(NotificationManager::class.java)
        val channel = NotificationChannel(
            CHANNEL_ID,
            "Backups",
            NotificationManager.IMPORTANCE_LOW,
        ).apply {
            description = "Progress of a running partition backup"
            setShowBadge(false)
        }
        manager.createNotificationChannel(channel)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_CANCEL) {
            BackupBus.cancelRequested = true
            return START_NOT_STICKY
        }
        if (job != null) return START_NOT_STICKY
        val request = BackupBus.pending
        if (request == null) {
            stopSelf()
            return START_NOT_STICKY
        }
        BackupBus.cancelRequested = false
        startForeground(NOTIFICATION_ID, notification("Preparing", 0L, 0L, 0f))
        acquireWakeLock()

        job = scope.launch {
            try {
                val engine = BackupEngine(AppInfo.version(this@BackupService))
                val record = engine.run(
                    request = request,
                    onProgress = { progress ->
                        BackupBus.publish(BackupState.Running(progress, request.fileName))
                        notify(
                            notification(
                                title = "Backing up ${progress.entryName}",
                                done = progress.bytesDone,
                                total = progress.bytesTotal,
                                fraction = progress.fraction,
                            ),
                        )
                    },
                    isCancelled = { BackupBus.cancelRequested },
                )
                val settings = Settings(this@BackupService)
                val copy = settings.copyToChosenLocation(this@BackupService, record.file)
                // The record is kept even when the copy fails: the backup itself
                // exists, in app storage, and the message says where.
                BackupStore(this@BackupService).save(record)
                when (copy) {
                    is CopyResult.Copied -> BackupBus.publish(
                        BackupState.Finished(record, copy.displayPath),
                    )
                    CopyResult.NoDestination -> BackupBus.publish(BackupState.Finished(record))
                    is CopyResult.Failed -> BackupBus.publish(
                        BackupState.Failed(
                            "The backup was written to app storage (${record.fileName}) but copying it " +
                                "to the chosen folder failed: ${copy.message}",
                        ),
                    )
                }
            } catch (_: CancelledException) {
                BackupBus.publish(BackupState.Cancelled)
            } catch (t: Throwable) {
                BackupBus.publish(BackupState.Failed(t.message ?: t.javaClass.simpleName))
            } finally {
                BackupBus.pending = null
                releaseWakeLock()
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
                job = null
            }
        }
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        releaseWakeLock()
        scope.launch { }
        super.onDestroy()
    }

    override fun onBind(intent: Intent?) = null

    private fun acquireWakeLock() {
        try {
            val power = getSystemService(PowerManager::class.java)
            wakeLock = power.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "prism:backup").apply {
                setReferenceCounted(false)
                acquire(6 * 60 * 60 * 1000L)
            }
        } catch (_: Throwable) {
        }
    }

    private fun releaseWakeLock() {
        try {
            wakeLock?.takeIf { it.isHeld }?.release()
        } catch (_: Throwable) {
        }
        wakeLock = null
    }

    private fun notify(notification: Notification) {
        try {
            getSystemService(NotificationManager::class.java).notify(NOTIFICATION_ID, notification)
        } catch (_: Throwable) {
        }
    }

    private fun notification(title: String, done: Long, total: Long, fraction: Float): Notification {
        val open = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val cancel = PendingIntent.getService(
            this,
            1,
            Intent(this, BackupService::class.java).setAction(ACTION_CANCEL),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val text = if (total > 0L) {
            "${Format.bytes(done)} of ${Format.bytes(total)} - ${Format.percent(fraction)}"
        } else {
            "Preparing archive"
        }
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle(title)
            .setContentText(text)
            .setSmallIcon(R.drawable.ic_stat_prism)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setProgress(1000, (fraction * 1000f).toInt().coerceIn(0, 1000), total <= 0L)
            .setContentIntent(open)
            .addAction(0, "Cancel", cancel)
            .build()
    }

    companion object {
        private const val CHANNEL_ID = "backup_progress"
        private const val NOTIFICATION_ID = 4101
        const val ACTION_CANCEL = "dev.lainaux.prism.action.CANCEL"

        fun start(context: Context, request: BackupRequest) {
            BackupBus.pending = request
            BackupBus.publish(BackupState.Running(BackupProgress(0, request.partitions.size, request.partitions.first().name, 0, request.partitions.sumOf { it.sizeBytes }, 0, 0), request.fileName))
            val intent = Intent(context, BackupService::class.java)
            ContextCompat.startForegroundService(context, intent)
        }

        fun cancel(context: Context) {
            BackupBus.cancel()
            val intent = Intent(context, BackupService::class.java).setAction(ACTION_CANCEL)
            try {
                context.startService(intent)
            } catch (_: Throwable) {
            }
        }
    }
}

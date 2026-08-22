package com.example.myapplication

import android.app.*
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.IBinder
import android.util.Log
import androidx.core.app.NotificationCompat
import com.yausername.youtubedl_android.YoutubeDL
import com.yausername.youtubedl_android.YoutubeDLRequest
import kotlinx.coroutines.*
import java.io.File

class DownloadService : Service() {

    private val serviceJob = Job()
    private val serviceScope = CoroutineScope(Dispatchers.Main + serviceJob)

    companion object {
        const val CHANNEL_ID = "DownloadChannel"
        const val NOTIFICATION_ID = 1
        const val ACTION_DOWNLOAD_PROGRESS = "com.example.myapplication.DOWNLOAD_PROGRESS"
        const val EXTRA_PROGRESS = "progress"
        const val EXTRA_TITLE = "title"
        const val EXTRA_STATUS = "status"
        
        const val STATUS_RUNNING = 0
        const val STATUS_SUCCESS = 1
        const val STATUS_FAILED = 2
    }

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val url = intent?.getStringExtra("url") ?: return START_NOT_STICKY
        val outputDirPath = intent.getStringExtra("outputDir") ?: return START_NOT_STICKY
        val shouldTrim = intent.getBooleanExtra("shouldTrim", false)
        val startTime = intent.getStringExtra("startTime")
        val endTime = intent.getStringExtra("endTime")

        startForeground(NOTIFICATION_ID, createNotification(getString(R.string.msg_starting_download), 0))

        serviceScope.launch {
            try {
                Log.d("DownloadService", "Fetching info for $url")
                val info = withContext(Dispatchers.IO) {
                    YoutubeDL.getInstance().getInfo(url)
                }
                Log.d("DownloadService", "Info fetched: ${info.title}")
                val title = info.title ?: getString(R.string.default_audio_title)
                val sanitizedTitle = sanitizeFileName(cleanTitle(title))
                val outputDir = File(outputDirPath)
                
                updateNotification(getString(R.string.msg_downloading_title_format, title), 0)

                val request = YoutubeDLRequest(url).apply {
                    addOption("-x")
                    addOption("--audio-format", "mp3")
                    addOption("-o", "${outputDir.absolutePath}/$sanitizedTitle.%(ext)s")
                    addOption("--force-overwrites")
                    addOption("--embed-thumbnail")
                    addOption("--embed-metadata")

                    if (shouldTrim && startTime != null && endTime != null) {
                        addOption("--download-sections", "*$startTime-$endTime")
                        addOption("--force-keyframes-at-cuts")
                    }
                }

                var lastProgress = -1
                var lastUpdateTime = 0L
                Log.d("DownloadService", "Starting execution for $url")
                withContext(Dispatchers.IO) {
                    YoutubeDL.getInstance().execute(request) { progress, _, _ ->
                        val p = progress.toInt()
                        val currentTime = System.currentTimeMillis()
                        if (p != lastProgress && (currentTime - lastUpdateTime > 1000 || p == 100 || lastProgress == -1)) {
                            Log.d("DownloadService", "Progress update: $p%")
                            lastProgress = p
                            lastUpdateTime = currentTime
                            updateNotification(getString(R.string.msg_downloading_title_format, title), p)
                            broadcastProgress(title, p, STATUS_RUNNING)
                        }
                    }
                }
                Log.d("DownloadService", "Execution complete")

                broadcastProgress(title, 100, STATUS_SUCCESS)
                stopForeground(STOP_FOREGROUND_DETACH)
                stopSelf()

            } catch (e: Exception) {
                broadcastProgress(getString(R.string.download_failed), 0, STATUS_FAILED)
                updateNotification(getString(R.string.download_failed_reason, e.message), 0, true)
                stopForeground(STOP_FOREGROUND_DETACH)
                stopSelf()
            }
        }

        return START_NOT_STICKY
    }

    private fun broadcastProgress(title: String, progress: Int, status: Int) {
        val intent = Intent(ACTION_DOWNLOAD_PROGRESS).apply {
            putExtra(EXTRA_TITLE, title)
            putExtra(EXTRA_PROGRESS, progress)
            putExtra(EXTRA_STATUS, status)
            setPackage(packageName)
        }
        sendBroadcast(intent)
    }

    private fun updateNotification(content: String, progress: Int, isError: Boolean = false) {
        val notification = createNotification(content, progress)
        val notificationManager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        notificationManager.notify(NOTIFICATION_ID, notification)
    }

    private fun createNotification(content: String, progress: Int): Notification {
        val intent = Intent(this, MainActivity::class.java)
        val pendingIntent = PendingIntent.getActivity(
            this, 0, intent, 
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle(getString(R.string.notification_title))
            .setContentText(content)
            .setSmallIcon(android.R.drawable.stat_sys_download)
            .setProgress(100, progress, progress == 0)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(pendingIntent)
            .build()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val serviceChannel = NotificationChannel(
                CHANNEL_ID, getString(R.string.notification_channel_name),
                NotificationManager.IMPORTANCE_LOW
            )
            val manager = getSystemService(NotificationManager::class.java)
            manager.createNotificationChannel(serviceChannel)
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        serviceJob.cancel()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun sanitizeFileName(name: String): String {
        return name.replace(Regex("[/\\\\?%*:|\"<>]"), "_")
    }

    private fun cleanTitle(title: String): String {
        var cleaned = title
        val bracketedClutter = Regex(
            """[\(\[]\s*(official\s*)?(music\s*)?(lyric[s]?\s*)?(video|audio|mv|visualizer|version|hd|4k|hq|explicit|clean|remaster(ed)?|full\s*song|full\s*video)\s*[\)\]]""",
            RegexOption.IGNORE_CASE
        )
        cleaned = cleaned.replace(bracketedClutter, "")
        val bareClutter = Regex(
            """\b(official\s+)?(music\s+)?(lyric[s]?\s+)?video\b|\bofficial\s+audio\b|\blyrics?\b|\bvisualizer\b|\bfull\s+song\b|\bfull\s+video\b|\bremaster(ed)?\b|\bexplicit\b|\bclean\s+version\b|\b4k\b|\bhd\b|\bhq\b""",
            RegexOption.IGNORE_CASE
        )
        cleaned = cleaned.replace(bareClutter, "")
        cleaned = cleaned.replace(Regex("""[\(\[]\s*[\)\]]"""), "")
        cleaned = cleaned
            .replace(Regex("""\s*[-–—|]\s*$"""), "")
            .replace(Regex("""\s{2,}"""), " ")
            .trim()
        return cleaned.ifBlank { title }
    }
}
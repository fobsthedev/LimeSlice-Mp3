package com.example.myapplication

import android.Manifest
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.view.View
import android.view.inputmethod.InputMethodManager
import android.widget.*
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.widget.TooltipCompat
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.lifecycleScope
import com.yausername.youtubedl_android.YoutubeDL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : AppCompatActivity() {

    private lateinit var downloadButton: Button
    private lateinit var ytLink: EditText
    private lateinit var progressText: TextView
    private lateinit var songName: TextView
    private lateinit var radioGroup: RadioGroup
    private lateinit var startTime: TimeEditText
    private lateinit var endTime: TimeEditText

    private var timerJob: kotlinx.coroutines.Job? = null

    private val requestPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { isGranted: Boolean ->
        if (isGranted) {
            startDownloadService()
        } else {
            Toast.makeText(this, getString(R.string.msg_permission_required), Toast.LENGTH_LONG).show()
        }
    }

    private val downloadReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action == DownloadService.ACTION_DOWNLOAD_PROGRESS) {
                val progress = intent.getIntExtra(DownloadService.EXTRA_PROGRESS, 0)
                val status = intent.getIntExtra(DownloadService.EXTRA_STATUS, DownloadService.STATUS_RUNNING)
                val title = intent.getStringExtra(DownloadService.EXTRA_TITLE) ?: ""

                when (status) {
                    DownloadService.STATUS_RUNNING -> {
                        stopTimer()
                        progressText.visibility = View.VISIBLE
                        progressText.text = getString(R.string.downloading_progress, progress)
                        downloadButton.isEnabled = false
                    }
                    DownloadService.STATUS_SUCCESS -> {
                        stopTimer()
                        progressText.text = getString(R.string.msg_download_complete_folder)
                        downloadButton.isEnabled = true
                        Toast.makeText(this@MainActivity, getString(R.string.msg_download_complete_title, title), Toast.LENGTH_SHORT).show()
                    }
                    DownloadService.STATUS_FAILED -> {
                        stopTimer()
                        progressText.text = getString(R.string.download_failed)
                        downloadButton.isEnabled = true
                        Toast.makeText(this@MainActivity, getString(R.string.download_failed), Toast.LENGTH_LONG).show()
                    }
                }
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_main)
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main)) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom)
            insets
        }

        setupViews()
        handleSendIntent(intent, ytLink)
    }

    private fun setupViews() {
        val infoButton = findViewById<ImageButton>(R.id.infoButton)
        infoButton.setOnClickListener {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://buy.stripe.com/8x27sKeHh4nT9cFbyd5Ne00"))
            startActivity(intent)
        }
        TooltipCompat.setTooltipText(infoButton, getString(R.string.tooltip_support_dev))

        radioGroup = findViewById(R.id.radioGroup)
        val startText = findViewById<View>(R.id.startText)
        val endText = findViewById<View>(R.id.endText)
        startTime = findViewById(R.id.startTime)
        endTime = findViewById(R.id.endTime)
        val textView3 = findViewById<View>(R.id.textView3)
        val textView4 = findViewById<View>(R.id.textView4)

        downloadButton = findViewById(R.id.Download)
        ytLink = findViewById(R.id.YTLink)
        progressText = findViewById(R.id.percentage)
        songName = findViewById(R.id.songName)

        var fetchJob: kotlinx.coroutines.Job? = null
        var isClearingProgrammatically = false

        ytLink.addTextChangedListener(object : android.text.TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
            override fun afterTextChanged(s: android.text.Editable?) {
                if (isClearingProgrammatically) return
                val url = s.toString().trim()
                if (url.contains("playlist", ignoreCase = true)) {
                    isClearingProgrammatically = true
                    ytLink.setText("")
                    isClearingProgrammatically = false
                    Toast.makeText(this@MainActivity, getString(R.string.msg_error_playlist), Toast.LENGTH_LONG).show()
                    songName.visibility = View.GONE
                    return
                }
                fetchJob?.cancel()
                val isYouTubeLink = url.contains("youtube", ignoreCase = true) || url.contains("youtu.be", ignoreCase = true)
                if (url.isEmpty() || !isYouTubeLink) {
                    songName.visibility = View.GONE
                    return
                }
                fetchJob = lifecycleScope.launch {
                    kotlinx.coroutines.delay(500)
                    try {
                        val info = withContext(Dispatchers.IO) { YoutubeDL.getInstance().getInfo(url) }
                        songName.text = info.title ?: ""
                        songName.visibility = View.VISIBLE
                    } catch (e: Exception) {
                        songName.visibility = View.GONE
                    }
                }
            }
        })

        fun setViewsVisible(visible: Boolean) {
            val visibility = if (visible) View.VISIBLE else View.GONE
            startText.visibility = visibility
            endText.visibility = visibility
            startTime.visibility = visibility
            endTime.visibility = visibility
            textView3.visibility = visibility
            textView4.visibility = visibility
        }

        radioGroup.setOnCheckedChangeListener { _, checkedId ->
            if (checkedId == R.id.trimRadioButton) {
                val url = ytLink.text.toString()
                if (url.isEmpty()) {
                    Toast.makeText(this, getString(R.string.msg_error_empty_url), Toast.LENGTH_SHORT).show()
                    radioGroup.check(R.id.dlFull)
                    return@setOnCheckedChangeListener
                }
                Toast.makeText(this, getString(R.string.msg_extracting_metadata), Toast.LENGTH_SHORT).show()
                lifecycleScope.launch {
                    try {
                        val info = withContext(Dispatchers.IO) { YoutubeDL.getInstance().getInfo(url) }
                        startTime.setText(formatSeconds(0))
                        endTime.setText(formatSeconds(info.duration.toLong()))
                        setViewsVisible(true)
                    } catch (e: Exception) {
                        Toast.makeText(this@MainActivity, getString(R.string.msg_error_fetch_info), Toast.LENGTH_SHORT).show()
                        radioGroup.check(R.id.dlFull)
                    }
                }
            } else {
                setViewsVisible(false)
            }
        }

        downloadButton.setOnClickListener {
            hideKeyboard()
            checkPermissionsAndDownload()
        }
    }

    private fun hideKeyboard() {
        val view = this.currentFocus
        if (view != null) {
            val imm = getSystemService(INPUT_METHOD_SERVICE) as InputMethodManager
            imm.hideSoftInputFromWindow(view.windowToken, 0)
        }
    }

    private fun checkPermissionsAndDownload() {
        val url = ytLink.text.toString().trim()
        if (url.isEmpty()) {
            Toast.makeText(this, getString(R.string.enter_download_url), Toast.LENGTH_SHORT).show()
            return
        }

        val isYouTubeLink = url.contains("youtube", ignoreCase = true) || url.contains("youtu.be", ignoreCase = true)
        if (!isYouTubeLink) {
            Toast.makeText(this, getString(R.string.msg_error_invalid_youtube_link), Toast.LENGTH_SHORT).show()
            return
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                requestPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            } else {
                startDownloadService()
            }
        } else {
            startDownloadService()
        }
    }

    private fun startDownloadService() {
        val url = ytLink.text.toString()
        val shouldTrim = radioGroup.checkedRadioButtonId == R.id.trimRadioButton &&
                startTime.isValidTime() && endTime.isValidTime()

        val intent = Intent(this, DownloadService::class.java).apply {
            putExtra("url", url)
            putExtra("outputDir", Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS).absolutePath)
            putExtra("shouldTrim", shouldTrim)
            if (shouldTrim) {
                putExtra("startTime", startTime.text.toString())
                putExtra("endTime", endTime.text.toString())
            }
        }

        ContextCompat.startForegroundService(this, intent)
        downloadButton.isEnabled = false
        progressText.visibility = View.VISIBLE
        startTimer()
    }

    private fun startTimer() {
        timerJob?.cancel()
        timerJob = lifecycleScope.launch {
            var seconds = 0
            while (true) {
                progressText.text = getString(R.string.msg_starting_download_format, seconds)
                kotlinx.coroutines.delay(1000)
                seconds++
            }
        }
    }

    private fun stopTimer() {
        timerJob?.cancel()
        timerJob = null
    }

    override fun onResume() {
        super.onResume()
        val filter = IntentFilter(DownloadService.ACTION_DOWNLOAD_PROGRESS)
        ContextCompat.registerReceiver(this, downloadReceiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
    }

    override fun onPause() {
        super.onPause()
        unregisterReceiver(downloadReceiver)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleSendIntent(intent, ytLink)
    }

    private fun handleSendIntent(intent: Intent?, ytLink: EditText) {
        if (intent?.action == Intent.ACTION_SEND && intent.type == "text/plain") {
            val sharedText = intent.getStringExtra(Intent.EXTRA_TEXT)
            if (!sharedText.isNullOrBlank()) {
                ytLink.setText(sharedText)
            }
        }
    }

    private fun formatSeconds(totalSeconds: Long): String {
        val hours = totalSeconds / 3600
        val minutes = (totalSeconds % 3600) / 60
        val secs = totalSeconds % 60
        return String.format("%02d:%02d:%02d", hours, minutes, secs)
    }
}
package com.example.myapplication

import android.app.Application
import android.util.Log
import com.yausername.ffmpeg.FFmpeg
import com.yausername.youtubedl_android.YoutubeDL
import com.yausername.youtubedl_android.YoutubeDLException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class App : Application() {
    override fun onCreate() {
        super.onCreate()
        try {
            YoutubeDL.getInstance().init(this)
            FFmpeg.getInstance().init(this)

            // Update yt-dlp to the latest release in the background
            CoroutineScope(Dispatchers.IO).launch {
                try {
                    YoutubeDL.getInstance().updateYoutubeDL(this@App)
                } catch (e: YoutubeDLException) {
                    Log.e("App", "failed to update yt-dlp", e)
                }
            }
        } catch (e: YoutubeDLException) {
            Log.e("App", "failed to initialize youtubedl-android", e)
        }
    }
}
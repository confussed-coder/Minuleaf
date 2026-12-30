// SPDX-License-Identifier: GPL-3.0-only
package app.hourleaf.fixture

import android.app.Activity
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.media.MediaPlayer
import android.net.Uri
import android.os.Bundle
import android.os.SystemClock
import android.util.Log
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.VideoView

/** Separate offline target for a no-input, uninterrupted playback test. */
class MainActivity : Activity() {
    private lateinit var video: VideoView
    private var resumedAt = 0L
    private var playedMs = 0L
    private var lastPosition = -1

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        video = VideoView(this)
        video.setOnPreparedListener {
            it.isLooping = true
            Log.i(TAG, "prepared durationMs=${it.duration}")
        }
        video.setOnInfoListener { _, info, _ ->
            if (info == MediaPlayer.MEDIA_INFO_VIDEO_RENDERING_START) Log.i(TAG, "first frame")
            false
        }
        video.setOnErrorListener { _, what, extra ->
            Log.e(TAG, "playback error $what/$extra")
            true
        }
        val title = TextView(this).apply {
            text = "Тестовый плеер"
            gravity = Gravity.CENTER
            textSize = 26f
            setTextColor(Color.WHITE)
        }
        setContentView(LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setBackgroundColor(Color.rgb(0, 48, 34))
            val row = (96 * resources.displayMetrics.density).toInt()
            addView(title, LinearLayout.LayoutParams(-1, row))
            addView(video, LinearLayout.LayoutParams(-1, -2))
            addView(PlaybackTimer(), LinearLayout.LayoutParams(-1, row))
        })
        video.setVideoURI(Uri.parse("android.resource://$packageName/${R.raw.loop}"))
    }

    override fun onResume() {
        super.onResume()
        resumedAt = SystemClock.elapsedRealtime()
        lastPosition = -1
        Log.i(TAG, "onResume")
        video.start()
    }

    override fun onPause() {
        samplePlayback()
        val foregroundMs = SystemClock.elapsedRealtime() - resumedAt
        Log.i(TAG, "onPause playing=${video.isPlaying} playedMs=$playedMs foregroundMs=$foregroundMs")
        video.pause()
        super.onPause()
    }

    private fun samplePlayback() {
        if (!video.isPlaying) return
        val position = video.currentPosition
        if (lastPosition >= 0) {
            val delta = position - lastPosition
            playedMs += if (delta < 0) video.duration + delta else delta
        }
        lastPosition = position
    }

    // Draw only. Updating a TextView each second could itself wake the service
    // with an accessibility event and invalidate the deadline test.
    private inner class PlaybackTimer : View(this@MainActivity) {
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(187, 250, 109)
            textAlign = Paint.Align.CENTER
            textSize = 32 * resources.displayMetrics.density
        }

        override fun onDraw(canvas: Canvas) {
            samplePlayback()
            val seconds = playedMs / 1000
            val clock = "%02d:%02d".format(seconds / 60, seconds % 60)
            canvas.drawText(clock, width / 2f, height / 2f + paint.textSize / 3, paint)
            postInvalidateDelayed(200L)
        }
    }

    companion object {
        private const val TAG = "HourleafFixture"
    }
}

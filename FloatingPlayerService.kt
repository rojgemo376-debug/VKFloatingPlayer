package com.example.vkfloatingplayer

import android.app.*
import android.content.*
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.os.*
import android.provider.Settings
import android.view.*
import android.widget.*\nimport android.graphics.Bitmap
import java.util.concurrent.TimeUnit

class FloatingPlayerService : Service() {
    private lateinit var wm: WindowManager
    private var panel: LinearLayout? = null
    private var artView: ImageView? = null\n    private var titleView: TextView? = null
    private var artistView: TextView? = null
    private var timeView: TextView? = null
    private var progress: ProgressBar? = null
    private var controller: MediaController? = null
    private val handler = Handler(Looper.getMainLooper())
    private val tick = object : Runnable {
        override fun run() { refresh(); handler.postDelayed(this, 1000) }
    }
    private val listener = object : MediaController.Callback() {
        override fun onMetadataChanged(metadata: MediaMetadata?) { refresh() }
        override fun onPlaybackStateChanged(state: android.media.session.PlaybackState?) { refresh() }
    }

    override fun onCreate() {
        super.onCreate()
        startForeground(41, notification())
        if (!Settings.canDrawOverlays(this)) { stopSelf(); return }
        wm = getSystemService(WINDOW_SERVICE) as WindowManager
        createPanel()
        handler.post(tick)
    }
    private fun notification(): Notification {
        val channelId = "vk_floating_player"
        val nm = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= 26) nm.createNotificationChannel(
            NotificationChannel(channelId, "VK Floating Player", NotificationManager.IMPORTANCE_LOW))
        return Notification.Builder(this, channelId)
            .setContentTitle("VK Floating Player").setContentText("Плавающий плеер активен")
            .setSmallIcon(android.R.drawable.ic_media_play).build()
    }
    private fun createPanel() {
        val bg = GradientDrawable().apply {
            setColor(0xEE202638.toInt()); cornerRadius = 28f
            setStroke(1, 0x665E6C8A)
        }
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; setPadding(16, 12, 16, 12)
            background = bg
        }
        val header = TextView(this).apply {
            text = "VK FLOATING PLAYER  ·  ⠿"; textSize = 11f
            setTextColor(0xFF9BA9C8.toInt()); setPadding(2, 0, 2, 8)
        }
        root.addView(header)
        val trackRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        artView = ImageView(this).apply {
            scaleType = ImageView.ScaleType.CENTER_CROP
            setImageResource(android.R.drawable.ic_media_play)
            background = GradientDrawable().apply {
                setColor(0xFF35405A.toInt()); cornerRadius = 16f
            }
        }
        trackRow.addView(artView, LinearLayout.LayoutParams(64, 64).apply { rightMargin = 12 })
        val trackText = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        titleView = TextView(this).apply {
            text = "Ожидание музыки…"; textSize = 16f; setTypeface(null, Typeface.BOLD)
            setTextColor(Color.WHITE); maxLines = 1
        }
        artistView = TextView(this).apply {
            text = "Откройте VK Музыку"; textSize = 13f; setTextColor(0xFFB8C0D4.toInt())
            maxLines = 1
        }
        trackText.addView(titleView); trackText.addView(artistView)
        trackRow.addView(trackText, LinearLayout.LayoutParams(0, -2, 1f))
        root.addView(trackRow)
        progress = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply {
            max = 1000; progress = 0
        }
        root.addView(progress, LinearLayout.LayoutParams(-1, 5).apply { topMargin = 10; bottomMargin = 4 })
        timeView = TextView(this).apply { text = "0:00 / 0:00"; textSize = 11f; setTextColor(0xFFB8C0D4.toInt()) }
        root.addView(timeView)
        val controls = LinearLayout(this).apply { gravity = Gravity.CENTER; orientation = LinearLayout.HORIZONTAL }
        fun control(icon: String, desc: String, click: () -> Unit) {
            controls.addView(Button(this).apply {
                text = icon; contentDescription = desc; textSize = 18f
                setTextColor(Color.WHITE); setBackgroundColor(Color.TRANSPARENT)
                setOnClickListener { click() }
            }, LinearLayout.LayoutParams(0, 48, 1f))
        }
        control("|◀", "Предыдущий трек") { controller?.transportControls?.skipToPrevious() }
        control("▶ / ❚❚", "Пауза или воспроизведение") {
            val state = controller?.playbackState?.state
            if (state == android.media.session.PlaybackState.STATE_PLAYING)
                controller?.transportControls?.pause()
            else controller?.transportControls?.play()
        }
        control("▶|", "Следующий трек") { controller?.transportControls?.skipToNext() }
        root.addView(controls)
        val lp = WindowManager.LayoutParams(
            (resources.displayMetrics.widthPixels * 0.88f).toInt(),
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply { gravity = Gravity.TOP or Gravity.START; x = 20; y = 120 }
        header.setOnTouchListener(object : View.OnTouchListener {
            var sx = 0; var sy = 0; var wx = 0; var wy = 0
            override fun onTouch(v: View, e: MotionEvent): Boolean {
                when (e.action) {
                    MotionEvent.ACTION_DOWN -> { sx=e.rawX.toInt(); sy=e.rawY.toInt(); wx=lp.x; wy=lp.y; return true }
                    MotionEvent.ACTION_MOVE -> { lp.x=wx+e.rawX.toInt()-sx; lp.y=wy+e.rawY.toInt()-sy; wm.updateViewLayout(root, lp); return true }
                }; return true
            }
        })
        panel = root
        wm.addView(root, lp)
    }
    private fun refresh() {
        try {
            val msm = getSystemService(MEDIA_SESSION_SERVICE) as MediaSessionManager
            val cn = ComponentName(this, MediaAccessListener::class.java)
            val active = msm.getActiveSessions(cn)
            val chosen = active.firstOrNull { it.playbackState?.state == android.media.session.PlaybackState.STATE_PLAYING }
                ?: active.firstOrNull()
            if (chosen !== controller) {
                controller?.unregisterCallback(listener)
                controller = chosen
                controller?.registerCallback(listener)
            }
            val md = controller?.metadata
            val name = md?.getString(MediaMetadata.METADATA_KEY_TITLE) ?: "Нет активного трека"
            val artist = md?.getString(MediaMetadata.METADATA_KEY_ARTIST)
                ?: md?.getString(MediaMetadata.METADATA_KEY_ALBUM_ARTIST) ?: "Запустите воспроизведение"
            val duration = md?.getLong(MediaMetadata.METADATA_KEY_DURATION) ?: 0L
            val state = controller?.playbackState
            val pos = state?.position ?: 0L
            val art = md?.getBitmap(MediaMetadata.METADATA_KEY_ART)
                ?: md?.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART)
            if (art != null) artView?.setImageBitmap(art)
            else artView?.setImageResource(android.R.drawable.ic_media_play)
            titleView?.text = name
            artistView?.text = artist
            progress?.progress = if (duration > 0) ((pos.coerceAtMost(duration) * 1000) / duration).toInt() else 0
            timeView?.text = "${fmt(pos)} / ${fmt(duration)}"
        } catch (_: SecurityException) {
            titleView?.text = "Разрешите доступ к уведомлениям"
        } catch (_: Exception) { }
    }
    private fun fmt(ms: Long): String {
        val s = TimeUnit.MILLISECONDS.toSeconds(ms.coerceAtLeast(0))
        return "%d:%02d".format(s / 60, s % 60)
    }
    override fun onDestroy() {
        handler.removeCallbacks(tick)
        controller?.unregisterCallback(listener)
        panel?.let { try { wm.removeView(it) } catch (_: Exception) {} }
        super.onDestroy()
    }
    override fun onBind(intent: Intent?): IBinder? = null
}

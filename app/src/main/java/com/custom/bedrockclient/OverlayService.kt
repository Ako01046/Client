package com.custom.bedrockclient

import android.app.ActivityManager
import android.app.Instrumentation
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.BatteryManager
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.view.Choreographer
import android.view.Gravity
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import java.net.InetSocketAddress
import java.net.Socket
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.concurrent.thread

class OverlayService : Service() {

    private lateinit var windowManager: WindowManager
    private lateinit var menuLayout: LinearLayout
    private lateinit var modulesScroll: ScrollView
    private lateinit var f5FloatingBtn: Button
    private lateinit var zoomScopeView: View
    private lateinit var hudView: TextView
    private lateinit var hudBg: GradientDrawable
    private lateinit var crosshairView: TextView
    private lateinit var keystrokesView: TextView
    private lateinit var screenFilterView: View

    private var isMenuExpanded = false
    private var isF5ButtonVisible = true
    private var isZoomScopeActive = false
    private var crosshairIndex = 0
    private val crosshairs = listOf("KAPALI", "+", "◎", "×", "•", "⌖", "❖")

    private var filterMode = 0
    private var isRgbEnabled = true
    private var isKeystrokesVisible = false
    private var stopwatchRunning = false
    private var stopwatchSeconds = 0
    private var potionSeconds = 0
    private var comboCount = 0

    private var frameCount = 0
    private var lastFpsTime = System.nanoTime()
    private var currentFps = 60
    private var currentPing = 0
    private var rgbHue = 0f

    private val clickTimestamps = mutableListOf<Long>()
    private val handler = Handler(Looper.getMainLooper())

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager

        val layoutType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }

        screenFilterView = View(this).apply { visibility = View.GONE }
        windowManager.addView(screenFilterView, WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT,
            layoutType, WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE,
            PixelFormat.TRANSLUCENT
        ))

        val scopeBg = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(Color.TRANSPARENT)
            setStroke(8, Color.parseColor("#CC000000"))
        }
        zoomScopeView = View(this).apply {
            background = scopeBg
            visibility = View.GONE
        }
        windowManager.addView(zoomScopeView, WindowManager.LayoutParams(
            650, 650, layoutType,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE,
            PixelFormat.TRANSLUCENT
        ).apply { gravity = Gravity.CENTER })

        crosshairView = TextView(this).apply {
            text = ""
            textSize = 24f
            setTextColor(Color.GREEN)
            visibility = View.GONE
        }
        windowManager.addView(crosshairView, WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT, WindowManager.LayoutParams.WRAP_CONTENT,
            layoutType, WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE,
            PixelFormat.TRANSLUCENT
        ).apply { gravity = Gravity.CENTER })

        val ksBg = GradientDrawable().apply {
            setColor(Color.parseColor("#990D1117"))
            cornerRadius = 14f
            setStroke(2, Color.parseColor("#58A6FF"))
        }
        keystrokesView = TextView(this).apply {
            text = "     [ W ]\n[ A ] [ S ] [ D ]\n[ LMB ] [ RMB ]"
            textSize = 10f
            gravity = Gravity.CENTER
            setTextColor(Color.WHITE)
            background = ksBg
            setPadding(16, 12, 16, 12)
            visibility = View.GONE
        }
        windowManager.addView(keystrokesView, WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT, WindowManager.LayoutParams.WRAP_CONTENT,
            layoutType, WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE,
            PixelFormat.TRANSLUCENT
        ).apply { gravity = Gravity.BOTTOM or Gravity.START; x = 24; y = 140 })

        hudBg = GradientDrawable().apply {
            setColor(Color.parseColor("#CC0D1117"))
            cornerRadius = 22f
            setStroke(3, Color.CYAN)
        }
        hudView = TextView(this).apply {
            text = "Yükleniyor..."
            textSize = 10.5f
            setTextColor(Color.WHITE)
            background = hudBg
            setPadding(22, 10, 22, 10)
        }
        windowManager.addView(hudView, WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT, WindowManager.LayoutParams.WRAP_CONTENT,
            layoutType, WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE,
            PixelFormat.TRANSLUCENT
        ).apply { gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL; y = 10 })

        val f5Bg = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(Color.parseColor("#CC1F6FEB"))
            setStroke(3, Color.WHITE)
        }
        f5FloatingBtn = Button(this).apply {
            text = "F5"
            textSize = 13f
            setTextColor(Color.WHITE)
            background = f5Bg
            setOnClickListener {
                thread {
                    try {
                        Instrumentation().sendKeyDownUpSync(KeyEvent.KEYCODE_F5)
                    } catch (_: Exception) {}
                }
            }
        }
        val f5Params = WindowManager.LayoutParams(
            125, 125, layoutType,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply { gravity = Gravity.CENTER_VERTICAL or Gravity.END; x = 30; y = -50 }

        makeDraggable(f5FloatingBtn, f5Params)
        windowManager.addView(f5FloatingBtn, f5Params)

        val menuBg = GradientDrawable().apply {
            setColor(Color.parseColor("#EE161B22"))
            cornerRadius = 20f
            setStroke(2, Color.parseColor("#00F5D4"))
        }
        menuLayout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = menuBg
            setPadding(14, 10, 14, 10)
        }

        val toggleHeader = Button(this).apply {
            text = "⚡"
            textSize = 13f
            setBackgroundColor(Color.parseColor("#1F6FEB"))
            setTextColor(Color.WHITE)
            setOnClickListener {
                isMenuExpanded = !isMenuExpanded
                modulesScroll.visibility = if (isMenuExpanded) View.VISIBLE else View.GONE
                text = if (isMenuExpanded) "⚡ ULTRA v5 [GİZLE]" else "⚡"
            }
        }

        modulesScroll = ScrollView(this).apply {
            visibility = View.GONE
            layoutParams = LinearLayout.LayoutParams(440, 560)
        }
        val modulesContainer = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }

        modulesContainer.addView(createBtn("🎥 F5 Perspektif Butonu: AÇIK") { btn ->
            isF5ButtonVisible = !isF5ButtonVisible
            f5FloatingBtn.visibility = if (isF5ButtonVisible) View.VISIBLE else View.GONE
            btn.text = if (isF5ButtonVisible) "🎥 F5 Perspektif Butonu: AÇIK" else "🎥 F5 Perspektif Butonu: KAPALI"
        })

        modulesContainer.addView(createBtn("🔭 Zoom Dürbün Odak: KAPALI") { btn ->
            isZoomScopeActive = !isZoomScopeActive
            zoomScopeView.visibility = if (isZoomScopeActive) View.VISIBLE else View.GONE
            btn.text = if (isZoomScopeActive) "🔭 Zoom Dürbün Odak: AÇIK" else "🔭 Zoom Dürbün Odak: KAPALI"
        })

        modulesContainer.addView(createBtn("🎯 Crosshair: KAPALI") { btn ->
            crosshairIndex = (crosshairIndex + 1) % crosshairs.size
            if (crosshairIndex == 0) crosshairView.visibility = View.GONE
            else {
                crosshairView.visibility = View.VISIBLE
                crosshairView.text = crosshairs[crosshairIndex]
            }
            btn.text = "🎯 Crosshair: ${crosshairs[crosshairIndex]}"
        })

        modulesContainer.addView(createBtn("🌈 RGB Gökkuşağı: AÇIK") { btn ->
            isRgbEnabled = !isRgbEnabled
            btn.text = if (isRgbEnabled) "🌈 RGB Gökkuşağı: AÇIK" else "🌈 RGB Gökkuşağı: KAPALI"
        })

        modulesContainer.addView(createBtn("💡 Ekran Filtresi: YOK") { btn ->
            filterMode = (filterMode + 1) % 3
            when (filterMode) {
                0 -> { screenFilterView.visibility = View.GONE; btn.text = "💡 Ekran Filtresi: YOK" }
                1 -> { screenFilterView.visibility = View.VISIBLE; screenFilterView.setBackgroundColor(Color.argb(35, 255, 255, 220)); btn.text = "💡 Filtre: FULLBRIGHT" }
                2 -> { screenFilterView.visibility = View.VISIBLE; screenFilterView.setBackgroundColor(Color.argb(45, 255, 160, 40)); btn.text = "💡 Filtre: GECE MODU" }
            }
        })

        modulesContainer.addView(createBtn("⌨️ Keystrokes HUD: KAPALI") { btn ->
            isKeystrokesVisible = !isKeystrokesVisible
            keystrokesView.visibility = if (isKeystrokesVisible) View.VISIBLE else View.GONE
            btn.text = if (isKeystrokesVisible) "⌨️ Keystrokes HUD: AÇIK" else "⌨️ Keystrokes HUD: KAPALI"
        })

        modulesContainer.addView(createBtn("⚔️ Combo (+1 Hit)") { comboCount++ })
        modulesContainer.addView(createBtn("🔄 Combo Sıfırla") { comboCount = 0 })
        modulesContainer.addView(createBtn("🧪 İksir Sayacı (3:00)") { potionSeconds = 180 })
        modulesContainer.addView(createBtn("⏱ Kronometre Başlat/Sıfırla") {
            if (!stopwatchRunning) stopwatchRunning = true else { stopwatchRunning = false; stopwatchSeconds = 0 }
        })
        modulesContainer.addView(createBtn("🖱 CPS Test Butonu") { clickTimestamps.add(System.currentTimeMillis()) })
        modulesContainer.addView(createBtn("❌ CLIENTİ KAPAT") { stopSelf() }.apply { setTextColor(Color.parseColor("#FF7B72")) })

        modulesScroll.addView(modulesContainer)
        menuLayout.addView(toggleHeader)
        menuLayout.addView(modulesScroll)

        val menuParams = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT, WindowManager.LayoutParams.WRAP_CONTENT,
            layoutType, WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE, PixelFormat.TRANSLUCENT
        ).apply { gravity = Gravity.TOP or Gravity.START; x = 18; y = 110 }

        makeDraggable(menuLayout, menuParams)
        windowManager.addView(menuLayout, menuParams)
        startEngines()
    }

    private fun makeDraggable(view: View, params: WindowManager.LayoutParams) {
        view.setOnTouchListener(object : View.OnTouchListener {
            private var initialX = 0; private var initialY = 0
            private var initialTouchX = 0f; private var initialTouchY = 0f
            private var isDragging = false

            override fun onTouch(v: View, event: MotionEvent): Boolean {
                when (event.action) {
                    MotionEvent.ACTION_DOWN -> {
                        initialX = params.x; initialY = params.y
                        initialTouchX = event.rawX; initialTouchY = event.rawY
                        isDragging = false
                        return false
                    }
                    MotionEvent.ACTION_MOVE -> {
                        val dx = (event.rawX - initialTouchX).toInt()
                        val dy = (event.rawY - initialTouchY).toInt()
                        if (Math.abs(dx) > 10 || Math.abs(dy) > 10) {
                            isDragging = true
                            params.x = initialX + dx
                            params.y = initialY + dy
                            windowManager.updateViewLayout(view, params)
                        }
                        return isDragging
                    }
                }
                return false
            }
        })
    }

    private fun createBtn(label: String, onClick: (Button) -> Unit): Button {
        return Button(this).apply {
            text = label
            textSize = 10f
            setTextColor(Color.WHITE)
            setBackgroundColor(Color.parseColor("#21262D"))
            setOnClickListener { onClick(this) }
        }
    }

    private fun getBatteryPercentage(): Int {
        val intent = registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val level = intent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = intent?.getIntExtra(BatteryManager.EXTRA_SCALE, -1) ?: -1
        return if (level >= 0 && scale > 0) (level * 100) / scale else 100
    }

    private fun getFreeRamMb(): Long {
        val am = getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val memInfo = ActivityManager.MemoryInfo()
        am.getMemoryInfo(memInfo)
        return memInfo.availMem / (1024 * 1024)
    }

    private fun startEngines() {
        Choreographer.getInstance().postFrameCallback(object : Choreographer.FrameCallback {
            override fun doFrame(frameTimeNanos: Long) {
                frameCount++
                val elapsed = frameTimeNanos - lastFpsTime
                if (elapsed >= 1_000_000_000L) {
                    currentFps = frameCount; frameCount = 0; lastFpsTime = frameTimeNanos
                }
                Choreographer.getInstance().postFrameCallback(this)
            }
        })

        thread {
            while (!Thread.currentThread().isInterrupted) {
                try {
                    val start = System.currentTimeMillis()
                    Socket().use { it.connect(InetSocketAddress("1.1.1.1", 53), 1500) }
                    currentPing = (System.currentTimeMillis() - start).toInt()
                } catch (_: Exception) { currentPing = 999 }
                try { Thread.sleep(3000) } catch (_: InterruptedException) { break }
            }
        }

        handler.post(object : Runnable {
            override fun run() {
                if (stopwatchRunning) stopwatchSeconds++
                if (potionSeconds > 0) potionSeconds--
                handler.postDelayed(this, 1000)
            }
        })

        handler.post(object : Runnable {
            override fun run() {
                if (isRgbEnabled) {
                    rgbHue = (rgbHue + 6f) % 360f
                    val rgbColor = Color.HSVToColor(floatArrayOf(rgbHue, 0.85f, 1f))
                    hudBg.setStroke(3, rgbColor)
                    crosshairView.setTextColor(rgbColor)
                }
                val now = System.currentTimeMillis()
                clickTimestamps.removeAll { now - it > 1000L }
                val timeStr = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date())
                val extra = mutableListOf<String>()
                if (comboCount > 0) extra.add("COMBO:$comboCount")
                if (potionSeconds > 0) extra.add("🧪${potionSeconds / 60}:${String.format("%02d", potionSeconds % 60)}")
                if (stopwatchRunning) extra.add("⏱${stopwatchSeconds}s")
                val extraStr = if (extra.isNotEmpty()) " | " + extra.joinToString(" | ") else ""
                hudView.text = "FPS:$currentFps | ${currentPing}ms | CPS:${clickTimestamps.size} | 🔋%${getBatteryPercentage()} | RAM:${getFreeRamMb()}MB | $timeStr$extraStr"
                handler.postDelayed(this, 100)
            }
        })
    }

    override fun onDestroy() {
        super.onDestroy()
        handler.removeCallbacksAndMessages(null)
        listOf(menuLayout, f5FloatingBtn, zoomScopeView, hudView, crosshairView, keystrokesView, screenFilterView).forEach {
            try { windowManager.removeView(it) } catch (_: Exception) {}
        }
    }
}

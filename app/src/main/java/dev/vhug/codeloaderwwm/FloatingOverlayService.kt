package dev.vhug.codeloaderwwm

import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast

class FloatingOverlayService : Service() {

    private lateinit var wm: WindowManager
    private val handler = Handler(Looper.getMainLooper())

    private var hudView: LinearLayout? = null
    private var hudParams: WindowManager.LayoutParams? = null
    private var pillView: TextView? = null
    private var pillParams: WindowManager.LayoutParams? = null

    private val pinViews = mutableListOf<TextView>()
    private val pinParamsList = mutableListOf<WindowManager.LayoutParams>()

    private lateinit var tvProg: TextView
    private lateinit var tvCode: TextView
    private lateinit var tvStatus: TextView
    private lateinit var btnAuto: Button
    private lateinit var btnCalibrate: Button
    private lateinit var btnPrev: Button

    private var isRunningAuto = false
    private var isCalibrating = false
    private val history = mutableListOf<String>()

    companion object {
        @Volatile
        var isServiceRunning = false
            private set
        private const val CHANNEL_ID = "codeloader_wwm_overlay"
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        isServiceRunning = true
        wm = getSystemService(WINDOW_SERVICE) as WindowManager
        startForegroundCompat()
        createHud()
        createCollapsedPill()
        refreshDisplay()
    }

    override fun onDestroy() {
        isRunningAuto = false
        handler.removeCallbacksAndMessages(null)
        removeCalibrationPins()
        hudView?.let { runCatching { wm.removeView(it) } }
        pillView?.let { runCatching { wm.removeView(it) } }
        isServiceRunning = false
        super.onDestroy()
    }

    private fun startForegroundCompat() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val ch = NotificationChannel(
                CHANNEL_ID,
                "CodeLoader WWM Overlay",
                NotificationManager.IMPORTANCE_LOW
            )
            getSystemService(NotificationManager::class.java)?.createNotificationChannel(ch)
            val notif = Notification.Builder(this, CHANNEL_ID)
                .setContentTitle("CodeLoader WWM đang chạy")
                .setContentText("Khung nổi hỗ trợ nhập giftcode WWM")
                .setSmallIcon(android.R.drawable.ic_menu_send)
                .build()
            startForeground(101, notif)
        }
    }

    private fun overlayType(): Int =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }

    private fun dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()

    private fun roundedBg(fill: Int, stroke: Int? = null, radiusDp: Int = 12): GradientDrawable {
        return GradientDrawable().apply {
            setColor(fill)
            cornerRadius = dp(radiusDp).toFloat()
            if (stroke != null) setStroke(dp(1), stroke)
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun makeDraggable(view: View, params: WindowManager.LayoutParams) {
        var initX = 0
        var initY = 0
        var touchX = 0f
        var touchY = 0f
        var moved = false
        view.setOnTouchListener { v, ev ->
            when (ev.action) {
                MotionEvent.ACTION_DOWN -> {
                    initX = params.x
                    initY = params.y
                    touchX = ev.rawX
                    touchY = ev.rawY
                    moved = false
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = (ev.rawX - touchX).toInt()
                    val dy = (ev.rawY - touchY).toInt()
                    if (kotlin.math.abs(dx) > 6 || kotlin.math.abs(dy) > 6) moved = true
                    params.x = initX + dx
                    params.y = initY + dy
                    runCatching { wm.updateViewLayout(view, params) }
                    true
                }
                MotionEvent.ACTION_UP -> {
                    if (!moved) v.performClick()
                    true
                }
                else -> false
            }
        }
    }

    private fun createHud() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(12), dp(10), dp(12), dp(12))
            background = roundedBg(Color.parseColor("#EE161C1A"), Color.parseColor("#44E3E2DA"), 14)
        }

        // Header bar (draggable)
        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, 0, 0, dp(6))
        }
        tvProg = TextView(this).apply {
            textSize = 12f
            setTextColor(Color.parseColor("#9FC7B8"))
            typeface = Typeface.MONOSPACE
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        val btnMin = TextView(this).apply {
            text = "Thu gọn"
            textSize = 11f
            setTextColor(Color.parseColor("#A7AFA6"))
            setPadding(dp(8), dp(4), dp(8), dp(4))
            setOnClickListener { setCollapsed(true) }
        }
        val btnClose = TextView(this).apply {
            text = "✕"
            textSize = 14f
            setTextColor(Color.parseColor("#FCA5A5"))
            setPadding(dp(8), dp(4), dp(4), dp(4))
            setOnClickListener { stopSelf() }
        }
        header.addView(tvProg)
        header.addView(btnMin)
        header.addView(btnClose)
        root.addView(header)

        // Code box
        tvCode = TextView(this).apply {
            textSize = 16f
            setTextColor(Color.parseColor("#9FC7B8"))
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            gravity = Gravity.CENTER
            setPadding(dp(10), dp(8), dp(10), dp(8))
            background = roundedBg(Color.parseColor("#FF0F1412"), Color.parseColor("#33E3E2DA"), 8)
            setOnClickListener { manualCopyAndAdvance() }
        }
        root.addView(tvCode)

        tvStatus = TextView(this).apply {
            textSize = 11f
            setTextColor(Color.parseColor("#B7C2B9"))
            gravity = Gravity.CENTER
            setPadding(0, dp(5), 0, dp(6))
        }
        root.addView(tvStatus)

        // Row 1: Manual controls (Prev / Copy & Next)
        val row1 = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, 0, 0, dp(6))
        }
        btnPrev = Button(this).apply {
            text = "← Lùi"
            textSize = 12f
            isAllCaps = false
            setTextColor(Color.parseColor("#E3E2DA"))
            background = roundedBg(Color.parseColor("#FF1F2725"), Color.parseColor("#33E3E2DA"), 8)
            layoutParams = LinearLayout.LayoutParams(0, dp(38), 0.35f).apply { rightMargin = dp(6) }
            setOnClickListener { rewindOne() }
        }
        val btnCopyNext = Button(this).apply {
            text = "Copy & Tiếp →"
            textSize = 12f
            isAllCaps = false
            setTextColor(Color.parseColor("#161C1A"))
            typeface = Typeface.DEFAULT_BOLD
            background = roundedBg(Color.parseColor("#FF9FC7B8"), null, 8)
            layoutParams = LinearLayout.LayoutParams(0, dp(38), 0.65f)
            setOnClickListener { manualCopyAndAdvance() }
        }
        row1.addView(btnPrev)
        row1.addView(btnCopyNext)
        root.addView(row1)

        // Row 2: 3-point Calibration + Auto Play
        val row2 = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
        }
        btnCalibrate = Button(this).apply {
            text = "Đặt 3 điểm"
            textSize = 12f
            isAllCaps = false
            setTextColor(Color.parseColor("#E3E2DA"))
            background = roundedBg(Color.parseColor("#FF1F2725"), Color.parseColor("#33E3E2DA"), 8)
            layoutParams = LinearLayout.LayoutParams(0, dp(40), 0.48f).apply { rightMargin = dp(6) }
            setOnClickListener { toggleCalibration() }
        }
        btnAuto = Button(this).apply {
            text = "▶ Chạy Auto"
            textSize = 12f
            isAllCaps = false
            setTextColor(Color.parseColor("#161C1A"))
            typeface = Typeface.DEFAULT_BOLD
            background = roundedBg(Color.parseColor("#FF9FC7B8"), null, 8)
            layoutParams = LinearLayout.LayoutParams(0, dp(40), 0.52f)
            setOnClickListener { toggleAutoRun() }
        }
        row2.addView(btnCalibrate)
        row2.addView(btnAuto)
        root.addView(row2)

        val params = WindowManager.LayoutParams(
            dp(236),
            WindowManager.LayoutParams.WRAP_CONTENT,
            overlayType(),
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = dp(12)
            y = dp(72)
        }
        hudView = root
        hudParams = params
        attachParentDrag(header, root, params)
        wm.addView(root, params)
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun attachParentDrag(handle: View, target: View, params: WindowManager.LayoutParams) {
        var initX = 0
        var initY = 0
        var touchX = 0f
        var touchY = 0f
        handle.setOnTouchListener { _, ev ->
            when (ev.action) {
                MotionEvent.ACTION_DOWN -> {
                    initX = params.x
                    initY = params.y
                    touchX = ev.rawX
                    touchY = ev.rawY
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    params.x = initX + (ev.rawX - touchX).toInt()
                    params.y = initY + (ev.rawY - touchY).toInt()
                    runCatching { wm.updateViewLayout(target, params) }
                    true
                }
                else -> false
            }
        }
    }

    private fun createCollapsedPill() {
        val pill = TextView(this).apply {
            text = "WWM"
            textSize = 13f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.parseColor("#161C1A"))
            gravity = Gravity.CENTER
            background = roundedBg(Color.parseColor("#FF9FC7B8"), Color.parseColor("#FF161C1A"), 24)
            visibility = View.GONE
            setOnClickListener { setCollapsed(false) }
        }
        val params = WindowManager.LayoutParams(
            dp(54),
            dp(54),
            overlayType(),
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = dp(16)
            y = dp(120)
        }
        pillView = pill
        pillParams = params
        makeDraggable(pill, params)
        wm.addView(pill, params)
    }

    private fun setCollapsed(collapsed: Boolean) {
        hudView?.visibility = if (collapsed) View.GONE else View.VISIBLE
        pillView?.visibility = if (collapsed) View.VISIBLE else View.GONE
    }

    private fun refreshDisplay(statusMsg: String? = null) {
        val all = CodeStore.getCodes(this)
        val unused = CodeStore.getUnusedCodes(this)
        val usedCount = all.size - unused.size
        val targetCount = CodeStore.getPointCount(this)
        val pasteStep = CodeStore.getPasteStep(this)
        tvProg.text = "${usedCount}/${all.size} · còn ${unused.size}"
        tvCode.text = unused.firstOrNull() ?: if (all.isEmpty()) "Chưa tải code" else "Đã hết code!"
        btnPrev.isEnabled = history.isNotEmpty()
        btnPrev.alpha = if (history.isNotEmpty()) 1f else 0.45f

        val pts = CodeStore.getPoints(this)
        tvStatus.text = statusMsg ?: if (pts.size >= targetCount) {
            val pasteNote = if (pasteStep in 1..targetCount) " · Dán ở #$pasteStep" else ""
            "Đã lưu $targetCount điểm$pasteNote · Sẵn sàng"
        } else {
            "Chưa đặt đủ $targetCount điểm (hiện có ${pts.size})"
        }
        btnAuto.text = if (isRunningAuto) "⏸ Dừng" else "▶ Chạy Auto"
        btnCalibrate.text = if (isCalibrating) "Lưu $targetCount điểm" else "Đặt $targetCount điểm"
    }

    private fun manualCopyAndAdvance() {
        val unused = CodeStore.getUnusedCodes(this)
        val current = unused.firstOrNull() ?: return
        CodeStore.copyToClipboard(this, current)
        history.add(current)
        CodeStore.markUsed(this, current)
        refreshDisplay("✓ Đã copy: $current")
    }

    private fun rewindOne() {
        if (history.isEmpty()) return
        val prev = history.removeAt(history.lastIndex)
        CodeStore.unmarkUsed(this, prev)
        refreshDisplay("Đã lùi lại: $prev")
    }

    private fun toggleCalibration() {
        if (isRunningAuto) {
            isRunningAuto = false
        }
        val n = CodeStore.getPointCount(this)
        if (!isCalibrating) {
            isCalibrating = true
            spawnCalibrationPins()
            refreshDisplay("Kéo $n chấm nhỏ vào vị trí rồi bấm Lưu")
        } else {
            saveCalibrationPins()
            removeCalibrationPins()
            isCalibrating = false
            refreshDisplay("✓ Đã lưu $n tọa độ!")
        }
    }

    private fun spawnCalibrationPins() {
        removeCalibrationPins()
        val count = CodeStore.getPointCount(this)
        val pasteStep = CodeStore.getPasteStep(this)
        val saved = CodeStore.getPoints(this)
        val colors = listOf("#CC38BDF8", "#CCFBBF24", "#CC34D399", "#CCA78BFA", "#CCFB7185", "#CCFB923C")
        val dm = resources.displayMetrics
        val size = dp(26)
        val gap = dp(40)
        val startBaseX = (dm.widthPixels - gap * (count - 1)) / 2 - size / 2
        val defaultY = dm.heightPixels / 2 - size / 2

        for (i in 0 until count) {
            val stepNum = i + 1
            val isPaste = stepNum == pasteStep
            val pin = TextView(this).apply {
                text = if (isPaste) "${stepNum}*" else "$stepNum"
                textSize = 11f
                typeface = Typeface.DEFAULT_BOLD
                setTextColor(Color.parseColor("#111827"))
                gravity = Gravity.CENTER
                background = roundedBg(Color.parseColor(colors[i % colors.size]), Color.WHITE, 13)
            }
            val startX = if (i < saved.size) (saved[i].x - size / 2f).toInt() else startBaseX + i * gap
            val startY = if (i < saved.size) (saved[i].y - size / 2f).toInt() else defaultY
            val params = WindowManager.LayoutParams(
                size,
                size,
                overlayType(),
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
                PixelFormat.TRANSLUCENT
            ).apply {
                gravity = Gravity.TOP or Gravity.START
                x = startX
                y = startY
            }
            makeDraggable(pin, params)
            pinViews.add(pin)
            pinParamsList.add(params)
            wm.addView(pin, params)
        }
    }

    private fun saveCalibrationPins() {
        val pts = pinViews.map { pin ->
            val loc = IntArray(2)
            pin.getLocationOnScreen(loc)
            PointF2(loc[0] + pin.width / 2f, loc[1] + pin.height / 2f)
        }
        if (pts.isNotEmpty()) CodeStore.savePoints(this, pts)
    }

    private fun removeCalibrationPins() {
        pinViews.forEach { runCatching { wm.removeView(it) } }
        pinViews.clear()
        pinParamsList.clear()
    }

    private fun toggleAutoRun() {
        if (isRunningAuto) {
            isRunningAuto = false
            handler.removeCallbacksAndMessages(null)
            refreshDisplay("Đã tạm dừng Auto")
            return
        }
        val count = CodeStore.getPointCount(this)
        val pts = CodeStore.getPoints(this)
        if (pts.size < count) {
            Toast.makeText(this, "Hãy bấm 'Đặt $count điểm' trước!", Toast.LENGTH_SHORT).show()
            return
        }
        if (!AutoClickService.isConnected()) {
            Toast.makeText(this, "Chưa bật quyền Trợ năng (Accessibility)!", Toast.LENGTH_LONG).show()
            return
        }
        isRunningAuto = true
        refreshDisplay("Đang chạy Auto...")
        runNextAutoCycle()
    }

    private fun runNextAutoCycle() {
        if (!isRunningAuto) return
        val unused = CodeStore.getUnusedCodes(this)
        val code = unused.firstOrNull()
        if (code == null) {
            isRunningAuto = false
            refreshDisplay("✓ Đã nhập xong toàn bộ code!")
            return
        }
        val count = CodeStore.getPointCount(this)
        val pts = CodeStore.getPoints(this).take(count)
        val svc = AutoClickService.instance
        if (pts.size < count || svc == null) {
            isRunningAuto = false
            refreshDisplay("Thiếu tọa độ hoặc mất Trợ năng")
            return
        }

        val stepMs = CodeStore.getStepDelayMs(this)
        val cycleMs = CodeStore.getCycleDelayMs(this)
        val pasteStep = CodeStore.getPasteStep(this)
        val longPress = CodeStore.isLongPressPaste(this)

        CodeStore.copyToClipboard(this, code)
        refreshDisplay("Đang nhập: $code")

        fun runStep(idx: Int) {
            if (!isRunningAuto) return
            if (idx >= pts.size) {
                history.add(code)
                CodeStore.markUsed(this, code)
                refreshDisplay("✓ Đã gửi: $code")
                handler.postDelayed({ runNextAutoCycle() }, cycleMs)
                return
            }
            val p = pts[idx]
            val stepNum = idx + 1
            val isPastePoint = stepNum == pasteStep

            svc.tap(p.x, p.y, 60L) { ok ->
                if (!isRunningAuto || !ok) return@tap
                if (isPastePoint) {
                    val doPasteAndNext = Runnable {
                        if (!isRunningAuto) return@Runnable
                        svc.pasteTextIntoFocused(code)
                        handler.postDelayed({ runStep(idx + 1) }, stepMs)
                    }
                    if (longPress) {
                        handler.postDelayed({
                            if (!isRunningAuto) return@postDelayed
                            svc.tap(p.x, p.y, 550L) { okLp ->
                                if (!isRunningAuto || !okLp) return@tap
                                handler.postDelayed(doPasteAndNext, 180L)
                            }
                        }, stepMs)
                    } else {
                        handler.postDelayed(doPasteAndNext, 180L)
                    }
                } else {
                    handler.postDelayed({ runStep(idx + 1) }, stepMs)
                }
            }
        }

        runStep(0)
    }
}

package dev.vhug.codeloaderwwm

import android.app.AlertDialog
import android.content.Intent
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.text.Editable
import android.text.TextWatcher
import android.view.Gravity
import android.widget.Button
import android.widget.CheckBox
import android.widget.EditText
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity

class MainActivity : AppCompatActivity() {

    private lateinit var tvStatus: TextView
    private lateinit var tvPerms: TextView
    private lateinit var tvCoords: TextView
    private lateinit var tvPointCount: TextView
    private lateinit var tvPasteStep: TextView
    private lateinit var tvDelay: TextView
    private lateinit var btnOverlay: Button
    private lateinit var btnAcc: Button
    private lateinit var btnLaunch: Button
    private lateinit var btnFilterAll: Button
    private lateinit var btnFilterUnused: Button
    private lateinit var btnFilterUsed: Button
    private lateinit var etSearch: EditText
    private lateinit var tvListCount: TextView
    private lateinit var listContainer: LinearLayout
    private var filterMode = "all" // "all", "unused", "used"

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(buildUi())
        syncCodes()
        checkForUpdates(silent = true)
    }

    override fun onResume() {
        super.onResume()
        refreshState()
    }

    private fun dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()

    private fun cardBg(): GradientDrawable = GradientDrawable().apply {
        setColor(Color.parseColor("#FF1F2725"))
        cornerRadius = dp(12).toFloat()
        setStroke(dp(1), Color.parseColor("#22E3E2DA"))
    }

    private fun btnBg(primary: Boolean): GradientDrawable = GradientDrawable().apply {
        setColor(Color.parseColor(if (primary) "#FF9FC7B8" else "#FF161C1A"))
        cornerRadius = dp(10).toFloat()
        if (!primary) setStroke(dp(1), Color.parseColor("#33E3E2DA"))
    }

    private fun buildUi(): ScrollView {
        val scroll = ScrollView(this).apply {
            setBackgroundColor(Color.parseColor("#FF161C1A"))
        }
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(24), dp(18), dp(32))
        }

        val headerRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, 0, 0, dp(16))
        }
        val avatar = ImageView(this).apply {
            setImageResource(R.drawable.app_avatar)
            layoutParams = LinearLayout.LayoutParams(dp(56), dp(56)).apply { rightMargin = dp(12) }
        }
        val titleCol = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
        }
        val title = TextView(this).apply {
            text = "CodeLoader WWM (v${currentVersionName()})"
            textSize = 20f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.parseColor("#E3E2DA"))
        }
        val sub = TextView(this).apply {
            text = "Tự động lấy giftcode từ API web và nhập bằng 3 tọa độ nổi trên game."
            textSize = 13f
            setTextColor(Color.parseColor("#A7AFA6"))
            setPadding(0, dp(2), 0, 0)
        }
        titleCol.addView(title)
        titleCol.addView(sub)
        headerRow.addView(avatar)
        headerRow.addView(titleCol)
        root.addView(headerRow)

        // Card 1: Codes Status
        val cardCodes = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = cardBg()
            setPadding(dp(14), dp(14), dp(14), dp(14))
        }
        tvStatus = TextView(this).apply {
            textSize = 14f
            setTextColor(Color.parseColor("#E3E2DA"))
            setPadding(0, 0, 0, dp(10))
        }
        val rowSync = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        val btnSync = Button(this).apply {
            text = "Cập nhật API"
            isAllCaps = false
            setTextColor(Color.parseColor("#161C1A"))
            typeface = Typeface.DEFAULT_BOLD
            background = btnBg(true)
            layoutParams = LinearLayout.LayoutParams(0, dp(44), 1f).apply { rightMargin = dp(8) }
            setOnClickListener { syncCodes() }
        }
        val btnReset = Button(this).apply {
            text = "Đặt lại đã dùng"
            isAllCaps = false
            setTextColor(Color.parseColor("#E3E2DA"))
            background = btnBg(false)
            layoutParams = LinearLayout.LayoutParams(0, dp(44), 1f)
            setOnClickListener {
                CodeStore.resetUsed(this@MainActivity)
                refreshState()
                Toast.makeText(this@MainActivity, "Đã đặt lại trạng thái code", Toast.LENGTH_SHORT).show()
            }
        }
        rowSync.addView(btnSync)
        rowSync.addView(btnReset)
        cardCodes.addView(tvStatus)
        cardCodes.addView(rowSync)
        root.addView(cardCodes, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(12) })

        // Card 2: Permissions
        val cardPerm = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = cardBg()
            setPadding(dp(14), dp(14), dp(14), dp(14))
        }
        tvPerms = TextView(this).apply {
            textSize = 13f
            setTextColor(Color.parseColor("#E3E2DA"))
            setPadding(0, 0, 0, dp(10))
        }
        btnOverlay = Button(this).apply {
            text = "1. Cấp quyền Hiển thị trên ứng dụng khác"
            isAllCaps = false
            setTextColor(Color.parseColor("#E3E2DA"))
            background = btnBg(false)
            layoutParams = LinearLayout.LayoutParams(-1, dp(44)).apply { bottomMargin = dp(8) }
            setOnClickListener {
                val intent = Intent(
                    Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    Uri.parse("package:$packageName")
                )
                startActivity(intent)
            }
        }
        btnAcc = Button(this).apply {
            text = "2. Bật Trợ năng (CodeLoader WWM)"
            isAllCaps = false
            setTextColor(Color.parseColor("#E3E2DA"))
            background = btnBg(false)
            layoutParams = LinearLayout.LayoutParams(-1, dp(44))
            setOnClickListener {
                startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
            }
        }
        cardPerm.addView(tvPerms)
        cardPerm.addView(btnOverlay)
        cardPerm.addView(btnAcc)
        root.addView(cardPerm, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(12) })

        // Card 3: Timing & Paste Mode
        val cardCfg = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = cardBg()
            setPadding(dp(14), dp(14), dp(14), dp(14))
        }
        // Stepper row: Point Count (1..6)
        val rowCount = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, 0, 0, dp(8))
        }
        tvPointCount = TextView(this).apply {
            textSize = 13f
            setTextColor(Color.parseColor("#E3E2DA"))
            layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
        }
        val btnCountMinus = Button(this).apply {
            text = "−"
            textSize = 16f
            setTextColor(Color.parseColor("#E3E2DA"))
            background = btnBg(false)
            layoutParams = LinearLayout.LayoutParams(dp(40), dp(34)).apply { rightMargin = dp(6) }
            setOnClickListener {
                CodeStore.setPointCount(this@MainActivity, CodeStore.getPointCount(this@MainActivity) - 1)
                refreshState()
            }
        }
        val btnCountPlus = Button(this).apply {
            text = "+"
            textSize = 16f
            setTextColor(Color.parseColor("#161C1A"))
            typeface = Typeface.DEFAULT_BOLD
            background = btnBg(true)
            layoutParams = LinearLayout.LayoutParams(dp(40), dp(34))
            setOnClickListener {
                CodeStore.setPointCount(this@MainActivity, CodeStore.getPointCount(this@MainActivity) + 1)
                refreshState()
            }
        }
        rowCount.addView(tvPointCount)
        rowCount.addView(btnCountMinus)
        rowCount.addView(btnCountPlus)

        // Stepper row: Paste Step (0..N)
        val rowPaste = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, 0, 0, dp(8))
        }
        tvPasteStep = TextView(this).apply {
            textSize = 13f
            setTextColor(Color.parseColor("#E3E2DA"))
            layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
        }
        val btnPasteMinus = Button(this).apply {
            text = "−"
            textSize = 16f
            setTextColor(Color.parseColor("#E3E2DA"))
            background = btnBg(false)
            layoutParams = LinearLayout.LayoutParams(dp(40), dp(34)).apply { rightMargin = dp(6) }
            setOnClickListener {
                CodeStore.setPasteStep(this@MainActivity, CodeStore.getPasteStep(this@MainActivity) - 1)
                refreshState()
            }
        }
        val btnPastePlus = Button(this).apply {
            text = "+"
            textSize = 16f
            setTextColor(Color.parseColor("#161C1A"))
            typeface = Typeface.DEFAULT_BOLD
            background = btnBg(true)
            layoutParams = LinearLayout.LayoutParams(dp(40), dp(34))
            setOnClickListener {
                val maxN = CodeStore.getPointCount(this@MainActivity)
                CodeStore.setPasteStep(this@MainActivity, minOf(maxN, CodeStore.getPasteStep(this@MainActivity) + 1))
                refreshState()
            }
        }
        rowPaste.addView(tvPasteStep)
        rowPaste.addView(btnPasteMinus)
        rowPaste.addView(btnPastePlus)

        tvCoords = TextView(this).apply {
            textSize = 12f
            setTextColor(Color.parseColor("#9FC7B8"))
            setPadding(0, 0, 0, dp(8))
        }
        tvDelay = TextView(this).apply {
            textSize = 13f
            setTextColor(Color.parseColor("#E3E2DA"))
        }
        val seek = SeekBar(this).apply {
            max = 2200
            progress = (CodeStore.getCycleDelayMs(this@MainActivity) - 500).toInt().coerceIn(0, 2200)
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(sb: SeekBar?, p: Int, fromUser: Boolean) {
                    val ms = 500L + p
                    CodeStore.setCycleDelayMs(this@MainActivity, ms)
                    tvDelay.text = "Độ trễ giữa mỗi code: ${ms}ms"
                }
                override fun onStartTrackingTouch(sb: SeekBar?) {}
                override fun onStopTrackingTouch(sb: SeekBar?) {}
            })
        }
        val cbLongPress = CheckBox(this).apply {
            text = "Nhấn giữ điểm dán (550ms) để hiện menu Dán"
            setTextColor(Color.parseColor("#E3E2DA"))
            isChecked = CodeStore.isLongPressPaste(this@MainActivity)
            setOnCheckedChangeListener { _, checked ->
                CodeStore.setLongPressPaste(this@MainActivity, checked)
            }
        }
        cardCfg.addView(rowCount)
        cardCfg.addView(rowPaste)
        cardCfg.addView(tvCoords)
        cardCfg.addView(tvDelay)
        cardCfg.addView(seek)
        cardCfg.addView(cbLongPress)
        root.addView(cardCfg, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(16) })

        btnLaunch = Button(this).apply {
            text = "Bật Khung Nổi (Overlay)"
            textSize = 15f
            typeface = Typeface.DEFAULT_BOLD
            isAllCaps = false
            setTextColor(Color.parseColor("#161C1A"))
            gravity = Gravity.CENTER
            background = btnBg(true)
            layoutParams = LinearLayout.LayoutParams(-1, dp(52)).apply { bottomMargin = dp(10) }
            setOnClickListener { toggleOverlay() }
        }
        root.addView(btnLaunch)

        val btnCheckUpdate = Button(this).apply {
            text = "Kiểm tra bản cập nhật mới (GitHub)"
            textSize = 13f
            isAllCaps = false
            setTextColor(Color.parseColor("#9FC7B8"))
            background = btnBg(false)
            layoutParams = LinearLayout.LayoutParams(-1, dp(44)).apply { bottomMargin = dp(14) }
            setOnClickListener { checkForUpdates(silent = false) }
        }
        root.addView(btnCheckUpdate)

        // Card 4: Giftcode List (All / Unused / Used + Search)
        val cardList = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = cardBg()
            setPadding(dp(14), dp(14), dp(14), dp(14))
        }
        val listTitle = TextView(this).apply {
            text = "Danh sách Giftcode"
            textSize = 15f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.parseColor("#E3E2DA"))
            setPadding(0, 0, 0, dp(8))
        }
        val filterRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, 0, 0, dp(8))
        }
        btnFilterAll = Button(this).apply {
            text = "Tất cả"
            textSize = 12f
            isAllCaps = false
            layoutParams = LinearLayout.LayoutParams(0, dp(36), 1f).apply { rightMargin = dp(6) }
            setOnClickListener { filterMode = "all"; renderCodeList() }
        }
        btnFilterUnused = Button(this).apply {
            text = "Chưa dùng"
            textSize = 12f
            isAllCaps = false
            layoutParams = LinearLayout.LayoutParams(0, dp(36), 1f).apply { rightMargin = dp(6) }
            setOnClickListener { filterMode = "unused"; renderCodeList() }
        }
        btnFilterUsed = Button(this).apply {
            text = "Đã dùng"
            textSize = 12f
            isAllCaps = false
            layoutParams = LinearLayout.LayoutParams(0, dp(36), 1f)
            setOnClickListener { filterMode = "used"; renderCodeList() }
        }
        filterRow.addView(btnFilterAll)
        filterRow.addView(btnFilterUnused)
        filterRow.addView(btnFilterUsed)

        etSearch = EditText(this).apply {
            hint = "Tìm mã code..."
            textSize = 14f
            setTextColor(Color.parseColor("#E3E2DA"))
            setHintTextColor(Color.parseColor("#8E948D"))
            setPadding(dp(12), dp(8), dp(12), dp(8))
            background = btnBg(false)
            isSingleLine = true
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(8) }
            addTextChangedListener(object : TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
                override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) { renderCodeList() }
                override fun afterTextChanged(s: Editable?) {}
            })
        }
        tvListCount = TextView(this).apply {
            textSize = 12f
            setTextColor(Color.parseColor("#8E948D"))
            setPadding(0, 0, 0, dp(8))
        }
        listContainer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }

        cardList.addView(listTitle)
        cardList.addView(filterRow)
        cardList.addView(etSearch)
        cardList.addView(tvListCount)
        cardList.addView(listContainer)
        root.addView(cardList)

        scroll.addView(root)
        return scroll
    }

    private fun currentVersionName(): String {
        return try {
            packageManager.getPackageInfo(packageName, 0).versionName ?: "1.0.0"
        } catch (_: Exception) {
            "1.0.0"
        }
    }

    private fun checkForUpdates(silent: Boolean) {
        val cur = currentVersionName()
        Thread {
            val res = CodeStore.checkAppUpdate(cur)
            runOnUiThread {
                res.onSuccess { info ->
                    if (info.hasUpdate) {
                        AlertDialog.Builder(this)
                            .setTitle("Có bản mới: ${info.latestVersion}")
                            .setMessage("Phiên bản hiện tại: v$cur\nPhiên bản mới: ${info.latestVersion}\n\n${info.notes}")
                            .setPositiveButton("Tải bản mới (.apk)") { _, _ ->
                                // Tắt khung nổi trước khi cài đặt để Android không khóa nút Cài đặt (Tapjacking protection)
                                stopService(Intent(this, FloatingOverlayService::class.java))
                                startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(info.downloadUrl)))
                            }
                            .setNegativeButton("Để sau", null)
                            .show()
                    } else if (!silent) {
                        Toast.makeText(this, "Bạn đang dùng bản mới nhất (v$cur)!", Toast.LENGTH_SHORT).show()
                    }
                }.onFailure { err ->
                    if (!silent) {
                        Toast.makeText(this, "Không kiểm tra được cập nhật: ${err.message}", Toast.LENGTH_SHORT).show()
                    }
                }
            }
        }.start()
    }

    private fun syncCodes() {
        tvStatus.text = "Đang đồng bộ danh sách code từ web..."
        Thread {
            val res = CodeStore.fetchCodesFromApi(this)
            runOnUiThread {
                res.onFailure {
                    Toast.makeText(this, "Lỗi tải API: ${it.message}", Toast.LENGTH_SHORT).show()
                }
                refreshState()
            }
        }.start()
    }

    private fun refreshState() {
        val all = CodeStore.getCodes(this)
        val unused = CodeStore.getUnusedCodes(this)
        tvStatus.text = "Tổng code còn hạn: ${all.size} · Chưa dùng: ${unused.size} · Đã dùng: ${all.size - unused.size}"

        val hasOverlay = Settings.canDrawOverlays(this)
        val hasAcc = AutoClickService.isConnected()
        tvPerms.text = "Quyền hiển thị nổi: ${if (hasOverlay) "✓ Đã bật" else "✕ Chưa bật"}\n" +
            "Quyền Trợ năng (Auto Tap): ${if (hasAcc) "✓ Đã bật" else "✕ Chưa bật"}"
        btnOverlay.isEnabled = !hasOverlay
        btnOverlay.alpha = if (hasOverlay) 0.5f else 1f
        btnOverlay.text = if (hasOverlay) "1. ✓ Đã cấp quyền Hiển thị nổi" else "1. Cấp quyền Hiển thị trên ứng dụng khác"

        btnAcc.isEnabled = !hasAcc
        btnAcc.alpha = if (hasAcc) 0.5f else 1f
        btnAcc.text = if (hasAcc) "2. ✓ Đã bật Trợ năng (CodeLoader WWM)" else "2. Bật Trợ năng (CodeLoader WWM)"

        val targetCount = CodeStore.getPointCount(this)
        val pasteStep = CodeStore.getPasteStep(this)
        tvPointCount.text = "Số điểm chạm (1–6): $targetCount điểm"
        tvPasteStep.text = if (pasteStep in 1..targetCount) "Điểm tự dán code: Điểm $pasteStep (*)" else "Điểm tự dán code: Tắt (chỉ tap)"

        val pts = CodeStore.getPoints(this)
        tvCoords.text = if (pts.size >= targetCount) {
            val summary = pts.take(targetCount).mapIndexed { i, p -> "P${i + 1}(${p.x.toInt()},${p.y.toInt()})" }.joinToString(" · ")
            "Đã lưu $targetCount điểm: $summary"
        } else {
            "Chưa đặt đủ $targetCount điểm (mở Khung Nổi → bấm 'Đặt $targetCount điểm')."
        }
        tvDelay.text = "Độ trễ giữa mỗi code: ${CodeStore.getCycleDelayMs(this)}ms"
        btnLaunch.text = if (FloatingOverlayService.isServiceRunning) "Tắt Khung Nổi" else "Bật Khung Nổi (Overlay)"
        renderCodeList()
    }

    private fun renderCodeList() {
        val all = CodeStore.getCodes(this)
        val used = CodeStore.getUsedSet(this)
        val query = etSearch.text?.toString()?.trim()?.lowercase().orEmpty()

        val styleTab = { btn: Button, active: Boolean ->
            btn.background = btnBg(active)
            btn.setTextColor(Color.parseColor(if (active) "#161C1A" else "#E3E2DA"))
            btn.typeface = if (active) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
        }
        styleTab(btnFilterAll, filterMode == "all")
        styleTab(btnFilterUnused, filterMode == "unused")
        styleTab(btnFilterUsed, filterMode == "used")

        val filtered = all.filter { code ->
            val isUsed = used.contains(code)
            val passTab = when (filterMode) {
                "unused" -> !isUsed
                "used" -> isUsed
                else -> true
            }
            val passQuery = query.isEmpty() || code.lowercase().contains(query)
            passTab && passQuery
        }

        tvListCount.text = "Hiển thị ${filtered.size} / ${all.size} code"
        listContainer.removeAllViews()

        if (filtered.isEmpty()) {
            val empty = TextView(this).apply {
                text = if (all.isEmpty()) "Chưa có dữ liệu code. Bấm 'Cập nhật API' ở trên." else "Không có code nào khớp bộ lọc."
                textSize = 13f
                setTextColor(Color.parseColor("#8E948D"))
                setPadding(0, dp(8), 0, dp(4))
            }
            listContainer.addView(empty)
            return
        }

        for (code in filtered) {
            val isUsed = used.contains(code)
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(10), dp(8), dp(10), dp(8))
                background = GradientDrawable().apply {
                    setColor(Color.parseColor(if (isUsed) "#FF141917" else "#FF161C1A"))
                    cornerRadius = dp(8).toFloat()
                    setStroke(dp(1), Color.parseColor(if (isUsed) "#1AE3E2DA" else "#339FC7B8"))
                }
                layoutParams = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(6) }
            }

            val leftCol = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, -2, 1f).apply { rightMargin = dp(6) }
            }
            val tvCode = TextView(this).apply {
                text = code
                textSize = 14f
                typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
                setTextColor(Color.parseColor(if (isUsed) "#7A827A" else "#E3E2DA"))
                if (isUsed) paintFlags = paintFlags or Paint.STRIKE_THRU_TEXT_FLAG
            }
            val tvTag = TextView(this).apply {
                text = if (isUsed) "✓ Đã dùng" else "• Chưa dùng"
                textSize = 11f
                setTextColor(Color.parseColor(if (isUsed) "#8E948D" else "#9FC7B8"))
            }
            leftCol.addView(tvCode)
            leftCol.addView(tvTag)

            val btnMark = Button(this).apply {
                text = if (isUsed) "Bỏ dấu" else "Đã dùng"
                textSize = 11f
                isAllCaps = false
                setTextColor(Color.parseColor("#E3E2DA"))
                background = btnBg(false)
                setPadding(dp(8), 0, dp(8), 0)
                layoutParams = LinearLayout.LayoutParams(-2, dp(34)).apply { rightMargin = dp(6) }
                setOnClickListener {
                    if (isUsed) CodeStore.unmarkUsed(this@MainActivity, code)
                    else CodeStore.markUsed(this@MainActivity, code)
                    refreshState()
                }
            }
            val btnCopy = Button(this).apply {
                text = "Copy"
                textSize = 11f
                isAllCaps = false
                typeface = Typeface.DEFAULT_BOLD
                setTextColor(Color.parseColor("#161C1A"))
                background = btnBg(true)
                setPadding(dp(10), 0, dp(10), 0)
                layoutParams = LinearLayout.LayoutParams(-2, dp(34))
                setOnClickListener {
                    CodeStore.copyToClipboard(this@MainActivity, code)
                    Toast.makeText(this@MainActivity, "Đã copy: $code", Toast.LENGTH_SHORT).show()
                }
            }

            row.addView(leftCol)
            row.addView(btnMark)
            row.addView(btnCopy)
            listContainer.addView(row)
        }
    }

    private fun toggleOverlay() {
        if (!Settings.canDrawOverlays(this)) {
            Toast.makeText(this, "Hãy cấp quyền Hiển thị trên ứng dụng khác trước!", Toast.LENGTH_SHORT).show()
            return
        }
        val intent = Intent(this, FloatingOverlayService::class.java)
        if (FloatingOverlayService.isServiceRunning) {
            stopService(intent)
        } else {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                startForegroundService(intent)
            } else {
                startService(intent)
            }
        }
        btnLaunch.postDelayed({ refreshState() }, 250)
    }
}

package dev.vhug.codeloaderwwm

import android.annotation.SuppressLint
import android.app.AlertDialog
import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Outline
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
import android.view.MotionEvent
import android.view.View
import android.view.ViewOutlineProvider
import android.widget.Button
import android.widget.EditText
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.Switch
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import java.util.Locale

class MainActivity : AppCompatActivity() {

    // design-taste-frontend palette: warm-black-gold (synced with PC v3.0.0, zero violet)
    private val cBg = Color.parseColor("#FF0B0A09")
    private val cCard = Color.parseColor("#FF151412")
    private val cFrag = Color.parseColor("#FF1C1A17")
    private val cDeep = Color.parseColor("#FF0E0D0B")
    private val cBorder = Color.parseColor("#FF2A2723")
    private val cAccent = Color.parseColor("#FFD9B15F")
    private val cAccentHi = Color.parseColor("#FFE8C67A")
    private val cAccentSoft = Color.parseColor("#FF231D11")
    private val cAccentSoftBd = Color.parseColor("#FF5E4C27")
    private val cAccentInk = Color.parseColor("#FF0B0A09")
    private val cInk = Color.parseColor("#FFF5F3EE")
    private val cMuted = Color.parseColor("#FF9E9890")
    private val cDim = Color.parseColor("#FF6F6A63")

    private val cNewFg = Color.parseColor("#FF38BDF8")
    private val cNewBg = Color.parseColor("#FF0D2535")
    private val cNewBd = Color.parseColor("#FF1E6085")

    private val cWarnFg = Color.parseColor("#FFF59E0B")
    private val cWarnBg = Color.parseColor("#FF312109")
    private val cWarnBd = Color.parseColor("#FF7A5212")

    private val cUrgentFg = Color.parseColor("#FFFB7185")
    private val cUrgentBg = Color.parseColor("#FF3B121C")
    private val cUrgentBd = Color.parseColor("#FF9F2D43")

    private val cPermFg = Color.parseColor("#FF2DD4BF")
    private val cPermBg = Color.parseColor("#FF0D2B28")
    private val cPermBd = Color.parseColor("#FF1E6B63")

    private val cUnusedFg = Color.parseColor("#FF34D399")
    private val cUnusedBg = Color.parseColor("#FF0D291F")
    private val cUnusedBd = Color.parseColor("#FF1D6B4F")

    private val cDanger = Color.parseColor("#FFDC2626")
    private val cDangerSoft = Color.parseColor("#FF2B1418")
    private val cDangerInk = Color.parseColor("#FFFCA5A5")

    private lateinit var tvKpiTotal: TextView
    private lateinit var tvKpiUnused: TextView
    private lateinit var tvKpiSoon: TextView
    private lateinit var tvKpiUsed: TextView
    private lateinit var tvSyncBadge: TextView
    private lateinit var tvPermsOverlay: TextView
    private lateinit var tvPermsAcc: TextView
    private lateinit var tvCoords: TextView
    private lateinit var tvPointCountVal: TextView
    private lateinit var tvPasteStepVal: TextView
    private lateinit var tvStepDelay: TextView
    private lateinit var tvCycleDelay: TextView
    private lateinit var btnOverlay: Button
    private lateinit var btnAcc: Button
    private lateinit var btnLaunch: Button
    private lateinit var btnFilterAll: Button
    private lateinit var btnFilterUnused: Button
    private lateinit var btnFilterSoon: Button
    private lateinit var btnFilterUsed: Button
    private lateinit var btnSort: Button
    private lateinit var etSearch: EditText
    private lateinit var tvListCount: TextView
    private lateinit var listContainer: LinearLayout

    private var filterMode = "all" // all, unused, soon, used

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = cBg
        window.navigationBarColor = cBg
        setContentView(buildUi())
        refreshState()
        syncCodes(silent = true)
        checkForUpdates(silent = true)
    }

    override fun onResume() {
        super.onResume()
        refreshState()
    }

    private fun dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()

    private fun rounded(fill: Int, stroke: Int? = null, radiusDp: Int = 12): GradientDrawable =
        GradientDrawable().apply {
            setColor(fill)
            cornerRadius = dp(radiusDp).toFloat()
            if (stroke != null) setStroke(dp(1), stroke)
        }

    private fun cardBg(): GradientDrawable = rounded(cCard, cBorder, 14)

    @SuppressLint("ClickableViewAccessibility")
    private fun attachPressMotion(view: View) {
        view.setOnTouchListener { v, ev ->
            when (ev.action) {
                MotionEvent.ACTION_DOWN -> v.animate().scaleX(0.975f).scaleY(0.975f).setDuration(80).start()
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> v.animate().scaleX(1f).scaleY(1f).setDuration(110).start()
            }
            false
        }
    }

    private fun makePrimaryBtn(label: String, heightDp: Int = 44): Button = Button(this).apply {
        text = label
        isAllCaps = false
        textSize = 13f
        typeface = Typeface.DEFAULT_BOLD
        setTextColor(cAccentInk)
        background = rounded(cAccent, cAccentHi, 10)
        setPadding(dp(10), 0, dp(10), 0)
        layoutParams = LinearLayout.LayoutParams(0, dp(heightDp), 1f)
        attachPressMotion(this)
    }

    private fun makeSecondaryBtn(label: String, heightDp: Int = 44): Button = Button(this).apply {
        text = label
        isAllCaps = false
        textSize = 12.5f
        setTextColor(cInk)
        background = rounded(cFrag, cBorder, 10)
        setPadding(dp(10), 0, dp(10), 0)
        layoutParams = LinearLayout.LayoutParams(0, dp(heightDp), 1f)
        attachPressMotion(this)
    }

    private fun makePill(text: String, bg: Int, fg: Int, stroke: Int): TextView = TextView(this).apply {
        this.text = text
        textSize = 10f
        typeface = Typeface.DEFAULT_BOLD
        setTextColor(fg)
        background = rounded(bg, stroke, 10)
        setPadding(dp(7), dp(2), dp(7), dp(2))
    }

    private fun buildKpiBox(caption: String, valColor: Int, borderCol: Int, onClick: () -> Unit): Pair<LinearLayout, TextView> {
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            background = rounded(cDeep, borderCol, 11)
            setPadding(dp(4), dp(9), dp(4), dp(8))
            setOnClickListener { onClick() }
        }
        attachPressMotion(box)
        val num = TextView(this).apply {
            text = "0"
            textSize = 17f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            setTextColor(valColor)
            gravity = Gravity.CENTER
        }
        val cap = TextView(this).apply {
            text = caption
            textSize = 9f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(cMuted)
            gravity = Gravity.CENTER
            setPadding(0, dp(1), 0, 0)
        }
        box.addView(num)
        box.addView(cap)
        return box to num
    }

    private fun buildUi(): ScrollView {
        val scroll = ScrollView(this).apply {
            setBackgroundColor(cBg)
            isVerticalScrollBarEnabled = true
        }
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(20), dp(16), dp(30))
        }

        // 1. HEADER BAR
        val headerRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, 0, 0, dp(14))
        }
        val avatarRing = LinearLayout(this).apply {
            gravity = Gravity.CENTER
            background = rounded(cAccentSoft, cAccent, 26)
            setPadding(dp(2), dp(2), dp(2), dp(2))
            layoutParams = LinearLayout.LayoutParams(dp(50), dp(50)).apply { rightMargin = dp(12) }
        }
        val avatar = ImageView(this).apply {
            setImageResource(R.drawable.app_avatar)
            scaleType = ImageView.ScaleType.CENTER_CROP
            layoutParams = LinearLayout.LayoutParams(dp(46), dp(46))
            outlineProvider = object : ViewOutlineProvider() {
                override fun getOutline(v: View, o: Outline) {
                    o.setOval(0, 0, v.width, v.height)
                }
            }
            clipToOutline = true
        }
        avatarRing.addView(avatar)

        val titleCol = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
        }
        val titleLine = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val title = TextView(this).apply {
            text = "CodeLoader WWM"
            textSize = 18.5f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(cInk)
        }
        val verPill = makePill("v${currentVersionName()}", cAccentSoft, cAccentHi, cAccentSoftBd).apply {
            layoutParams = LinearLayout.LayoutParams(-2, -2).apply { leftMargin = dp(8) }
        }
        titleLine.addView(title)
        titleLine.addView(verPill)

        val sub = TextView(this).apply {
            text = "Live API Giftcode · 1–6 điểm nổi · Tự dán & Auto Tap"
            textSize = 11.5f
            setTextColor(cMuted)
            setPadding(0, dp(2), 0, 0)
        }
        titleCol.addView(titleLine)
        titleCol.addView(sub)

        tvSyncBadge = makePill("● Sẵn sàng", cUnusedBg, cUnusedFg, cUnusedBd)
        headerRow.addView(avatarRing)
        headerRow.addView(titleCol)
        headerRow.addView(tvSyncBadge)
        root.addView(headerRow)

        // 2. CARD 1: 4 CLICKABLE KPI CARDS + SYNC / MANUAL / RESET
        val cardCodes = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = cardBg()
            setPadding(dp(12), dp(12), dp(12), dp(12))
        }
        val kpiRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, 0, 0, dp(10))
        }
        val (kTot, nTot) = buildKpiBox("CÒN HẠN", cInk, cBorder) { setFilter("all") }
        val (kUn, nUn) = buildKpiBox("CHƯA DÙNG", cUnusedFg, cUnusedBd) { setFilter("unused") }
        val (kSoon, nSoon) = buildKpiBox("SẮP HẾT", cWarnFg, cWarnBd) { setFilter("soon") }
        val (kUsed, nUsed) = buildKpiBox("ĐÃ DÙNG", cMuted, cBorder) { setFilter("used") }
        tvKpiTotal = nTot
        tvKpiUnused = nUn
        tvKpiSoon = nSoon
        tvKpiUsed = nUsed

        kpiRow.addView(kTot, LinearLayout.LayoutParams(0, -2, 1f).apply { rightMargin = dp(6) })
        kpiRow.addView(kUn, LinearLayout.LayoutParams(0, -2, 1f).apply { rightMargin = dp(6) })
        kpiRow.addView(kSoon, LinearLayout.LayoutParams(0, -2, 1f).apply { rightMargin = dp(6) })
        kpiRow.addView(kUsed, LinearLayout.LayoutParams(0, -2, 1f))
        cardCodes.addView(kpiRow)

        val rowActions = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        val btnSync = makePrimaryBtn("Đồng bộ API", 40).apply {
            layoutParams = LinearLayout.LayoutParams(0, dp(40), 1.3f).apply { rightMargin = dp(6) }
            setOnClickListener { syncCodes(silent = false) }
        }
        val btnAddManual = makeSecondaryBtn("+ Dán tay", 40).apply {
            layoutParams = LinearLayout.LayoutParams(0, dp(40), 1f).apply { rightMargin = dp(6) }
            setOnClickListener { showManualCodeDialog() }
        }
        val btnReset = makeSecondaryBtn("Đặt lại", 40).apply {
            layoutParams = LinearLayout.LayoutParams(0, dp(40), 0.85f)
            setOnClickListener {
                CodeStore.resetUsed(this@MainActivity)
                refreshState()
                Toast.makeText(this@MainActivity, "✓ Đã đặt lại toàn bộ về Chưa dùng", Toast.LENGTH_SHORT).show()
            }
        }
        rowActions.addView(btnSync)
        rowActions.addView(btnAddManual)
        rowActions.addView(btnReset)
        cardCodes.addView(rowActions)
        root.addView(cardCodes, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(12) })

        // 3. PRIMARY LAUNCH OVERLAY CTA + UPDATE CHECK
        btnLaunch = Button(this).apply {
            text = "▶  Bật Khung Nổi (Overlay)"
            textSize = 15f
            typeface = Typeface.DEFAULT_BOLD
            isAllCaps = false
            setTextColor(cAccentInk)
            gravity = Gravity.CENTER
            background = rounded(cAccent, cAccentHi, 12)
            layoutParams = LinearLayout.LayoutParams(-1, dp(50)).apply { bottomMargin = dp(8) }
            setOnClickListener { toggleOverlay() }
            attachPressMotion(this)
        }
        root.addView(btnLaunch)

        val btnCheckUpdate = Button(this).apply {
            text = "Kiểm tra bản cập nhật mới (GitHub)"
            textSize = 12.5f
            isAllCaps = false
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(cAccentHi)
            background = rounded(cAccentSoft, cAccentSoftBd, 10)
            layoutParams = LinearLayout.LayoutParams(-1, dp(40)).apply { bottomMargin = dp(12) }
            setOnClickListener { checkForUpdates(silent = false) }
            attachPressMotion(this)
        }
        root.addView(btnCheckUpdate)

        // 4. CARD 2: PERMISSIONS
        val cardPerm = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = cardBg()
            setPadding(dp(14), dp(12), dp(14), dp(12))
        }
        cardPerm.addView(TextView(this).apply {
            text = "QUYỀN HỆ THỐNG"
            textSize = 10.5f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(cAccentHi)
            setPadding(0, 0, 0, dp(8))
        })

        val permStatusRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, 0, 0, dp(8))
        }
        tvPermsOverlay = makePill("Hiển thị nổi: ...", cFrag, cMuted, cBorder).apply {
            layoutParams = LinearLayout.LayoutParams(-2, -2).apply { rightMargin = dp(8) }
        }
        tvPermsAcc = makePill("Trợ năng: ...", cFrag, cMuted, cBorder)
        permStatusRow.addView(tvPermsOverlay)
        permStatusRow.addView(tvPermsAcc)
        cardPerm.addView(permStatusRow)

        btnOverlay = makeSecondaryBtn("1. Cấp quyền Hiển thị trên ứng dụng khác", 42).apply {
            layoutParams = LinearLayout.LayoutParams(-1, dp(42)).apply { bottomMargin = dp(8) }
            setOnClickListener {
                startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
            }
        }
        btnAcc = makeSecondaryBtn("2. Bật Trợ năng (CodeLoader WWM)", 42).apply {
            layoutParams = LinearLayout.LayoutParams(-1, dp(42))
            setOnClickListener {
                startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
            }
        }
        cardPerm.addView(btnOverlay)
        cardPerm.addView(btnAcc)
        root.addView(cardPerm, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(12) })

        // 5. CARD 3: TOUCH POINTS & SPEED CONFIGURATION
        val cardCfg = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = cardBg()
            setPadding(dp(14), dp(12), dp(14), dp(12))
        }
        cardCfg.addView(TextView(this).apply {
            text = "CẤU HÌNH ĐIỂM CHẠM & TỐC ĐỘ"
            textSize = 10.5f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(cAccentHi)
            setPadding(0, 0, 0, dp(10))
        })

        // Stepper 1: Point Count
        val (rCnt, vCnt) = buildStepperRow(
            "Số điểm chạm (1–6)",
            onMinus = { CodeStore.setPointCount(this, CodeStore.getPointCount(this) - 1); refreshState() },
            onPlus = { CodeStore.setPointCount(this, CodeStore.getPointCount(this) + 1); refreshState() }
        )
        tvPointCountVal = vCnt
        cardCfg.addView(rCnt)

        // Stepper 2: Paste Step
        val (rPaste, vPaste) = buildStepperRow(
            "Điểm tự dán code (0 = Tắt)",
            onMinus = { CodeStore.setPasteStep(this, CodeStore.getPasteStep(this) - 1); refreshState() },
            onPlus = {
                val maxN = CodeStore.getPointCount(this)
                CodeStore.setPasteStep(this, minOf(maxN, CodeStore.getPasteStep(this) + 1))
                refreshState()
            }
        )
        tvPasteStepVal = vPaste
        cardCfg.addView(rPaste)

        tvCoords = TextView(this).apply {
            textSize = 11.5f
            typeface = Typeface.MONOSPACE
            setTextColor(cUnusedFg)
            background = rounded(cDeep, cBorder, 8)
            setPadding(dp(10), dp(7), dp(10), dp(7))
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(10) }
        }
        cardCfg.addView(tvCoords)

        // Slider 1: Step delay (150..1500ms)
        tvStepDelay = TextView(this).apply {
            textSize = 12f
            setTextColor(cInk)
        }
        val seekStep = SeekBar(this).apply {
            max = 1350
            progress = (CodeStore.getStepDelayMs(this@MainActivity) - 150).toInt().coerceIn(0, 1350)
            progressTintList = ColorStateList.valueOf(cAccent)
            thumbTintList = ColorStateList.valueOf(cAccentHi)
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(sb: SeekBar?, p: Int, fromUser: Boolean) {
                    val ms = 150L + p
                    CodeStore.setStepDelayMs(this@MainActivity, ms)
                    tvStepDelay.text = "Trễ giữa mỗi điểm: ${ms}ms"
                }
                override fun onStartTrackingTouch(sb: SeekBar?) {}
                override fun onStopTrackingTouch(sb: SeekBar?) {}
            })
        }
        cardCfg.addView(tvStepDelay)
        cardCfg.addView(seekStep)

        // Slider 2: Cycle delay (500..3000ms)
        tvCycleDelay = TextView(this).apply {
            textSize = 12f
            setTextColor(cInk)
            setPadding(0, dp(4), 0, 0)
        }
        val seekCycle = SeekBar(this).apply {
            max = 2500
            progress = (CodeStore.getCycleDelayMs(this@MainActivity) - 500).toInt().coerceIn(0, 2500)
            progressTintList = ColorStateList.valueOf(cAccent)
            thumbTintList = ColorStateList.valueOf(cAccentHi)
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(sb: SeekBar?, p: Int, fromUser: Boolean) {
                    val ms = 500L + p
                    CodeStore.setCycleDelayMs(this@MainActivity, ms)
                    tvCycleDelay.text = "Nghỉ giữa mỗi mã: ${ms}ms"
                }
                override fun onStartTrackingTouch(sb: SeekBar?) {}
                override fun onStopTrackingTouch(sb: SeekBar?) {}
            })
        }
        cardCfg.addView(tvCycleDelay)
        cardCfg.addView(seekCycle)

        val swLongPress = Switch(this).apply {
            text = "Nhấn giữ điểm dán (550ms) để hiện menu Dán"
            textSize = 12f
            setTextColor(cMuted)
            isChecked = CodeStore.isLongPressPaste(this@MainActivity)
            thumbTintList = ColorStateList.valueOf(cAccentHi)
            trackTintList = ColorStateList.valueOf(cBorder)
            setPadding(0, dp(8), 0, 0)
            setOnCheckedChangeListener { _, checked ->
                CodeStore.setLongPressPaste(this@MainActivity, checked)
            }
        }
        cardCfg.addView(swLongPress)
        root.addView(cardCfg, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(12) })

        // 6. CARD 4: RICH GIFTCODE LIST (4 FILTER TABS + SEARCH + SORT + BADGES)
        val cardList = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = cardBg()
            setPadding(dp(12), dp(12), dp(12), dp(12))
        }
        val listHeadRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, 0, 0, dp(8))
        }
        listHeadRow.addView(TextView(this).apply {
            text = "DANH SÁCH GIFTCODE"
            textSize = 11f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(cAccentHi)
            layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
        })
        tvListCount = TextView(this).apply {
            textSize = 11.5f
            typeface = Typeface.MONOSPACE
            setTextColor(cMuted)
        }
        listHeadRow.addView(tvListCount)
        cardList.addView(listHeadRow)

        val filterRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, 0, 0, dp(8))
        }
        btnFilterAll = makeSecondaryBtn("Tất cả", 34).apply {
            textSize = 11.5f
            layoutParams = LinearLayout.LayoutParams(0, dp(34), 0.85f).apply { rightMargin = dp(5) }
            setOnClickListener { setFilter("all") }
        }
        btnFilterUnused = makeSecondaryBtn("Chưa dùng", 34).apply {
            textSize = 11.5f
            layoutParams = LinearLayout.LayoutParams(0, dp(34), 1.05f).apply { rightMargin = dp(5) }
            setOnClickListener { setFilter("unused") }
        }
        btnFilterSoon = makeSecondaryBtn("Sắp hết", 34).apply {
            textSize = 11.5f
            layoutParams = LinearLayout.LayoutParams(0, dp(34), 0.95f).apply { rightMargin = dp(5) }
            setOnClickListener { setFilter("soon") }
        }
        btnFilterUsed = makeSecondaryBtn("Đã dùng", 34).apply {
            textSize = 11.5f
            layoutParams = LinearLayout.LayoutParams(0, dp(34), 0.9f)
            setOnClickListener { setFilter("used") }
        }
        filterRow.addView(btnFilterAll)
        filterRow.addView(btnFilterUnused)
        filterRow.addView(btnFilterSoon)
        filterRow.addView(btnFilterUsed)
        cardList.addView(filterRow)

        val searchSortRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, 0, 0, dp(10))
        }
        etSearch = EditText(this).apply {
            hint = "Tìm mã hoặc nguồn..."
            textSize = 13f
            setTextColor(cInk)
            setHintTextColor(cDim)
            setPadding(dp(12), dp(8), dp(12), dp(8))
            background = rounded(cDeep, cBorder, 9)
            isSingleLine = true
            layoutParams = LinearLayout.LayoutParams(0, dp(38), 1f).apply { rightMargin = dp(6) }
            addTextChangedListener(object : TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
                override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) { renderCodeList() }
                override fun afterTextChanged(s: Editable?) {}
            })
        }
        btnSort = Button(this).apply {
            text = CodeStore.SORT_LABELS[CodeStore.getSortMode(this@MainActivity)]
            textSize = 11f
            isAllCaps = false
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(cAccentHi)
            background = rounded(cAccentSoft, cAccentSoftBd, 9)
            setPadding(dp(10), 0, dp(10), 0)
            layoutParams = LinearLayout.LayoutParams(-2, dp(38))
            attachPressMotion(this)
            setOnClickListener {
                val next = (CodeStore.getSortMode(this@MainActivity) + 1) % CodeStore.SORT_LABELS.size
                CodeStore.setSortMode(this@MainActivity, next)
                text = CodeStore.SORT_LABELS[next]
                renderCodeList()
            }
        }
        searchSortRow.addView(etSearch)
        searchSortRow.addView(btnSort)
        cardList.addView(searchSortRow)

        listContainer = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        cardList.addView(listContainer)
        root.addView(cardList)

        scroll.addView(root)
        return scroll
    }

    private fun buildStepperRow(label: String, onMinus: () -> Unit, onPlus: () -> Unit): Pair<LinearLayout, TextView> {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, 0, 0, dp(8))
        }
        val tvLbl = TextView(this).apply {
            text = label
            textSize = 12.5f
            setTextColor(cInk)
            layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
        }
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = rounded(cDeep, cBorder, 9)
            setPadding(dp(2), dp(2), dp(2), dp(2))
        }
        val bM = Button(this).apply {
            text = "−"
            textSize = 15f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(cInk)
            background = rounded(cFrag, null, 7)
            setPadding(0, 0, 0, 0)
            layoutParams = LinearLayout.LayoutParams(dp(34), dp(30))
            setOnClickListener { onMinus() }
            attachPressMotion(this)
        }
        val tvVal = TextView(this).apply {
            textSize = 12.5f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            setTextColor(cAccentHi)
            gravity = Gravity.CENTER
            minWidth = dp(56)
            setPadding(dp(6), 0, dp(6), 0)
        }
        val bP = Button(this).apply {
            text = "+"
            textSize = 15f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(cAccentInk)
            background = rounded(cAccent, null, 7)
            setPadding(0, 0, 0, 0)
            layoutParams = LinearLayout.LayoutParams(dp(34), dp(30))
            setOnClickListener { onPlus() }
            attachPressMotion(this)
        }
        box.addView(bM)
        box.addView(tvVal)
        box.addView(bP)
        row.addView(tvLbl)
        row.addView(box)
        return row to tvVal
    }

    private fun showManualCodeDialog() {
        val input = EditText(this).apply {
            hint = "Dán danh sách mã (mỗi dòng 1 mã)..."
            minLines = 5
            maxLines = 10
            gravity = Gravity.TOP or Gravity.START
            setTextColor(cInk)
            setHintTextColor(cDim)
            typeface = Typeface.MONOSPACE
            textSize = 13f
            setPadding(dp(12), dp(10), dp(12), dp(10))
            background = rounded(cDeep, cBorder, 8)
        }
        val wrap = LinearLayout(this).apply {
            setBackgroundColor(cCard)
            setPadding(dp(16), dp(12), dp(16), dp(8))
            addView(input, LinearLayout.LayoutParams(-1, -2))
        }
        AlertDialog.Builder(this)
            .setTitle("Thêm mã thủ công")
            .setView(wrap)
            .setPositiveButton("Thêm") { _, _ ->
                val lines = input.text.toString().split('\n', '\r')
                val added = CodeStore.addManualCodes(this, lines)
                refreshState()
                Toast.makeText(this, "✓ Đã thêm $added mã mới", Toast.LENGTH_SHORT).show()
            }
            .setNegativeButton("Hủy", null)
            .show()
    }

    private fun setFilter(mode: String) {
        filterMode = mode
        renderCodeList()
    }

    private fun currentVersionName(): String {
        return try {
            packageManager.getPackageInfo(packageName, 0).versionName ?: "2.0.0"
        } catch (_: Exception) {
            "2.0.0"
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
                                stopService(Intent(this, FloatingOverlayService::class.java))
                                startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(info.downloadUrl)))
                            }
                            .setNegativeButton("Để sau", null)
                            .show()
                    } else if (!silent) {
                        Toast.makeText(this, "✓ Đang dùng bản mới nhất (v$cur)!", Toast.LENGTH_SHORT).show()
                    }
                }.onFailure { err ->
                    if (!silent) {
                        Toast.makeText(this, "Không kiểm tra được cập nhật: ${err.message}", Toast.LENGTH_SHORT).show()
                    }
                }
            }
        }.start()
    }

    private fun syncCodes(silent: Boolean) {
        tvSyncBadge.text = "● Đang tải..."
        tvSyncBadge.setTextColor(cAccentHi)
        tvSyncBadge.background = rounded(cAccentSoft, cAccentSoftBd, 10)
        Thread {
            val res = CodeStore.fetchCodesFromApi(this)
            runOnUiThread {
                res.onSuccess { items ->
                    if (!silent) {
                        Toast.makeText(this, "✓ Đã đồng bộ ${items.size} mã còn hạn", Toast.LENGTH_SHORT).show()
                    }
                }.onFailure {
                    if (!silent) {
                        Toast.makeText(this, "Lỗi tải API: ${it.message}", Toast.LENGTH_SHORT).show()
                    }
                }
                tvSyncBadge.text = "● Sẵn sàng"
                tvSyncBadge.setTextColor(cUnusedFg)
                tvSyncBadge.background = rounded(cUnusedBg, cUnusedBd, 10)
                refreshState()
            }
        }.start()
    }

    private fun refreshState() {
        val hasOverlay = Settings.canDrawOverlays(this)
        val hasAcc = AutoClickService.isConnected()

        tvPermsOverlay.text = if (hasOverlay) "✓ Hiển thị nổi" else "✕ Chưa cấp nổi"
        tvPermsOverlay.setTextColor(if (hasOverlay) cUnusedFg else cWarnFg)
        tvPermsOverlay.background = rounded(if (hasOverlay) cUnusedBg else cWarnBg, if (hasOverlay) cUnusedBd else cWarnBd, 10)

        tvPermsAcc.text = if (hasAcc) "✓ Trợ năng Auto" else "✕ Chưa bật Trợ năng"
        tvPermsAcc.setTextColor(if (hasAcc) cUnusedFg else cWarnFg)
        tvPermsAcc.background = rounded(if (hasAcc) cUnusedBg else cWarnBg, if (hasAcc) cUnusedBd else cWarnBd, 10)

        btnOverlay.visibility = if (hasOverlay) View.GONE else View.VISIBLE
        btnAcc.visibility = if (hasAcc) View.GONE else View.VISIBLE

        val targetCount = CodeStore.getPointCount(this)
        val pasteStep = CodeStore.getPasteStep(this)
        tvPointCountVal.text = "$targetCount điểm"
        tvPasteStepVal.text = if (pasteStep in 1..targetCount) "Điểm $pasteStep*" else "Tắt"

        val pts = CodeStore.getPoints(this)
        if (pts.size >= targetCount) {
            val summary = pts.take(targetCount).mapIndexed { i, p ->
                val mark = if (i + 1 == pasteStep) "*" else ""
                "P${i + 1}$mark(${p.x.toInt()},${p.y.toInt()})"
            }.joinToString(" · ")
            tvCoords.text = "✓ $summary"
            tvCoords.setTextColor(cUnusedFg)
        } else {
            tvCoords.text = "Chưa đủ $targetCount tọa độ (mở Khung Nổi → bấm 'Đặt $targetCount điểm')"
            tvCoords.setTextColor(cMuted)
        }

        tvStepDelay.text = "Trễ giữa mỗi điểm: ${CodeStore.getStepDelayMs(this)}ms"
        tvCycleDelay.text = "Nghỉ giữa mỗi mã: ${CodeStore.getCycleDelayMs(this)}ms"

        if (FloatingOverlayService.isServiceRunning) {
            btnLaunch.text = "⏹  Tắt Khung Nổi (Overlay)"
            btnLaunch.setTextColor(Color.WHITE)
            btnLaunch.background = rounded(cDanger, Color.parseColor("#FFEF4444"), 12)
        } else {
            btnLaunch.text = "▶  Bật Khung Nổi (Overlay)"
            btnLaunch.setTextColor(cAccentInk)
            btnLaunch.background = rounded(cAccent, cAccentHi, 12)
        }

        renderCodeList()
    }

    private fun renderCodeList() {
        val nowMs = System.currentTimeMillis()
        val all = CodeStore.getAllItems(this)
        val used = CodeStore.getUsedSet(this)
        val latestApiMs = CodeStore.getLatestApiAddedMs(all)
        val usedCount = all.count { used.contains(it.code) }
        val unusedCount = all.size - usedCount
        val soonCount = all.count { !used.contains(it.code) && it.isExpiringSoon(nowMs) }

        tvKpiTotal.text = all.size.toString()
        tvKpiUnused.text = unusedCount.toString()
        tvKpiSoon.text = soonCount.toString()
        tvKpiUsed.text = usedCount.toString()

        val styleTab = { btn: Button, active: Boolean ->
            btn.background = if (active) rounded(cAccent, cAccentHi, 9) else rounded(cFrag, cBorder, 9)
            btn.setTextColor(if (active) cAccentInk else cInk)
            btn.typeface = if (active) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
        }
        styleTab(btnFilterAll, filterMode == "all")
        styleTab(btnFilterUnused, filterMode == "unused")
        styleTab(btnFilterSoon, filterMode == "soon")
        styleTab(btnFilterUsed, filterMode == "used")

        val query = etSearch.text?.toString()?.trim()?.lowercase(Locale.US).orEmpty()
        val filtered = all.filter { item ->
            val isUsed = used.contains(item.code)
            val passTab = when (filterMode) {
                "unused" -> !isUsed
                "used" -> isUsed
                "soon" -> !isUsed && item.isExpiringSoon(nowMs)
                else -> true
            }
            val passQ = query.isEmpty() ||
                item.code.lowercase(Locale.US).contains(query) ||
                item.formatSource().lowercase(Locale.US).contains(query)
            passTab && passQ
        }

        val sorted = CodeStore.sortItems(filtered, CodeStore.getSortMode(this), used, nowMs)
        tvListCount.text = "${sorted.size}/${all.size}"
        listContainer.removeAllViews()

        if (sorted.isEmpty()) {
            listContainer.addView(TextView(this).apply {
                text = if (all.isEmpty()) "Chưa có mã nào. Bấm 'Đồng bộ API' ở trên." else "Không có mã nào khớp bộ lọc."
                textSize = 13f
                setTextColor(cMuted)
                setPadding(dp(4), dp(12), dp(4), dp(6))
            })
            return
        }

        for (item in sorted) {
            val isUsed = used.contains(item.code)
            val isNew = !isUsed && item.isNew(nowMs, latestApiMs)
            val (expLabel, urgency) = item.formatExpiry(nowMs)

            val (expBg, expFg, expBd) = when {
                isUsed -> Triple(cFrag, cDim, cBorder)
                urgency == 3 -> Triple(cUrgentBg, cUrgentFg, cUrgentBd)
                urgency == 2 -> Triple(cWarnBg, cWarnFg, cWarnBd)
                urgency == 0 -> Triple(cPermBg, cPermFg, cPermBd)
                urgency == 4 -> Triple(cFrag, cDim, cBorder)
                else -> Triple(cUnusedBg, cUnusedFg, cUnusedBd)
            }

            val rowWrap = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                background = rounded(if (isUsed) cDeep else cFrag, if (!isUsed && urgency >= 2) expBd else cBorder, 10)
                layoutParams = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(7) }
            }

            // Optional left urgency stripe
            if (!isUsed && urgency >= 2) {
                rowWrap.addView(View(this).apply {
                    background = rounded(expFg, null, 2)
                    layoutParams = LinearLayout.LayoutParams(dp(3), -1).apply {
                        topMargin = dp(8)
                        bottomMargin = dp(8)
                        leftMargin = dp(3)
                    }
                })
            }

            val content = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(dp(10), dp(9), dp(10), dp(9))
                layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
            }

            // Line 1: Code + MỚI + Expiry Pill
            val line1 = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
            }
            val tvCode = TextView(this).apply {
                text = item.code
                textSize = 14f
                typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
                setTextColor(if (isUsed) cDim else cInk)
                if (isUsed) paintFlags = paintFlags or Paint.STRIKE_THRU_TEXT_FLAG
            }
            line1.addView(tvCode)
            if (isNew) {
                line1.addView(makePill("MỚI", cNewBg, cNewFg, cNewBd).apply {
                    layoutParams = LinearLayout.LayoutParams(-2, -2).apply { leftMargin = dp(6) }
                })
            }
            line1.addView(View(this).apply { layoutParams = LinearLayout.LayoutParams(0, 1, 1f) })
            line1.addView(makePill(expLabel, expBg, expFg, expBd))
            content.addView(line1)

            // Line 2: Source · Added date + inline Copy & Toggle buttons
            val line2 = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(0, dp(6), 0, 0)
            }
            val metaText = buildString {
                append(item.formatSource())
                if (item.addedAtMs != null) append(" · ").append(item.formatAddedDate())
                append(if (isUsed) " · ✓ Đã dùng" else " · Chưa dùng")
            }
            line2.addView(TextView(this).apply {
                text = metaText
                textSize = 11f
                setTextColor(if (isUsed) cDim else cMuted)
                layoutParams = LinearLayout.LayoutParams(0, -2, 1f).apply { rightMargin = dp(6) }
            })

            val btnToggle = Button(this).apply {
                text = if (isUsed) "Mở lại" else "Đã dùng"
                textSize = 10.5f
                isAllCaps = false
                setTextColor(cInk)
                background = rounded(cCard, cBorder, 7)
                setPadding(dp(9), 0, dp(9), 0)
                minWidth = 0
                minimumWidth = 0
                layoutParams = LinearLayout.LayoutParams(-2, dp(30)).apply { rightMargin = dp(6) }
                attachPressMotion(this)
                setOnClickListener {
                    if (isUsed) CodeStore.unmarkUsed(this@MainActivity, item.code)
                    else CodeStore.markUsed(this@MainActivity, item.code)
                    refreshState()
                }
            }
            val btnCopy = Button(this).apply {
                text = "Copy"
                textSize = 10.5f
                isAllCaps = false
                typeface = Typeface.DEFAULT_BOLD
                setTextColor(cAccentInk)
                background = rounded(cAccent, cAccentHi, 7)
                setPadding(dp(11), 0, dp(11), 0)
                minWidth = 0
                minimumWidth = 0
                layoutParams = LinearLayout.LayoutParams(-2, dp(30))
                attachPressMotion(this)
                setOnClickListener {
                    CodeStore.copyToClipboard(this@MainActivity, item.code)
                    text = "✓"
                    Toast.makeText(this@MainActivity, "✓ Đã copy ${item.code}", Toast.LENGTH_SHORT).show()
                    postDelayed({ text = "Copy" }, 1500L)
                }
            }
            line2.addView(btnToggle)
            line2.addView(btnCopy)
            content.addView(line2)

            rowWrap.addView(content)
            listContainer.addView(rowWrap)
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

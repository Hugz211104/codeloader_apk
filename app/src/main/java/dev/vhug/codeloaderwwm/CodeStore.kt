package dev.vhug.codeloaderwwm

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.math.ceil

data class PointF2(val x: Float, val y: Float)
data class UpdateInfo(val latestVersion: String, val downloadUrl: String, val notes: String, val hasUpdate: Boolean)

data class CodeItem(
    val code: String,
    val addedAtMs: Long? = null,
    val expiresAtMs: Long? = null,
    val tags: List<String> = emptyList(),
    val isManual: Boolean = false
) {
    fun isExpired(nowMs: Long): Boolean = expiresAtMs != null && expiresAtMs <= nowMs

    fun isExpiringSoon(nowMs: Long): Boolean {
        val exp = expiresAtMs ?: return false
        val rem = exp - nowMs
        return rem > 0L && rem <= 72L * 3600_000L
    }

    fun isNew(nowMs: Long, latestApiMs: Long?): Boolean {
        val added = addedAtMs ?: return false
        if (nowMs - added <= 4L * 86_400_000L) return true
        if (latestApiMs != null && latestApiMs - added <= 2L * 86_400_000L) return true
        return false
    }

    // urgency: 0=permanent, 1=normal, 2=soon(<=3d), 3=urgent(<24h), 4=expired
    fun formatExpiry(nowMs: Long): Pair<String, Int> {
        val exp = expiresAtMs ?: return "Vĩnh viễn" to 0
        val remMs = exp - nowMs
        if (remMs <= 0L) return "Hết hạn" to 4
        val remHours = remMs.toDouble() / 3_600_000.0
        if (remHours < 24.0) {
            val hrs = maxOf(1, ceil(remHours).toInt())
            return "Còn $hrs giờ" to 3
        }
        val days = ceil(remHours / 24.0).toInt()
        val urgency = if (remHours <= 72.0) 2 else 1
        return "Còn $days ngày" to urgency
    }

    fun formatSource(): String {
        if (isManual) return "Thủ công"
        if (tags.isEmpty()) return "Live API"
        val pretty = tags.mapNotNull { raw ->
            val t = raw.trim()
            when {
                t.isEmpty() -> null
                t.equals("long term", ignoreCase = true) -> "Dài hạn"
                else -> t
            }
        }
        return if (pretty.isEmpty()) "Live API" else pretty.joinToString(" · ")
    }

    fun formatAddedDate(): String {
        val ms = addedAtMs ?: return "—"
        val fmt = SimpleDateFormat("dd/MM/yy", Locale.US)
        return fmt.format(Date(ms))
    }
}

object CodeStore {
    private const val PREF = "codeloader_wwm_prefs"
    private const val KEY_CODES = "active_codes"
    private const val KEY_CODES_V2 = "active_codes_v2"
    private const val KEY_MANUAL_CODES = "manual_codes"
    private const val KEY_USED = "used_codes"
    private const val KEY_POINTS = "points_json"
    private const val KEY_POINT_COUNT = "point_count"
    private const val KEY_PASTE_STEP = "paste_step"
    private const val KEY_STEP_DELAY = "step_delay_ms"
    private const val KEY_CYCLE_DELAY = "cycle_delay_ms"
    private const val KEY_LONG_PRESS_PASTE = "long_press_paste"
    private const val KEY_SORT_MODE = "sort_mode"

    const val API_URL = "https://myblogs.vhug.workers.dev/api/wwm-codes"
    const val RELEASE_API_URL = "https://api.github.com/repos/Hugz211104/codeloader_apk/releases/latest"

    val SORT_LABELS = arrayOf(
        "↕ Mới nhất",
        "↕ Sắp hết hạn",
        "↕ Chưa dùng",
        "↕ Tên A → Z"
    )

    private fun prefs(ctx: Context) = ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE)

    private fun parseIsoUtcMs(raw: String?): Long? {
        val s = raw?.trim().orEmpty()
        if (s.isEmpty() || s.equals("null", ignoreCase = true)) return null
        val patterns = arrayOf(
            "yyyy-MM-dd'T'HH:mm:ss.SSS'Z'",
            "yyyy-MM-dd'T'HH:mm:ss'Z'",
            "yyyy-MM-dd"
        )
        for (p in patterns) {
            try {
                val sdf = SimpleDateFormat(p, Locale.US).apply {
                    timeZone = TimeZone.getTimeZone("UTC")
                }
                val d = sdf.parse(s)
                if (d != null) return d.time
            } catch (_: Exception) {
            }
        }
        return null
    }

    fun fetchCodesFromApi(ctx: Context): Result<List<CodeItem>> {
        return try {
            val conn = (URL(API_URL).openConnection() as HttpURLConnection).apply {
                connectTimeout = 8000
                readTimeout = 8000
                setRequestProperty("Accept", "application/json")
                setRequestProperty("User-Agent", "CodeLoaderWWM-Android/2.0.0")
            }
            val status = conn.responseCode
            if (status !in 200..299) {
                return Result.failure(IllegalStateException("HTTP $status"))
            }
            val body = conn.inputStream.bufferedReader().use { it.readText() }
            val json = JSONObject(body)
            val arr = json.optJSONArray("active") ?: JSONArray()
            val items = ArrayList<CodeItem>(arr.length())
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val code = obj.optString("code").trim()
                if (code.isEmpty()) continue
                val addedMs = if (obj.isNull("addedAt")) null else parseIsoUtcMs(obj.optString("addedAt"))
                val expMs = if (obj.isNull("expiresAt")) null else parseIsoUtcMs(obj.optString("expiresAt"))
                val tagArr = obj.optJSONArray("tags")
                val tags = mutableListOf<String>()
                if (tagArr != null) {
                    for (t in 0 until tagArr.length()) {
                        val ts = tagArr.optString(t).trim()
                        if (ts.isNotEmpty()) tags.add(ts)
                    }
                }
                items.add(CodeItem(code, addedMs, expMs, tags, isManual = false))
            }
            saveApiItems(ctx, items)
            Result.success(items)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun saveApiItems(ctx: Context, items: List<CodeItem>) {
        val arr = JSONArray()
        val legacy = JSONArray()
        for (it in items) {
            legacy.put(it.code)
            val obj = JSONObject().put("code", it.code)
            if (it.addedAtMs != null) obj.put("addedAtMs", it.addedAtMs)
            if (it.expiresAtMs != null) obj.put("expiresAtMs", it.expiresAtMs)
            val tArr = JSONArray()
            it.tags.forEach { t -> tArr.put(t) }
            obj.put("tags", tArr)
            arr.put(obj)
        }
        prefs(ctx).edit()
            .putString(KEY_CODES_V2, arr.toString())
            .putString(KEY_CODES, legacy.toString())
            .apply()
    }

    private fun getApiItems(ctx: Context): List<CodeItem> {
        val rawV2 = prefs(ctx).getString(KEY_CODES_V2, null)
        if (!rawV2.isNullOrBlank()) {
            try {
                val arr = JSONArray(rawV2)
                val out = ArrayList<CodeItem>(arr.length())
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val code = obj.optString("code").trim()
                    if (code.isEmpty()) continue
                    val added = if (obj.has("addedAtMs")) obj.optLong("addedAtMs") else null
                    val exp = if (obj.has("expiresAtMs")) obj.optLong("expiresAtMs") else null
                    val tArr = obj.optJSONArray("tags")
                    val tags = mutableListOf<String>()
                    if (tArr != null) {
                        for (j in 0 until tArr.length()) {
                            val s = tArr.optString(j).trim()
                            if (s.isNotEmpty()) tags.add(s)
                        }
                    }
                    out.add(CodeItem(code, added, exp, tags, isManual = false))
                }
                return out
            } catch (_: Exception) {
            }
        }
        // Backwards-compatible fallback from v1.3.0
        val raw = prefs(ctx).getString(KEY_CODES, null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { i ->
                arr.optString(i).trim().takeIf { it.isNotEmpty() }?.let { CodeItem(it) }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun getManualCodes(ctx: Context): List<String> {
        val raw = prefs(ctx).getString(KEY_MANUAL_CODES, null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { arr.optString(it).trim().takeIf { s -> s.isNotEmpty() } }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun addManualCodes(ctx: Context, newCodes: List<String>): Int {
        val existing = getManualCodes(ctx).toMutableList()
        val seen = existing.map { it.lowercase(Locale.US) }.toMutableSet()
        var added = 0
        for (raw in newCodes) {
            val c = raw.trim()
            if (c.isNotEmpty() && !c.startsWith("#") && seen.add(c.lowercase(Locale.US))) {
                existing.add(c)
                added++
            }
        }
        val arr = JSONArray()
        existing.forEach { arr.put(it) }
        prefs(ctx).edit().putString(KEY_MANUAL_CODES, arr.toString()).apply()
        return added
    }

    fun getAllItems(ctx: Context): List<CodeItem> {
        val seen = HashSet<String>()
        val result = ArrayList<CodeItem>()
        for (c in getManualCodes(ctx)) {
            if (seen.add(c.lowercase(Locale.US))) {
                result.add(CodeItem(code = c, isManual = true))
            }
        }
        for (item in getApiItems(ctx)) {
            if (seen.add(item.code.lowercase(Locale.US))) {
                result.add(item)
            }
        }
        return result
    }

    fun getLatestApiAddedMs(items: List<CodeItem>): Long? {
        var maxMs: Long? = null
        for (it in items) {
            val a = it.addedAtMs ?: continue
            if (maxMs == null || a > maxMs) maxMs = a
        }
        return maxMs
    }

    fun getSortMode(ctx: Context): Int = prefs(ctx).getInt(KEY_SORT_MODE, 0).coerceIn(0, SORT_LABELS.lastIndex)
    fun setSortMode(ctx: Context, mode: Int) = prefs(ctx).edit().putInt(KEY_SORT_MODE, mode.coerceIn(0, SORT_LABELS.lastIndex)).apply()

    fun sortItems(items: List<CodeItem>, sortMode: Int, usedSet: Set<String>, nowMs: Long): List<CodeItem> {
        return when (sortMode) {
            0 -> items.sortedWith(
                compareByDescending<CodeItem> { if (it.isManual) 1 else 0 }
                    .thenByDescending { it.addedAtMs ?: Long.MIN_VALUE }
                    .thenBy { it.code.lowercase(Locale.US) }
            )
            1 -> items.sortedWith(
                compareBy<CodeItem> {
                    when {
                        it.expiresAtMs == null -> 1
                        it.isExpired(nowMs) -> 2
                        else -> 0
                    }
                }.thenBy { it.expiresAtMs ?: Long.MAX_VALUE }
                    .thenByDescending { it.addedAtMs ?: Long.MIN_VALUE }
            )
            2 -> items.sortedWith(
                compareBy<CodeItem> { if (usedSet.contains(it.code)) 1 else 0 }
                    .thenByDescending { it.addedAtMs ?: Long.MIN_VALUE }
            )
            else -> items.sortedBy { it.code.lowercase(Locale.US) }
        }
    }

    fun getUsedSet(ctx: Context): MutableSet<String> {
        val set = prefs(ctx).getStringSet(KEY_USED, emptySet()) ?: emptySet()
        return set.toMutableSet()
    }

    fun markUsed(ctx: Context, code: String) {
        val set = getUsedSet(ctx)
        set.add(code)
        prefs(ctx).edit().putStringSet(KEY_USED, set).apply()
    }

    fun unmarkUsed(ctx: Context, code: String) {
        val set = getUsedSet(ctx)
        set.remove(code)
        prefs(ctx).edit().putStringSet(KEY_USED, set).apply()
    }

    fun resetUsed(ctx: Context) {
        prefs(ctx).edit().remove(KEY_USED).apply()
    }

    fun getSortedUnusedItems(ctx: Context): List<CodeItem> {
        val nowMs = System.currentTimeMillis()
        val used = getUsedSet(ctx)
        val sortMode = getSortMode(ctx)
        return sortItems(getAllItems(ctx).filter { !used.contains(it.code) }, sortMode, used, nowMs)
    }

    fun getPointCount(ctx: Context): Int = prefs(ctx).getInt(KEY_POINT_COUNT, 4).coerceIn(1, 6)
    fun setPointCount(ctx: Context, count: Int) {
        val c = count.coerceIn(1, 6)
        prefs(ctx).edit().putInt(KEY_POINT_COUNT, c).apply()
        if (getPasteStep(ctx) > c) setPasteStep(ctx, c)
    }

    fun getPasteStep(ctx: Context): Int = prefs(ctx).getInt(KEY_PASTE_STEP, 2).coerceIn(0, 6)
    fun setPasteStep(ctx: Context, step: Int) = prefs(ctx).edit().putInt(KEY_PASTE_STEP, step.coerceIn(0, 6)).apply()

    fun savePoints(ctx: Context, points: List<PointF2>) {
        val arr = JSONArray()
        points.take(6).forEach { p ->
            arr.put(JSONObject().put("x", p.x.toDouble()).put("y", p.y.toDouble()))
        }
        prefs(ctx).edit().putString(KEY_POINTS, arr.toString()).apply()
    }

    fun getPoints(ctx: Context): List<PointF2> {
        val raw = prefs(ctx).getString(KEY_POINTS, null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            (0 until minOf(6, arr.length())).map { i ->
                val obj = arr.getJSONObject(i)
                PointF2(obj.getDouble("x").toFloat(), obj.getDouble("y").toFloat())
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun getStepDelayMs(ctx: Context): Long = prefs(ctx).getLong(KEY_STEP_DELAY, 450L).coerceIn(150L, 1500L)
    fun setStepDelayMs(ctx: Context, ms: Long) = prefs(ctx).edit().putLong(KEY_STEP_DELAY, ms.coerceIn(150L, 1500L)).apply()

    fun getCycleDelayMs(ctx: Context): Long = prefs(ctx).getLong(KEY_CYCLE_DELAY, 1200L).coerceIn(500L, 3000L)
    fun setCycleDelayMs(ctx: Context, ms: Long) = prefs(ctx).edit().putLong(KEY_CYCLE_DELAY, ms.coerceIn(500L, 3000L)).apply()

    fun isLongPressPaste(ctx: Context): Boolean = prefs(ctx).getBoolean(KEY_LONG_PRESS_PASTE, false)
    fun setLongPressPaste(ctx: Context, enabled: Boolean) = prefs(ctx).edit().putBoolean(KEY_LONG_PRESS_PASTE, enabled).apply()

    fun copyToClipboard(ctx: Context, text: String) {
        val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
        cm.setPrimaryClip(ClipData.newPlainText("WWM Code", text))
    }

    private fun compareVersions(a: String, b: String): Int {
        val pa = a.trimStart('v', 'V').split('.').map { it.toIntOrNull() ?: 0 }
        val pb = b.trimStart('v', 'V').split('.').map { it.toIntOrNull() ?: 0 }
        val len = maxOf(pa.size, pb.size)
        for (i in 0 until len) {
            val va = pa.getOrElse(i) { 0 }
            val vb = pb.getOrElse(i) { 0 }
            if (va != vb) return va.compareTo(vb)
        }
        return 0
    }

    fun checkAppUpdate(currentVersion: String): Result<UpdateInfo> {
        return try {
            val conn = (URL(RELEASE_API_URL).openConnection() as HttpURLConnection).apply {
                connectTimeout = 8000
                readTimeout = 8000
                setRequestProperty("Accept", "application/vnd.github+json")
                setRequestProperty("User-Agent", "CodeLoaderWWM-Android/$currentVersion")
            }
            if (conn.responseCode !in 200..299) {
                return Result.failure(IllegalStateException("HTTP ${conn.responseCode}"))
            }
            val body = conn.inputStream.bufferedReader().use { it.readText() }
            val json = JSONObject(body)
            val tag = json.optString("tag_name").trim()
            val htmlUrl = json.optString("html_url").trim()
            val notes = json.optString("body").trim()
            var apkUrl = htmlUrl
            val assets = json.optJSONArray("assets") ?: JSONArray()
            for (i in 0 until assets.length()) {
                val obj = assets.optJSONObject(i) ?: continue
                val name = obj.optString("name")
                if (name.endsWith(".apk", ignoreCase = true)) {
                    apkUrl = obj.optString("browser_download_url", htmlUrl)
                    break
                }
            }
            val newer = tag.isNotEmpty() && compareVersions(tag, currentVersion) > 0
            Result.success(UpdateInfo(tag, apkUrl, notes, newer))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}

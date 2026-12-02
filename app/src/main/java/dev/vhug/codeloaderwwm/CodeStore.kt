package dev.vhug.codeloaderwwm

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

data class PointF2(val x: Float, val y: Float)
data class UpdateInfo(val latestVersion: String, val downloadUrl: String, val notes: String, val hasUpdate: Boolean)

object CodeStore {
    private const val PREF = "codeloader_wwm_prefs"
    private const val KEY_CODES = "active_codes"
    private const val KEY_USED = "used_codes"
    private const val KEY_POINTS = "points_json"
    private const val KEY_POINT_COUNT = "point_count"
    private const val KEY_PASTE_STEP = "paste_step"
    private const val KEY_STEP_DELAY = "step_delay_ms"
    private const val KEY_CYCLE_DELAY = "cycle_delay_ms"
    private const val KEY_LONG_PRESS_PASTE = "long_press_paste"
    const val API_URL = "https://myblogs.vhug.workers.dev/api/wwm-codes"
    const val RELEASE_API_URL = "https://api.github.com/repos/Hugz211104/codeloader_apk/releases/latest"

    private fun prefs(ctx: Context) = ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE)

    fun fetchCodesFromApi(ctx: Context): Result<List<String>> {
        return try {
            val conn = (URL(API_URL).openConnection() as HttpURLConnection).apply {
                connectTimeout = 8000
                readTimeout = 8000
                setRequestProperty("Accept", "application/json")
                setRequestProperty("User-Agent", "CodeLoaderWWM-Android/1.0")
            }
            val status = conn.responseCode
            if (status !in 200..299) {
                return Result.failure(IllegalStateException("HTTP $status"))
            }
            val body = conn.inputStream.bufferedReader().use { it.readText() }
            val json = JSONObject(body)
            val arr = json.optJSONArray("active") ?: JSONArray()
            val list = ArrayList<String>(arr.length())
            for (i in 0 until arr.length()) {
                val code = arr.optJSONObject(i)?.optString("code")?.trim().orEmpty()
                if (code.isNotEmpty()) list.add(code)
            }
            saveCodes(ctx, list)
            Result.success(list)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun saveCodes(ctx: Context, codes: List<String>) {
        val arr = JSONArray()
        codes.forEach { arr.put(it) }
        prefs(ctx).edit().putString(KEY_CODES, arr.toString()).apply()
    }

    fun getCodes(ctx: Context): List<String> {
        val raw = prefs(ctx).getString(KEY_CODES, null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { arr.optString(it).takeIf { s -> s.isNotBlank() } }
        } catch (_: Exception) {
            emptyList()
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

    fun getUnusedCodes(ctx: Context): List<String> {
        val used = getUsedSet(ctx)
        return getCodes(ctx).filter { !used.contains(it) }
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

    fun getStepDelayMs(ctx: Context): Long = prefs(ctx).getLong(KEY_STEP_DELAY, 450L)
    fun setStepDelayMs(ctx: Context, ms: Long) = prefs(ctx).edit().putLong(KEY_STEP_DELAY, ms).apply()

    fun getCycleDelayMs(ctx: Context): Long = prefs(ctx).getLong(KEY_CYCLE_DELAY, 1200L)
    fun setCycleDelayMs(ctx: Context, ms: Long) = prefs(ctx).edit().putLong(KEY_CYCLE_DELAY, ms).apply()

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

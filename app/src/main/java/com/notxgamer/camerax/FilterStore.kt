package com.notxgamer.camerax

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

class OnlineFilter(val id: String, val name: String, val category: String, val file: String, val matrix: FloatArray)

/** UI state for the online filter store. */
class OnlineFilterState {
    val filters = mutableStateListOf<OnlineFilter>()
    val downloaded = mutableStateListOf<String>()
    var busyId by mutableStateOf("")
    var loading by mutableStateOf(false)
    var error by mutableStateOf("")
}

object FilterStore {
    const val BASE = "https://raw.githubusercontent.com/notxpvp0182-collab/CameraX/main/filters/"

    fun dir(ctx: Context) = File(ctx.filesDir, "online_filters").apply { mkdirs() }

    private fun get(url: String): String {
        val c = URL(url).openConnection() as HttpURLConnection
        try {
            c.connectTimeout = 15000; c.readTimeout = 25000
            if (c.responseCode !in 200..299) throw Exception("HTTP ${c.responseCode}")
            return c.inputStream.bufferedReader().use { it.readText() }
        } finally { c.disconnect() }
    }

    private fun parse(text: String): List<OnlineFilter> {
        val arr = JSONObject(text).getJSONArray("filters")
        return (0 until arr.length()).map {
            val o = arr.getJSONObject(it)
            val m = o.getJSONArray("matrix")
            OnlineFilter(o.getString("id"), o.getString("name"), o.optString("category"), o.getString("file"),
                FloatArray(m.length()) { i -> m.getDouble(i).toFloat() })
        }
    }

    fun loadCached(ctx: Context, st: OnlineFilterState) {
        val f = File(dir(ctx), "catalog.json")
        if (f.exists()) runCatching { st.filters.clear(); st.filters.addAll(parse(f.readText())) }
        st.downloaded.clear()
        st.downloaded.addAll(st.filters.filter { File(dir(ctx), it.file).exists() }.map { it.id })
    }

    suspend fun refresh(ctx: Context, st: OnlineFilterState) {
        st.loading = true; st.error = ""
        try {
            val txt = withContext(Dispatchers.IO) { get(BASE + "catalog.json") }
            val list = parse(txt)
            File(dir(ctx), "catalog.json").writeText(txt)
            st.filters.clear(); st.filters.addAll(list)
            st.downloaded.clear()
            st.downloaded.addAll(list.filter { File(dir(ctx), it.file).exists() }.map { it.id })
        } catch (e: Throwable) {
            st.error = "Could not load filters (${e.message ?: "offline"})"
        }
        st.loading = false
    }

    suspend fun download(ctx: Context, st: OnlineFilterState, f: OnlineFilter): Boolean {
        st.busyId = f.id
        val ok = try {
            val txt = withContext(Dispatchers.IO) { get(BASE + f.file) }
            if (CubeLut.parse(txt) == null) false else { File(dir(ctx), f.file).writeText(txt); st.downloaded.add(f.id); true }
        } catch (e: Throwable) { false }
        st.busyId = ""
        return ok
    }

    fun lut(ctx: Context, st: OnlineFilterState, id: String): CubeLut? {
        val f = st.filters.firstOrNull { it.id == id } ?: return null
        return runCatching { CubeLut.parse(File(dir(ctx), f.file).readText()) }.getOrNull()
    }
}

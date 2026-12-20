package com.atlasllc.anteater

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID

enum class DlStatus { QUEUED, RUNNING, PAUSED, DONE, FAILED }

/** One link Anteater was fed, from the queue all the way to a saved file. */
data class DownloadItem(
    val id: String = UUID.randomUUID().toString(),
    val url: String,
    val site: String? = null,
    val title: String? = null,
    val audioOnly: Boolean = false,
    val height: Int = 0,
    val audioFormat: String = "mp3",
    val status: DlStatus = DlStatus.QUEUED,
    val percent: Float = -1f,
    val totalBytes: Long = 0,
    val speed: Long = 0,
    val etaSeconds: Long = 0,
    val note: String? = null,
    val savedUri: String? = null,
    val savedName: String? = null,
    val mime: String? = null,
    val sizeBytes: Long = 0,
    val favourite: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    val finishedAt: Long = 0,
) {
    val active get() = status == DlStatus.QUEUED || status == DlStatus.RUNNING
    /** Same link with the same choices: used to stop accidental double downloads. */
    fun sameAs(other: DownloadItem) =
        url == other.url && audioOnly == other.audioOnly && height == other.height && audioFormat == other.audioFormat
    val kind: String get() = when {
        mime?.startsWith("video/") == true -> "video"
        mime?.startsWith("audio/") == true -> "music"
        audioOnly && mime == null -> "music"
        mime == null -> "video"
        else -> "other"
    }

    fun toJson(): JSONObject = JSONObject()
        .put("id", id).put("url", url).put("site", site).put("title", title)
        .put("audioOnly", audioOnly).put("height", height).put("audioFormat", audioFormat)
        .put("status", status.name).put("totalBytes", totalBytes).put("note", note)
        .put("savedUri", savedUri).put("savedName", savedName).put("mime", mime)
        .put("sizeBytes", sizeBytes).put("favourite", favourite)
        .put("createdAt", createdAt).put("finishedAt", finishedAt)

    companion object {
        fun fromJson(o: JSONObject) = DownloadItem(
            id = o.optString("id"), url = o.optString("url"),
            site = o.optString("site").ifBlank { null }.takeIf { it != "null" },
            title = o.optString("title").ifBlank { null }.takeIf { it != "null" },
            audioOnly = o.optBoolean("audioOnly"), height = o.optInt("height"),
            audioFormat = o.optString("audioFormat", "mp3"),
            status = runCatching { DlStatus.valueOf(o.optString("status")) }.getOrDefault(DlStatus.FAILED),
            totalBytes = o.optLong("totalBytes"),
            note = o.optString("note").ifBlank { null }.takeIf { it != "null" },
            savedUri = o.optString("savedUri").ifBlank { null }.takeIf { it != "null" },
            savedName = o.optString("savedName").ifBlank { null }.takeIf { it != "null" },
            mime = o.optString("mime").ifBlank { null }.takeIf { it != "null" },
            sizeBytes = o.optLong("sizeBytes"), favourite = o.optBoolean("favourite"),
            createdAt = o.optLong("createdAt"), finishedAt = o.optLong("finishedAt"),
        )
    }
}

/**
 * Every download Anteater knows about, kept in a small file so the queue, paused downloads and
 * the library come back after the app or the phone restarts.
 */
object DownloadStore {
    private val _items = MutableStateFlow<List<DownloadItem>>(emptyList())
    val items: StateFlow<List<DownloadItem>> get() = _items
    private var file: File? = null
    private var loaded = false

    @Synchronized
    fun load(ctx: Context) {
        if (loaded) return
        loaded = true
        val f = File(ctx.filesDir, "downloads.json").also { file = it }
        val list = try {
            if (f.exists()) JSONArray(f.readText()).let { a -> (0 until a.length()).map { DownloadItem.fromJson(a.getJSONObject(it)) } }
            else emptyList()
        } catch (_: Exception) { emptyList() }
        // Anything that was mid-download when the app stopped is paused, ready to carry on.
        val auto = Settings(ctx).autoResume
        _items.value = list.map {
            if (it.status == DlStatus.RUNNING) it.copy(
                status = if (auto) DlStatus.QUEUED else DlStatus.PAUSED,
                percent = -1f, speed = 0, note = "Picked up after a restart"
            ) else it
        }
        save()
    }

    fun get(id: String) = _items.value.firstOrNull { it.id == id }

    @Synchronized
    fun add(items: List<DownloadItem>) {
        _items.value = items + _items.value
        save()
    }

    /** Changes one item. Progress changes skip the file write, status changes save. */
    @Synchronized
    fun update(id: String, persist: Boolean = true, f: (DownloadItem) -> DownloadItem) {
        _items.value = _items.value.map { if (it.id == id) f(it) else it }
        if (persist) save()
    }

    @Synchronized
    fun remove(id: String) {
        _items.value = _items.value.filterNot { it.id == id }
        save()
    }

    @Synchronized
    fun clearFinished() {
        _items.value = _items.value.filter { it.status != DlStatus.DONE && it.status != DlStatus.FAILED }
        save()
    }

    fun nextQueued(): DownloadItem? = _items.value.lastOrNull { it.status == DlStatus.QUEUED }

    private fun save() {
        val f = file ?: return
        val arr = JSONArray()
        _items.value.take(500).forEach { arr.put(it.toJson()) }
        try {
            val tmp = File(f.parentFile, f.name + ".tmp")
            tmp.writeText(arr.toString())
            tmp.renameTo(f)
        } catch (_: Exception) { }
    }
}

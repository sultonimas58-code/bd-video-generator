package app.bdstudios.videogenerator.data

import android.content.Context
import android.net.Uri
import androidx.core.content.FileProvider
import java.io.File
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.json.JSONArray
import org.json.JSONObject

/** One image or video kept in the Reference library. */
data class RefItem(val name: String, val video: Boolean, val saved: Boolean, val createdAt: Long)

/**
 * The "Referensi" library: every image or video sent to a model is copied here
 * first, so it is still readable after the gallery copy is gone. Items that
 * are not marked "simpan permanen" are removed after [KEEP_DAYS] days.
 */
class RefLibrary(private val context: Context) {
    val dir = File(context.filesDir, "refs").apply { mkdirs() }
    private val index = File(dir, "index.json")
    private val lock = Any()
    private val state = MutableStateFlow(load())
    val items: StateFlow<List<RefItem>> = state

    fun file(name: String) = File(dir, name)

    fun uri(item: RefItem): Uri = FileProvider.getUriForFile(context, context.packageName + ".files", file(item.name))

    fun byName(names: List<String>): List<RefItem> {
        val map = state.value.associateBy { it.name }
        return names.mapNotNull { map[it] }
    }

    /** Copies fresh bytes into the library (not yet marked permanent). */
    fun ingest(bytes: ByteArray, video: Boolean): RefItem? = runCatching {
        val name = "r${System.currentTimeMillis()}${(100..999).random()}." + if (video) "mp4" else "jpg"
        file(name).writeBytes(bytes)
        val item = RefItem(name, video, saved = false, createdAt = System.currentTimeMillis())
        write(listOf(item) + state.value)
        item
    }.getOrNull()

    fun setSaved(name: String, saved: Boolean) = write(state.value.map { if (it.name == name) it.copy(saved = saved) else it })

    fun delete(name: String) {
        file(name).delete()
        write(state.value.filter { it.name != name })
    }

    /** Drops unsaved items older than [KEEP_DAYS]; saved ones stay. */
    fun cleanup() {
        val cut = System.currentTimeMillis() - KEEP_DAYS * 86_400_000L
        val (drop, keep) = state.value.partition { !it.saved && it.createdAt < cut }
        drop.forEach { file(it.name).delete() }
        if (drop.isNotEmpty()) write(keep)
    }

    private fun load(): List<RefItem> = runCatching {
        val array = JSONArray(index.readText())
        (0 until array.length()).mapNotNull { array.optJSONObject(it) }.map {
            RefItem(it.optString("name"), it.optBoolean("video"), it.optBoolean("saved"), it.optLong("at"))
        }.filter { file(it.name).isFile }
    }.getOrElse { emptyList() }

    private fun write(list: List<RefItem>) = synchronized(lock) {
        state.value = list
        runCatching {
            index.writeText(JSONArray(list.map { item ->
                JSONObject().put("name", item.name).put("video", item.video).put("saved", item.saved).put("at", item.createdAt)
            }).toString())
        }
    }

    companion object {
        const val KEEP_DAYS = 7
    }
}

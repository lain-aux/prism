package dev.lainaux.prism.core

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

data class BackupRecord(
    val id: String,
    val fileName: String,
    val path: String,
    val createdAt: Long,
    val sizeBytes: Long,
    val rawBytes: Long,
    val entryCount: Int,
    val compression: String,
    val encrypted: Boolean,
    val profile: String,
    val deviceModel: String,
    val deviceCodename: String,
    val durationMs: Long,
    val verified: Boolean? = null,
) {
    val file: File get() = File(path)
    val exists: Boolean get() = file.exists()
}

class BackupStore(context: Context) {

    private val prefs = context.applicationContext.getSharedPreferences("prism_records", Context.MODE_PRIVATE)

    fun all(): List<BackupRecord> {
        val raw = prefs.getString(KEY, null) ?: return emptyList()
        return try {
            val array = JSONArray(raw)
            buildList {
                for (index in 0 until array.length()) {
                    val item = array.optJSONObject(index) ?: continue
                    add(decode(item))
                }
            }.sortedByDescending { it.createdAt }
        } catch (_: Throwable) {
            emptyList()
        }
    }

    fun save(record: BackupRecord) {
        val records = all().filterNot { it.id == record.id } + record
        write(records)
    }

    fun delete(id: String) {
        write(all().filterNot { it.id == id })
    }

    fun find(id: String): BackupRecord? = all().firstOrNull { it.id == id }

    private fun write(records: List<BackupRecord>) {
        val array = JSONArray()
        records.sortedByDescending { it.createdAt }.forEach { array.put(encode(it)) }
        prefs.edit().putString(KEY, array.toString()).apply()
    }

    private fun encode(record: BackupRecord): JSONObject = JSONObject().apply {
        put("id", record.id)
        put("fileName", record.fileName)
        put("path", record.path)
        put("createdAt", record.createdAt)
        put("sizeBytes", record.sizeBytes)
        put("rawBytes", record.rawBytes)
        put("entryCount", record.entryCount)
        put("compression", record.compression)
        put("encrypted", record.encrypted)
        put("profile", record.profile)
        put("deviceModel", record.deviceModel)
        put("deviceCodename", record.deviceCodename)
        put("durationMs", record.durationMs)
        if (record.verified == null) put("verified", JSONObject.NULL) else put("verified", record.verified)
    }

    private fun decode(json: JSONObject): BackupRecord = BackupRecord(
        id = json.optString("id"),
        fileName = json.optString("fileName"),
        path = json.optString("path"),
        createdAt = json.optLong("createdAt"),
        sizeBytes = json.optLong("sizeBytes"),
        rawBytes = json.optLong("rawBytes"),
        entryCount = json.optInt("entryCount"),
        compression = json.optString("compression"),
        encrypted = json.optBoolean("encrypted"),
        profile = json.optString("profile"),
        deviceModel = json.optString("deviceModel"),
        deviceCodename = json.optString("deviceCodename"),
        durationMs = json.optLong("durationMs"),
        verified = if (json.isNull("verified")) null else json.optBoolean("verified"),
    )

    companion object {
        private const val KEY = "records"
    }
}

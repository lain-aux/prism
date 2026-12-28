package dev.lainaux.prism.core

import android.content.Context
import java.io.File

class Settings(context: Context) {

    private val prefs = context.applicationContext.getSharedPreferences("prism_settings", Context.MODE_PRIVATE)

    var compression: Compression
        get() = Compression.from(prefs.getString(KEY_COMPRESSION, Compression.DEFLATE.id).orEmpty())
        set(value) = prefs.edit().putString(KEY_COMPRESSION, value.id).apply()

    var encryptByDefault: Boolean
        get() = prefs.getBoolean(KEY_ENCRYPT, false)
        set(value) = prefs.edit().putBoolean(KEY_ENCRYPT, value).apply()

    var verifyAfterBackup: Boolean
        get() = prefs.getBoolean(KEY_VERIFY, true)
        set(value) = prefs.edit().putBoolean(KEY_VERIFY, value).apply()

    var haptics: Boolean
        get() = prefs.getBoolean(KEY_HAPTICS, true)
        set(value) = prefs.edit().putBoolean(KEY_HAPTICS, value).apply()

    var keepScreenOn: Boolean
        get() = prefs.getBoolean(KEY_KEEP_AWAKE, true)
        set(value) = prefs.edit().putBoolean(KEY_KEEP_AWAKE, value).apply()

    fun outputDir(context: Context): File {
        val external = context.getExternalFilesDir(null) ?: context.filesDir
        return File(external, "backups").also { it.mkdirs() }
    }

    companion object {
        private const val KEY_COMPRESSION = "compression"
        private const val KEY_ENCRYPT = "encrypt"
        private const val KEY_VERIFY = "verify"
        private const val KEY_HAPTICS = "haptics"
        private const val KEY_KEEP_AWAKE = "keep_awake"
    }
}

object AppInfo {
    fun version(context: Context): String = try {
        context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: "0"
    } catch (_: Throwable) {
        "0"
    }
}

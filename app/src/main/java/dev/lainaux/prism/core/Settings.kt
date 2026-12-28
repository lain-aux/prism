package dev.lainaux.prism.core

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import java.io.File

class Settings(context: Context) {

    private val app = context.applicationContext
    private val prefs = app.getSharedPreferences("prism_settings", Context.MODE_PRIVATE)

    var compression: Compression
        get() = Compression.from(prefs.getString(KEY_COMPRESSION, Compression.DEFLATE.id).orEmpty())
        set(value) = prefs.edit().putString(KEY_COMPRESSION, value.id).apply()

    /** The archive password lives in the keystore, not in preferences. */
    var password: String
        get() = SecretStore.read(app).orEmpty()
        set(value) = SecretStore.save(app, value)

    var askPasswordEveryTime: Boolean
        get() = prefs.getBoolean(KEY_ASK, false)
        set(value) = prefs.edit().putBoolean(KEY_ASK, value).apply()

    val hasPassword: Boolean get() = password.isNotBlank()

    /** A document tree the user picked, or null for app storage. */
    var locationUri: String?
        get() = prefs.getString(KEY_LOCATION, null)
        set(value) = prefs.edit().putString(KEY_LOCATION, value).apply()

    var locationLabel: String
        get() = prefs.getString(KEY_LOCATION_LABEL, "App storage").orEmpty()
        set(value) = prefs.edit().putString(KEY_LOCATION_LABEL, value).apply()

    /** Whether the app has ever put the root manager's prompt on screen. */
    var rootAsked: Boolean
        get() = prefs.getBoolean(KEY_ROOT_ASKED, false)
        set(value) = prefs.edit().putBoolean(KEY_ROOT_ASKED, value).apply()

    /** Whether the last probe got a root shell. */
    var rootGranted: Boolean
        get() = prefs.getBoolean(KEY_ROOT_GRANTED, false)
        set(value) = prefs.edit().putBoolean(KEY_ROOT_GRANTED, value).apply()

    /** Wrap the image set in one file instead of leaving a folder of images. */
    var bundle: Boolean
        get() = prefs.getBoolean(KEY_BUNDLE, false)
        set(value) = prefs.edit().putBoolean(KEY_BUNDLE, value).apply()

    var verifyAfterBackup: Boolean
        get() = prefs.getBoolean(KEY_VERIFY, true)
        set(value) = prefs.edit().putBoolean(KEY_VERIFY, value).apply()

    var keepScreenOn: Boolean
        get() = prefs.getBoolean(KEY_KEEP_AWAKE, true)
        set(value) = prefs.edit().putBoolean(KEY_KEEP_AWAKE, value).apply()

    fun outputDir(context: Context): File {
        val external = context.getExternalFilesDir(null) ?: context.filesDir
        return File(external, "backups").also { it.mkdirs() }
    }

    /**
     * Copies a finished archive into the folder the user picked. The engine
     * writes to app storage first, so a long read never depends on a document
     * provider staying alive; the copy is the last step.
     */
    fun copyToChosenLocation(context: Context, file: File): String? {
        val tree = locationUri ?: return null
        return try {
            val treeUri = Uri.parse(tree)
            val resolver = context.contentResolver
            val documentId = DocumentsContract.getTreeDocumentId(treeUri)
            val parent = DocumentsContract.buildDocumentUriUsingTree(treeUri, documentId)
            val target = DocumentsContract.createDocument(
                resolver,
                parent,
                "application/octet-stream",
                file.name,
            ) ?: return null
            resolver.openOutputStream(target)?.use { output ->
                file.inputStream().use { input -> input.copyTo(output, 1 shl 20) }
            } ?: return null
            locationLabel
        } catch (t: Throwable) {
            null
        }
    }

    companion object {
        private const val KEY_COMPRESSION = "compression"
        private const val KEY_ASK = "ask_password"
        private const val KEY_LOCATION = "location_uri"
        private const val KEY_LOCATION_LABEL = "location_label"
        private const val KEY_VERIFY = "verify"
        private const val KEY_KEEP_AWAKE = "keep_awake"
        private const val KEY_BUNDLE = "bundle"
        private const val KEY_ROOT_ASKED = "root_asked"
        private const val KEY_ROOT_GRANTED = "root_granted"
    }
}

object AppInfo {
    fun version(context: Context): String = try {
        context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: "0"
    } catch (_: Throwable) {
        "0"
    }
}

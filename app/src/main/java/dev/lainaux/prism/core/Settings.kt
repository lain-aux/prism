package dev.lainaux.prism.core

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import java.io.File
import java.io.IOException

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
     * Copies a finished backup into the folder the user picked.
     *
     * A bundle is one file. An image set is a directory with several files, so
     * it becomes a directory document with one child per image, each written and
     * checked. If any part fails, everything this call created is removed, so a
     * failed copy never leaves an empty document that looks like a backup.
     */
    fun copyToChosenLocation(context: Context, file: File): CopyResult {
        val tree = locationUri ?: return CopyResult.NoDestination
        val resolver = context.contentResolver
        val treeUri = Uri.parse(tree)
        var createdRoot: Uri? = null
        val createdChildren = ArrayList<Uri>()
        return try {
            val documentId = DocumentsContract.getTreeDocumentId(treeUri)
            val parent = DocumentsContract.buildDocumentUriUsingTree(treeUri, documentId)

            if (file.isDirectory) {
                val directory = DocumentsContract.createDocument(
                    resolver,
                    parent,
                    DocumentsContract.Document.MIME_TYPE_DIR,
                    file.name,
                ) ?: throw IOException("The folder could not be created in ${locationLabel}")
                createdRoot = directory
                val children = file.listFiles()?.sortedBy { it.name }.orEmpty()
                require(children.isNotEmpty()) { "There is nothing to copy" }
                children.forEach { child ->
                    val target = DocumentsContract.createDocument(
                        resolver,
                        directory,
                        mimeFor(child.name),
                        child.name,
                    ) ?: throw IOException("${child.name} could not be created")
                    createdChildren.add(target)
                    var copied = 0L
                    resolver.openOutputStream(target)?.use { output ->
                        child.inputStream().buffered(1 shl 20).use { input ->
                            val buffer = ByteArray(1 shl 20)
                            while (true) {
                                val read = input.read(buffer)
                                if (read <= 0) break
                                output.write(buffer, 0, read)
                                copied += read
                            }
                        }
                    } ?: throw IOException("${child.name} could not be written")
                    if (copied != child.length()) {
                        throw IOException("${child.name} was written short ($copied of ${child.length()} bytes)")
                    }
                }
                CopyResult.Copied("${locationLabel}/${file.name}")
            } else {
                val target = DocumentsContract.createDocument(
                    resolver,
                    parent,
                    mimeFor(file.name),
                    file.name,
                ) ?: throw IOException("The file could not be created in ${locationLabel}")
                createdRoot = target
                var copied = 0L
                resolver.openOutputStream(target)?.use { output ->
                    file.inputStream().buffered(1 shl 20).use { input ->
                        val buffer = ByteArray(1 shl 20)
                        while (true) {
                            val read = input.read(buffer)
                            if (read <= 0) break
                            output.write(buffer, 0, read)
                            copied += read
                        }
                    }
                } ?: throw IOException("The file could not be written")
                if (copied != file.length()) {
                    throw IOException("${file.name} was written short ($copied of ${file.length()} bytes)")
                }
                CopyResult.Copied("${locationLabel}/${file.name}")
            }
        } catch (t: Throwable) {
            createdChildren.forEach { child -> runCatching { DocumentsContract.deleteDocument(resolver, child) } }
            createdRoot?.let { root -> runCatching { DocumentsContract.deleteDocument(resolver, root) } }
            CopyResult.Failed(t.message ?: "The copy to ${locationLabel} failed")
        }
    }

    private fun mimeFor(name: String): String = when {
        name.endsWith(".img") -> "application/octet-stream"
        name.endsWith(".json") -> "application/json"
        name.endsWith(".xz") -> "application/x-xz"
        name.endsWith(".zip") -> "application/zip"
        name.endsWith(".sh") -> "text/x-shellscript"
        else -> "application/octet-stream"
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

sealed interface CopyResult {
    data class Copied(val displayPath: String) : CopyResult
    data class Failed(val message: String) : CopyResult
    data object NoDestination : CopyResult
}

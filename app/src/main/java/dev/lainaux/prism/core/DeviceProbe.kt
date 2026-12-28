package dev.lainaux.prism.core

import android.os.Build

data class DeviceInfo(
    val manufacturer: String,
    val model: String,
    val codename: String,
    val androidRelease: String,
    val sdk: Int,
    val slotSuffix: String,
    val abi: String,
)

data class Fingerprints(val build: String, val vendor: String, val model: String, val device: String)

object DeviceProbe {

    fun fingerprint(): Fingerprints = Fingerprints(
        build = prop("ro.build.fingerprint"),
        vendor = prop("ro.vendor.build.fingerprint"),
        model = prop("ro.product.model"),
        device = prop("ro.product.device"),
    )

    fun read(): DeviceInfo {
        val manufacturer = prop("ro.product.manufacturer").ifBlank { Build.MANUFACTURER.orEmpty() }
        val model = prop("ro.product.model").ifBlank { Build.MODEL.orEmpty() }
        val codename = prop("ro.product.device").ifBlank { Build.DEVICE.orEmpty() }
        val release = prop("ro.build.version.release").ifBlank { Build.VERSION.RELEASE.orEmpty() }
        val slot = prop("ro.boot.slot_suffix")
        val abis = Build.SUPPORTED_ABIS.joinToString(", ")
        return DeviceInfo(
            manufacturer = manufacturer.replaceFirstChar { it.uppercase() },
            model = model,
            codename = codename,
            androidRelease = release,
            sdk = Build.VERSION.SDK_INT,
            slotSuffix = slot,
            abi = abis,
        )
    }

    private fun prop(key: String): String = try {
        val process = ProcessBuilder("getprop", key).start()
        val value = process.inputStream.bufferedReader().readText().trim()
        process.waitFor()
        value
    } catch (_: Throwable) {
        ""
    }
}

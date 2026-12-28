package dev.lainaux.prism.core

data class BackupProfile(
    val id: String,
    val title: String,
    val subtitle: String,
    val icon: ProfileIcon,
    val members: List<String>,
    val wholeDevice: Boolean = false,
    val caution: String? = null,
)

enum class ProfileIcon { IDENTITY, BOOT, MODEM, SYSTEM, ALL, CUSTOM }

/**
 * A profile is a named set of partition names. Members that the device does not
 * have are simply skipped, so the same profile works across vendors and slots.
 */
object Profiles {

    val builtIn: List<BackupProfile> = listOf(
        BackupProfile(
            id = "identity",
            title = "IMEI & identity",
            subtitle = "NVRAM, NV data, persist, modem stashes",
            icon = ProfileIcon.IDENTITY,
            members = listOf(
                "nvram", "nvdata", "persist", "persistbak", "prodnv", "protect1", "protect2",
                "modemst1", "modemst2", "fsg", "misc", "md_udc",
            ),
            caution = "These hold your IMEI and radio calibration. Keep the archive private.",
        ),
        BackupProfile(
            id = "boot",
            title = "Boot chain",
            subtitle = "boot, init_boot, vendor_boot, dtbo, vbmeta",
            icon = ProfileIcon.BOOT,
            members = listOf(
                "boot", "init_boot", "vendor_boot", "recovery", "dtbo", "vbmeta",
                "vbmeta_system", "vbmeta_vendor", "vbmeta_bak",
            ),
        ),
        BackupProfile(
            id = "modem",
            title = "Modem firmware",
            subtitle = "modem, md1img, mcfg, calibration",
            icon = ProfileIcon.MODEM,
            members = listOf(
                "modem", "md1img", "mcfg", "spmfw", "sspm_1", "sspm_2", "scp_1", "scp_2",
                "modemst1", "modemst2", "fsg",
            ),
        ),
        BackupProfile(
            id = "super",
            title = "System (super)",
            subtitle = "The dynamic partition superblock",
            icon = ProfileIcon.SYSTEM,
            members = listOf("super"),
        ),
        BackupProfile(
            id = "all",
            title = "Everything",
            subtitle = "Every partition on the device, including user data",
            icon = ProfileIcon.ALL,
            members = emptyList(),
            wholeDevice = true,
            caution = "Includes user data. Expect tens of gigabytes and a long run.",
        ),
    )

    /** Partitions excluded from the catch-all profile so it stays a firmware image. */
    private val heavyUserPartitions = setOf("userdata", "metadata", "cache", "data")

    fun resolve(profile: BackupProfile, available: List<Partition>): List<Partition> {
        if (profile.wholeDevice) return available
        val byName = available.associateBy { it.name }
        return profile.members.mapNotNull { byName[it] }
    }

    fun resolveFirmware(available: List<Partition>): List<Partition> =
        available.filterNot { it.name in heavyUserPartitions }
}

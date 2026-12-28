package dev.lainaux.prism.core

data class Partition(
    val name: String,
    val device: String,
    val sizeBytes: Long,
) {
    val isLogical: Boolean get() = device.contains("/dm-") || device.contains("mapper")
}

object PartitionRepo {

    private val script = """
        for p in /dev/block/by-name/*; do
          [ -e "${'$'}p" ] || continue
          n=${'$'}{p##*/}
          t=${'$'}(readlink -f "${'$'}p")
          s=${'$'}(blockdev --getsize64 "${'$'}t" 2>/dev/null || echo 0)
          echo "${'$'}n|${'$'}t|${'$'}s"
        done
    """.trimIndent()

    fun list(): List<Partition> {
        val result = Root.run(script, timeoutSeconds = 60L)
        val parsed = result.stdout.lineSequence()
            .mapNotNull { line ->
                val parts = line.trim().split('|')
                if (parts.size != 3) return@mapNotNull null
                val name = parts[0].trim()
                val device = parts[1].trim()
                val size = parts[2].trim().toLongOrNull() ?: 0L
                if (name.isBlank() || device.isBlank()) null else Partition(name, device, size)
            }
            .toList()
        return parsed.sortedBy { it.name }
    }
}

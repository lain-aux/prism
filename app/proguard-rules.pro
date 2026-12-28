# Compose and the Glasmio kit are reached through static calls; R8 keeps the
# composables and their metadata on its own. Nothing here needs reflection at
# runtime, so the only rules are the usual Kotlin coroutine and enum keeps.
-keepclassmembers enum * { *; }
-keepclassmembers class kotlinx.coroutines.** { volatile <fields>; }
-dontwarn org.jetbrains.annotations.**

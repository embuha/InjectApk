package app.froud.apkinject.domain.model

/**
 * ABI inventory for one APK. `missing` lists ABIs the device supports but the
 * APK does not ship — the classic cause of `UnsatisfiedLinkError` crashes.
 */
data class AbiInfo(
    val apkAbis: List<String>,
    val deviceAbis: List<String>,
    val nativeLibCount: Int,
) {
    val compatible: Boolean
        get() = apkAbis.isEmpty() || apkAbis.any { it in deviceAbis }

    val missing: List<String>
        get() = if (apkAbis.isEmpty()) emptyList() else deviceAbis.filter { it !in apkAbis }

    val summary: String
        get() = when {
            apkAbis.isEmpty() -> "Tidak ada library native"
            compatible && missing.isEmpty() -> "Cocok: ${apkAbis.joinToString()}"
            compatible -> "Cocok sebagian, perangkat punya ${missing.joinToString()} tanpa padanan"
            else -> "Tidak cocok: APK ${apkAbis.joinToString()}, perangkat ${deviceAbis.joinToString()}"
        }
}

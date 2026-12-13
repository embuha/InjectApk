package app.froud.apkinject.data.apk

import android.os.Build
import app.froud.apkinject.domain.model.AbiInfo
import app.froud.apkinject.nativebridge.EngineBridge

/** Cross-checks the ABIs declared inside the APK against the device. */
class AbiInspector(private val engine: EngineBridge) {

    fun inspect(file: java.io.File): AbiInfo {
        val scan = engine.scan(file)
        return AbiInfo(
            apkAbis = scan.abis.distinct(),
            deviceAbis = Build.SUPPORTED_ABIS.toList(),
            nativeLibCount = scan.libs.size,
        )
    }

    fun deviceAbis(): List<String> = Build.SUPPORTED_ABIS.toList()

    fun primaryAbi(): String = Build.SUPPORTED_ABIS.firstOrNull().orEmpty()
}

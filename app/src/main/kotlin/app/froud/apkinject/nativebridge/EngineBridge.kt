package app.froud.apkinject.nativebridge

import android.os.Build
import org.json.JSONObject
import java.io.File

/**
 * Kotlin facade over `libengine.so`. All heavy APK parsing (ZIP, DEX, ELF, AXML)
 * happens natively; this class only maps the JSON result into Kotlin types.
 */
class EngineBridge {

    data class NativeDex(val name: String, val version: String, val classes: Int, val methods: Int, val strings: Int, val valid: Boolean)
    data class NativeLib(val name: String, val abi: String, val size: Long)
    data class NativeManifest(val bytes: Int, val strings: Int, val hasApplication: Boolean)

    data class NativeScan(
        val ok: Boolean,
        val error: String?,
        val dex: List<NativeDex>,
        val abis: List<String>,
        val libs: List<NativeLib>,
        val manifest: NativeManifest?,
    )

    fun scan(file: File, deviceAbi: String = Build.SUPPORTED_ABIS.firstOrNull().orEmpty()): NativeScan {
        val raw = runCatching { nativeScanApk(file.absolutePath, deviceAbi) }.getOrNull()
            ?: return NativeScan(false, "native engine unavailable", emptyList(), emptyList(), emptyList(), null)
        val json = runCatching { JSONObject(raw) }.getOrElse {
            return NativeScan(false, it.message, emptyList(), emptyList(), emptyList(), null)
        }
        if (!json.optBoolean("ok")) {
            return NativeScan(false, json.optString("error"), emptyList(), emptyList(), emptyList(), null)
        }

        val dex = mutableListOf<NativeDex>()
        json.optJSONArray("dex")?.let { array ->
            for (index in 0 until array.length()) {
                val item = array.getJSONObject(index)
                dex += NativeDex(
                    name = item.optString("name"),
                    version = item.optString("version"),
                    classes = item.optInt("classes"),
                    methods = item.optInt("methods"),
                    strings = item.optInt("strings"),
                    valid = item.optBoolean("valid"),
                )
            }
        }

        val abis = mutableListOf<String>()
        json.optJSONArray("abis")?.let { array ->
            for (index in 0 until array.length()) abis += array.getString(index)
        }

        val libs = mutableListOf<NativeLib>()
        json.optJSONArray("libs")?.let { array ->
            for (index in 0 until array.length()) {
                val item = array.getJSONObject(index)
                libs += NativeLib(item.optString("name"), item.optString("abi"), item.optLong("size"))
            }
        }

        val manifest = json.optJSONObject("manifest")?.let {
            NativeManifest(
                bytes = it.optInt("bytes"),
                strings = it.optInt("strings"),
                hasApplication = it.optBoolean("hasApplication"),
            )
        }

        return NativeScan(true, null, dex, abis, libs, manifest)
    }

    private external fun nativeScanApk(path: String, deviceAbi: String): String?

    init {
        loaded
    }

    companion object {
        val loaded: Boolean by lazy {
            runCatching { System.loadLibrary("engine") }.isSuccess
        }
    }
}

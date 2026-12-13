package app.froud.apkinject.domain.model

data class ProcessStep(
    val id: String,
    val title: String = "",
    val detail: String = "",
    val state: State = State.PENDING,
    val timestamp: Long = 0L,
) {
    enum class State { PENDING, RUNNING, DONE, FAILED, SKIPPED }
}

/** Ordered pipeline shown on the inject screen. Kept in one place so the UI and
 * the use case cannot drift apart. */
object ProcessPipeline {
    const val OPEN = "open"
    const val MANIFEST = "manifest"
    const val NATIVE = "native"
    const val ABI = "abi"
    const val REBUILD = "rebuild"
    const val SIGN = "sign"
    const val INSTALL = "install"
    const val LOG = "log"
    const val REPORT = "report"

    fun initial(): List<ProcessStep> = listOf(
        ProcessStep(OPEN, "Membuka berkas APK"),
        ProcessStep(MANIFEST, "Membaca AndroidManifest.xml"),
        ProcessStep(NATIVE, "Memindai dex, resource, dan ELF"),
        ProcessStep(ABI, "Membandingkan ABI dengan perangkat"),
        ProcessStep(REBUILD, "Menyusun ulang APK"),
        ProcessStep(SIGN, "Menandatangani ulang (v1+v2)"),
        ProcessStep(INSTALL, "Memasang hasil rebuild"),
        ProcessStep(LOG, "Menangkap logcat"),
        ProcessStep(REPORT, "Menulis laporan"),
    )

    private val titles: Map<String, String> by lazy { initial().associate { it.id to it.title } }

    fun titleOf(id: String): String = titles[id] ?: id
}

package app.froud.apkinject.domain.usecase

import app.froud.apkinject.core.storage.ResultsStore
import app.froud.apkinject.data.antisplit.SplitMerger
import app.froud.apkinject.data.antisplit.SplitResolver
import app.froud.apkinject.data.rebuild.SigningIdentity
import app.froud.apkinject.domain.model.ProcessPipeline
import app.froud.apkinject.domain.model.ProcessStep
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/** Merges base + configuration splits, re-signs, and stores the result. */
class MergeSplitsUseCase(
    private val resolver: SplitResolver,
    private val merger: SplitMerger,
    private val signing: SigningIdentity,
    private val store: ResultsStore,
) {

    data class Outcome(val output: File, val packageName: String, val mergedAbis: List<String>, val skipped: List<String>)

    suspend fun execute(
        base: File,
        splits: List<File>,
        emit: (ProcessStep) -> Unit = {},
    ): Outcome = withContext(Dispatchers.IO) {
        require(splits.isNotEmpty()) { "tidak ada split yang dipilih" }

        emit(ProcessStep("resolve", "Membaca split", state = ProcessStep.State.RUNNING))
        val resolved = resolver.resolve(listOf(base) + splits)
        val baseInfo = resolved.firstOrNull { it.isBase } ?: error("base APK tidak memiliki manifest valid")
        val mismatched = resolved.filter { it.packageName != baseInfo.packageName }
        require(mismatched.isEmpty()) {
            "split berasal dari paket berbeda: ${mismatched.map { it.file.name }}"
        }
        emit(
            ProcessStep(
                "resolve",
                "Membaca split",
                state = ProcessStep.State.DONE,
                detail = "${resolved.size} APK · ${baseInfo.packageName}",
            )
        )

        emit(ProcessStep("merge", "Menggabungkan split", state = ProcessStep.State.RUNNING))
        val scratch = File(base.parentFile, "${base.nameWithoutExtension}-merged-raw.apk")
        val merged = merger.merge(base, splits, scratch)
        emit(
            ProcessStep(
                "merge",
                "Menggabungkan split",
                state = ProcessStep.State.DONE,
                detail = "ABI: ${merged.mergedAbis.joinToString().ifBlank { "-" }}",
            )
        )

        emit(ProcessStep("sign", "Menandatangani ulang", state = ProcessStep.State.RUNNING))
        val output = store.mergedFile(base.name)
        signing.sign(scratch, output, 28)
        scratch.delete()
        emit(ProcessStep("sign", "Menandatangani ulang", state = ProcessStep.State.DONE, detail = output.name))

        Outcome(output, baseInfo.packageName, merged.mergedAbis, merged.skipped)
    }
}

package app.froud.apkcore.sig

import com.android.apksig.ApkSigner
import java.io.File
import java.security.PrivateKey
import java.security.cert.X509Certificate

/** APK Signature Scheme v1 (JAR signing). Kept for API 28 devices. */
object V1Signer {

    fun sign(
        input: File,
        output: File,
        privateKey: PrivateKey,
        certificate: X509Certificate,
        alias: String = "injectapk",
    ) {
        val config = ApkSigner.SignerConfig.Builder(alias, privateKey, listOf(certificate)).build()
        ApkSigner.Builder(listOf(config))
            .setInputApk(input)
            .setOutputApk(output)
            .setV1SigningEnabled(true)
            .setV2SigningEnabled(false)
            .setV3SigningEnabled(false)
            .build()
            .sign()
    }
}

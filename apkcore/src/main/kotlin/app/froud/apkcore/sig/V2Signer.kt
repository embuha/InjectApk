package app.froud.apkcore.sig

import com.android.apksig.ApkSigner
import java.io.File
import java.security.PrivateKey
import java.security.cert.X509Certificate

/** APK Signature Scheme v2. Required for API 30+. */
object V2Signer {

    fun sign(
        input: File,
        output: File,
        privateKey: PrivateKey,
        certificate: X509Certificate,
        alias: String = "injectapk",
        minSdk: Int = 28,
    ) {
        val config = ApkSigner.SignerConfig.Builder(alias, privateKey, listOf(certificate)).build()
        ApkSigner.Builder(listOf(config))
            .setInputApk(input)
            .setOutputApk(output)
            .setMinSdkVersion(minSdk)
            .setV1SigningEnabled(true)
            .setV2SigningEnabled(true)
            .setV3SigningEnabled(minSdk >= 28)
            .build()
            .sign()
    }
}

package app.froud.apkinject.data.rebuild

import android.content.Context
import app.froud.apkcore.sig.V2Signer
import app.froud.apkinject.core.util.Log
import org.bouncycastle.asn1.x500.X500Name
import org.bouncycastle.cert.jcajce.JcaX509CertificateConverter
import org.bouncycastle.cert.jcajce.JcaX509v3CertificateBuilder
import org.bouncycastle.jce.provider.BouncyCastleProvider
import org.bouncycastle.operator.jcajce.JcaContentSignerBuilder
import java.io.File
import java.math.BigInteger
import java.security.KeyPairGenerator
import java.security.KeyStore
import java.security.PrivateKey
import java.security.Security
import java.security.cert.X509Certificate
import java.util.Date

/**
 * Holds the self-signed key used to re-sign rebuilt APKs. The identity is
 * generated once and kept in app-private storage; it is intentionally not the
 * developer's key, so rebuilt packages must be installed as a fresh package.
 */
class SigningIdentity(context: Context) {

    private val keyStoreFile = File(context.filesDir, "signing.p12")
    private val password = "injectapk".toCharArray()

    @Volatile
    private var cached: Credentials? = null

    data class Credentials(val privateKey: PrivateKey, val certificate: X509Certificate)

    fun credentials(): Credentials = cached ?: synchronized(this) {
        cached ?: loadOrCreate().also { cached = it }
    }

    fun sign(input: File, output: File, minSdk: Int = 28): File {
        val credentials = credentials()
        V2Signer.sign(input, output, credentials.privateKey, credentials.certificate, minSdk = minSdk)
        return output
    }

    private fun loadOrCreate(): Credentials {
        if (keyStoreFile.exists()) {
            runCatching {
                val store = KeyStore.getInstance("PKCS12")
                keyStoreFile.inputStream().use { store.load(it, password) }
                val alias = store.aliases().toList().first()
                val key = store.getKey(alias, password) as PrivateKey
                val certificate = store.getCertificate(alias) as X509Certificate
                return Credentials(key, certificate)
            }.onFailure { Log.w("cannot load signing identity, regenerating", it) }
        }
        return generate()
    }

    private fun generate(): Credentials {
        Security.addProvider(BouncyCastleProvider())
        val keyPair = KeyPairGenerator.getInstance("RSA").apply { initialize(2048) }.generateKeyPair()
        val now = System.currentTimeMillis()
        val subject = X500Name("CN=InjectApk Self Signed, O=InjectApk, C=ID")
        val builder = JcaX509v3CertificateBuilder(
            subject,
            BigInteger.valueOf(now),
            Date(now - 86_400_000L),
            Date(now + 10L * 365 * 86_400_000L),
            subject,
            keyPair.public,
        )
        val signer = JcaContentSignerBuilder("SHA256withRSA").build(keyPair.private)
        val certificate = JcaX509CertificateConverter().getCertificate(builder.build(signer))

        val store = KeyStore.getInstance("PKCS12")
        store.load(null, password)
        store.setKeyEntry("injectapk", keyPair.private, password, arrayOf(certificate))
        keyStoreFile.outputStream().use { store.store(it, password) }

        return Credentials(keyPair.private, certificate)
    }
}

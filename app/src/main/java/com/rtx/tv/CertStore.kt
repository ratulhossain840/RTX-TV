// File: CertStore.kt
// Path: RTX-TV/app/src/main/java/com/rtx/tv/CertStore.kt

package com.rtx.tv

import android.content.Context
import org.bouncycastle.asn1.x500.X500Name
import org.bouncycastle.cert.jcajce.JcaX509CertificateConverter
import org.bouncycastle.cert.jcajce.JcaX509v3CertificateBuilder
import org.bouncycastle.operator.jcajce.JcaContentSignerBuilder
import java.io.File
import java.math.BigInteger
import java.net.InetSocketAddress
import java.net.Socket
import java.security.Principal
import java.security.KeyPairGenerator
import java.security.KeyStore
import java.security.MessageDigest
import java.security.SecureRandom
import java.security.cert.X509Certificate
import java.util.Date
import javax.net.ssl.KeyManager
import javax.net.ssl.KeyManagerFactory
import javax.net.ssl.X509ExtendedKeyManager
import javax.net.ssl.X509KeyManager
import javax.net.ssl.SSLContext
import javax.net.ssl.SSLSocket
import javax.net.ssl.X509TrustManager

/** ফোনের নিজস্ব সার্টিফিকেট তৈরি, সংরক্ষণ এবং TLS সংযোগ। */
class CertStore(context: Context) {
    private val file = File(context.filesDir, "rtx_client.p12")
    private val prefs = context.getSharedPreferences("rtx_tv", Context.MODE_PRIVATE)
    private val password = "rtxtv".toCharArray()
    // একবার পড়া চাবি মনে রাখা হয়, তাই পরের কানেক্ট দ্রুত
    private val keyStore: KeyStore
        get() = synchronized(lock) { cached ?: loadOrCreate().also { cached = it } }

    val clientCertificate: X509Certificate
        get() = keyStore.getCertificate(ALIAS) as X509Certificate

    private fun loadOrCreate(): KeyStore {
        val ks = KeyStore.getInstance("PKCS12")
        if (file.exists()) {
            file.inputStream().use { ks.load(it, password) }
            return ks
        }
        ks.load(null, null)
        val pair = KeyPairGenerator.getInstance("RSA").apply { initialize(2048) }.generateKeyPair()
        val now = System.currentTimeMillis()
        val name = X500Name("CN=RTX TV")
        val builder = JcaX509v3CertificateBuilder(
            name, BigInteger.valueOf(now),
            Date(now - DAY), Date(now + 3650 * DAY),
            name, pair.public
        )
        val signer = JcaContentSignerBuilder("SHA256withRSA").build(pair.private)
        val cert = JcaX509CertificateConverter().getCertificate(builder.build(signer))
        ks.setKeyEntry(ALIAS, pair.private, password, arrayOf(cert))
        file.outputStream().use { ks.store(it, password) }
        return ks
    }

    /** টিভির সার্টিফিকেট self-signed, তাই পেয়ারিংয়ের সময়ের ছাপ মিলিয়ে দেখা হয়। */
    fun openSocket(host: String, port: Int): SSLSocket {
        val kmf = KeyManagerFactory.getInstance(KeyManagerFactory.getDefaultAlgorithm())
        kmf.init(keyStore, password)
        val trust = object : X509TrustManager {
            override fun checkClientTrusted(chain: Array<X509Certificate>, authType: String) {}
            override fun checkServerTrusted(chain: Array<X509Certificate>, authType: String) {}
            override fun getAcceptedIssuers(): Array<X509Certificate> = emptyArray()
        }
        val ssl = SSLContext.getInstance("TLS")
        // টিভি যাই চাক, ফোনের সার্টিফিকেটটি যেন সবসময় পাঠানো হয়
        val own = kmf.keyManagers.filterIsInstance<X509KeyManager>().first()
        val always = object : X509ExtendedKeyManager() {
            override fun chooseClientAlias(types: Array<out String>?, issuers: Array<out Principal>?, socket: Socket?) = ALIAS
            override fun chooseServerAlias(type: String?, issuers: Array<out Principal>?, socket: Socket?): String? = null
            override fun getClientAliases(type: String?, issuers: Array<out Principal>?) = arrayOf(ALIAS)
            override fun getServerAliases(type: String?, issuers: Array<out Principal>?): Array<String>? = null
            override fun getCertificateChain(alias: String?) = own.getCertificateChain(ALIAS)
            override fun getPrivateKey(alias: String?) = own.getPrivateKey(ALIAS)
        }
        ssl.init(arrayOf<KeyManager>(always), arrayOf(trust), SecureRandom())
        val socket = ssl.socketFactory.createSocket() as SSLSocket
        try {
            socket.connect(InetSocketAddress(host, port), 5000)
            socket.soTimeout = 20000
            socket.tcpNoDelay = true // বাটনের ছোট বার্তা সাথে সাথে যায়
            socket.keepAlive = true
            socket.startHandshake()
        } catch (e: Exception) {
            socket.close()
            throw e
        }
        return socket
    }

    fun serverCertificate(socket: SSLSocket): X509Certificate =
        socket.session.peerCertificates[0] as X509Certificate

    fun remember(host: String, cert: X509Certificate) {
        prefs.edit().putString("pin_$host", fingerprint(cert)).apply()
    }

    fun isPaired(host: String): Boolean = prefs.contains("pin_$host")

    fun matches(host: String, cert: X509Certificate): Boolean =
        prefs.getString("pin_$host", null) == fingerprint(cert)

    fun forget(host: String) {
        prefs.edit().remove("pin_$host").apply()
    }

    private fun fingerprint(cert: X509Certificate): String =
        MessageDigest.getInstance("SHA-256").digest(cert.encoded)
            .joinToString("") { "%02x".format(it) }

    private companion object {
        val lock = Any()
        @Volatile var cached: KeyStore? = null
        const val ALIAS = "rtx"
        const val DAY = 86_400_000L
    }
}

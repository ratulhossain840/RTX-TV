// File: PairingClient.kt
// Path: RTX-TV/app/src/main/java/com/rtx/tv/PairingClient.kt

package com.rtx.tv

import com.rtx.tv.proto.Configuration
import com.rtx.tv.proto.Options
import com.rtx.tv.proto.OuterMessage
import com.rtx.tv.proto.PairingRequest
import com.rtx.tv.proto.Secret
import com.google.protobuf.ByteString
import java.io.Closeable
import java.io.IOException
import java.math.BigInteger
import java.security.MessageDigest
import java.security.cert.X509Certificate
import java.security.interfaces.RSAPublicKey
import javax.net.ssl.SSLSocket

/**
 * Google TV পেয়ারিং (পোর্ট ৬৪৬৭)।
 * আগে start() ডাকুন, টিভিতে কোড দেখা যাবে, তারপর finish(code)।
 * দুটিই background thread থেকে ডাকতে হবে।
 */
class PairingClient(private val certs: CertStore, private val host: String) : Closeable {
    private var socket: SSLSocket? = null

    fun start() {
        val s = certs.openSocket(host, 6467)
        s.soTimeout = 15000
        socket = s

        send(base().setPairingRequest(
            PairingRequest.newBuilder().setServiceName("atvremote").setClientName("RTX TV")))
        read()

        val hex = Options.Encoding.newBuilder().setType(HEXADECIMAL).setSymbolLength(6)
        send(base().setOptions(
            Options.newBuilder().addInputEncodings(hex).setPreferredRole(ROLE_INPUT)))
        read()

        send(base().setConfiguration(
            Configuration.newBuilder().setEncoding(hex).setClientRole(ROLE_INPUT)))
        read()
    }

    /** টিভিতে দেখানো ৬ অক্ষরের কোড দিন। */
    fun finish(code: String) {
        // ফাঁকা জায়গা বাদ, আর অক্ষর O-কে শূন্য ধরা হয়
        val clean = code.filterNot { it.isWhitespace() }.uppercase().replace('O', '0')
        require(clean.matches(Regex("[0-9a-fA-F]{6}"))) { "৬ অক্ষরের কোড দিন (0-9, A-F)" }
        val s = socket ?: throw IOException("পেয়ারিং শুরু হয়নি")
        val server = certs.serverCertificate(s)

        val digest = MessageDigest.getInstance("SHA-256")
        // টিভিকে আসলে যে সার্টিফিকেট পাঠানো হয়েছে সেটি দিয়েই হিসাব
        val sent = s.session.localCertificates?.firstOrNull() as? X509Certificate
            ?: throw IOException("ফোনের সার্টিফিকেট টিভিতে যায়নি")
        update(digest, sent)
        update(digest, server)
        digest.update(byteArrayOf(
            clean.substring(2, 4).toInt(16).toByte(),
            clean.substring(4, 6).toInt(16).toByte()))
        val hash = digest.digest()
        val expected = "%02X".format(hash[0].toInt() and 0xFF)
        require(expected == clean.substring(0, 2)) {
            "কোড মেলেনি (লিখেছেন $clean, যাচাই $expected)"
        }

        s.soTimeout = 15000
        send(base().setSecret(Secret.newBuilder().setSecret(ByteString.copyFrom(hash))))
        read()
        certs.remember(host, server)
    }

    private fun update(digest: MessageDigest, cert: X509Certificate) {
        val key = cert.publicKey as RSAPublicKey
        digest.update(unsigned(key.modulus))
        digest.update(unsigned(key.publicExponent))
    }

    private fun unsigned(n: BigInteger): ByteArray {
        val b = n.toByteArray()
        return if (b.size > 1 && b[0] == 0.toByte()) b.copyOfRange(1, b.size) else b
    }

    private fun base(): OuterMessage.Builder =
        OuterMessage.newBuilder().setProtocolVersion(2).setStatus(STATUS_OK)

    private fun send(message: OuterMessage.Builder) {
        val out = socket!!.outputStream
        message.build().writeDelimitedTo(out)
        out.flush()
    }

    private fun read(): OuterMessage {
        val message = OuterMessage.parseDelimitedFrom(socket!!.inputStream)
            ?: throw IOException("টিভি সংযোগ বন্ধ করে দিয়েছে")
        if (message.status != STATUS_OK) throw IOException("পেয়ারিং ব্যর্থ (${message.status})")
        return message
    }

    override fun close() {
        runCatching { socket?.close() }
        socket = null
    }

    private companion object {
        const val STATUS_OK = 200
        const val HEXADECIMAL = 3
        const val ROLE_INPUT = 1
    }
}

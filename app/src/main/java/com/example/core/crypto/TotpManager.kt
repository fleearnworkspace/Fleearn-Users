package com.example.core.crypto

import android.net.Uri
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import java.nio.ByteBuffer
import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec
import kotlin.math.pow

object TotpManager {

    private const val BASE32_ALPHABET = "ABCDEFGHIJKLMNOPQRSTUVWXYZ234567"
    private const val DEFAULT_PERIOD_SECONDS = 30L
    private const val DEFAULT_DIGITS = 6

    fun generateBase32Secret(numBytes: Int = 20): String {
        val bytes = ByteArray(numBytes)
        SecureRandom().nextBytes(bytes)
        return base32Encode(bytes)
    }

    fun base32Encode(data: ByteArray): String {
        if (data.isEmpty()) return ""
        val output = StringBuilder((data.size * 8 + 4) / 5)
        var buffer = data[0].toInt() and 0xFF
        var next = 1
        var bitsLeft = 8
        while (bitsLeft > 0 || next < data.size) {
            if (bitsLeft < 5) {
                if (next < data.size) {
                    buffer = (buffer shl 8) or (data[next++].toInt() and 0xFF)
                    bitsLeft += 8
                } else {
                    val pad = 5 - bitsLeft
                    buffer = buffer shl pad
                    bitsLeft += pad
                }
            }
            val index = 0x1F and (buffer shr (bitsLeft - 5))
            bitsLeft -= 5
            output.append(BASE32_ALPHABET[index])
        }
        return output.toString()
    }

    fun base32Decode(input: String): ByteArray {
        val cleaned = input.trim().uppercase().replace("=", "").replace(" ", "").replace("-", "")
        if (cleaned.isEmpty()) return ByteArray(0)
        val out = ArrayList<Byte>(cleaned.length * 5 / 8)
        var buffer = 0
        var bitsLeft = 0
        for (ch in cleaned) {
            val value = BASE32_ALPHABET.indexOf(ch)
            if (value < 0) continue
            buffer = (buffer shl 5) or value
            bitsLeft += 5
            if (bitsLeft >= 8) {
                out.add(((buffer shr (bitsLeft - 8)) and 0xFF).toByte())
                bitsLeft -= 8
            }
        }
        return out.toByteArray()
    }

    fun generateTotp(
        secretBase32: String,
        timeMillis: Long = System.currentTimeMillis(),
        periodSeconds: Long = DEFAULT_PERIOD_SECONDS,
        digits: Int = DEFAULT_DIGITS
    ): String {
        val keyBytes = base32Decode(secretBase32)
        if (keyBytes.isEmpty()) return ""
        val counter = (timeMillis / 1000L) / periodSeconds
        return generateHotp(keyBytes, counter, digits)
    }

    private fun generateHotp(keyBytes: ByteArray, counter: Long, digits: Int): String {
        val counterBytes = ByteBuffer.allocate(8).putLong(counter).array()
        val mac = Mac.getInstance("HmacSHA1")
        mac.init(SecretKeySpec(keyBytes, "HmacSHA1"))
        val hash = mac.doFinal(counterBytes)
        val offset = hash[hash.size - 1].toInt() and 0x0F
        val binary = ((hash[offset].toInt() and 0x7F) shl 24) or
            ((hash[offset + 1].toInt() and 0xFF) shl 16) or
            ((hash[offset + 2].toInt() and 0xFF) shl 8) or
            (hash[offset + 3].toInt() and 0xFF)
        val modulus = 10.0.pow(digits.toDouble()).toInt()
        val otp = binary % modulus
        return otp.toString().padStart(digits, '0')
    }

    fun verifyTotp(
        secretBase32: String,
        code: String,
        timeMillis: Long = System.currentTimeMillis(),
        windowSteps: Int = 1,
        periodSeconds: Long = DEFAULT_PERIOD_SECONDS,
        digits: Int = DEFAULT_DIGITS
    ): Boolean {
        val normalized = code.filter { it.isDigit() }
        if (normalized.length != digits) return false
        val keyBytes = base32Decode(secretBase32)
        if (keyBytes.isEmpty()) return false
        val currentCounter = (timeMillis / 1000L) / periodSeconds
        val candidateBytes = normalized.toByteArray(StandardCharsets.UTF_8)
        for (offset in -windowSteps..windowSteps) {
            val expected = generateHotp(keyBytes, currentCounter + offset, digits)
                .toByteArray(StandardCharsets.UTF_8)
            if (MessageDigest.isEqual(expected, candidateBytes)) {
                return true
            }
        }
        return false
    }

    fun remainingSecondsInStep(
        timeMillis: Long = System.currentTimeMillis(),
        periodSeconds: Long = DEFAULT_PERIOD_SECONDS
    ): Int {
        val elapsed = ((timeMillis / 1000L) % periodSeconds).toInt()
        return (periodSeconds.toInt() - elapsed).coerceIn(1, periodSeconds.toInt())
    }

    fun buildOtpAuthUri(
        uid: String,
        secretBase32: String,
        issuer: String = "Fleearn"
    ): String {
        val label = Uri.encode("$issuer:$uid")
        val encodedIssuer = Uri.encode(issuer)
        return "otpauth://totp/$label?secret=$secretBase32&issuer=$encodedIssuer&algorithm=SHA1&digits=6&period=30"
    }

    fun generateQrMatrix(content: String, size: Int = 256): List<List<Boolean>> {
        val hints = mapOf(EncodeHintType.MARGIN to 1)
        val bitMatrix = QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, size, size, hints)
        val rows = ArrayList<List<Boolean>>(bitMatrix.height)
        for (y in 0 until bitMatrix.height) {
            val row = ArrayList<Boolean>(bitMatrix.width)
            for (x in 0 until bitMatrix.width) {
                row.add(bitMatrix[x, y])
            }
            rows.add(row)
        }
        return rows
    }

    fun generateSalt(): String {
        val bytes = ByteArray(16)
        SecureRandom().nextBytes(bytes)
        return bytes.joinToString("") { "%02x".format(it) }
    }

    fun sha256WithSalt(salt: String, secret: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
            .digest("$salt:$secret".toByteArray(StandardCharsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }

    fun verifySaltedSha256(salt: String, secret: String, expectedHex: String): Boolean {
        val computed = sha256WithSalt(salt, secret).toByteArray(StandardCharsets.UTF_8)
        val expected = expectedHex.toByteArray(StandardCharsets.UTF_8)
        return MessageDigest.isEqual(computed, expected)
    }
}

package com.example.core.contacts

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.provider.ContactsContract
import androidx.core.content.ContextCompat
import com.example.domain.model.TelecomOperator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class DevicePhoneContact(
    val name: String,
    val phoneNumber: String
)

object DeviceContactsLoader {

    fun hasContactsPermission(context: Context): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CONTACTS) == PackageManager.PERMISSION_GRANTED

    suspend fun loadPhoneContacts(context: Context, limit: Int = 500): List<DevicePhoneContact> =
        withContext(Dispatchers.IO) {
            if (!hasContactsPermission(context)) return@withContext emptyList()
            val results = mutableListOf<DevicePhoneContact>()
            val seenNumbers = mutableSetOf<String>()
            runCatching {
                val projection = arrayOf(
                    ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME_PRIMARY,
                    ContactsContract.CommonDataKinds.Phone.NUMBER
                )
                context.contentResolver.query(
                    ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                    projection,
                    null,
                    null,
                    "${ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME_PRIMARY} ASC"
                )?.use { cursor ->
                    val nameIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME_PRIMARY)
                    val numIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.NUMBER)
                    while (cursor.moveToNext() && results.size < limit) {
                        val rawName = if (nameIdx >= 0) cursor.getString(nameIdx).orEmpty().trim() else ""
                        val rawNum = if (numIdx >= 0) cursor.getString(numIdx).orEmpty().trim() else ""
                        val normalized = normalizePhoneNumber(rawNum)
                        if (normalized.length >= 6 && seenNumbers.add(normalized)) {
                            results.add(
                                DevicePhoneContact(
                                    name = rawName.ifBlank { normalized },
                                    phoneNumber = normalized
                                )
                            )
                        }
                    }
                }
            }
            results
        }

    fun normalizePhoneNumber(raw: String): String {
        val digits = raw.filter(Char::isDigit)
        return when {
            digits.startsWith("8801") && digits.length >= 13 -> digits.removePrefix("88")
            digits.startsWith("008801") && digits.length >= 15 -> digits.removePrefix("0088")
            else -> digits
        }
    }

    fun detectBangladeshiOperator(normalizedNumber: String): TelecomOperator? {
        return when {
            normalizedNumber.startsWith("017") || normalizedNumber.startsWith("013") -> TelecomOperator.GRAMEENPHONE
            normalizedNumber.startsWith("018") -> TelecomOperator.ROBI
            normalizedNumber.startsWith("016") -> TelecomOperator.AIRTEL_CIRCLE
            normalizedNumber.startsWith("019") || normalizedNumber.startsWith("014") -> TelecomOperator.BANGLALINK
            normalizedNumber.startsWith("015") -> TelecomOperator.TELETALK
            else -> null
        }
    }
}

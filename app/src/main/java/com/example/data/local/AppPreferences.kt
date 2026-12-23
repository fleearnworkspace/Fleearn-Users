package com.example.data.local

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.fleearnDataStore by preferencesDataStore(name = "fleearn_prefs")

data class BiometricAccountEntry(
    val uid: String,
    val name: String,
    val photoUrl: String? = null
)

data class UserAppPreferences(
    val permissionsPromptedOnce: Boolean = false,
    val isDarkTheme: Boolean = true,
    val languageCode: String = "en",
    val currencyCode: String = "FSD",
    val authToken: String? = null,
    val activeUid: String? = null,
    val savedRole: String? = null,
    val showLastSeen: Boolean = true,
    val showProfilePhoto: Boolean = true,
    val showTypingIndicator: Boolean = true,
    val showReadReceipts: Boolean = true,
    val customIconStyle: String = "Winterlands",
    val customGraphicsMode: String = "Obsidian",
    val customFontStyle: String = "Roboto",
    val lastAdViewEpochMs: Long = 0L,
    val dailyInboxMessagesSent: Int = 0,
    val dailyInboxDateKey: String = "",
    val previewStoreJson: String? = null,
    val quizStatesJson: String? = null,
    val adViewStatesJson: String? = null,
    val seenVerifiedWelcomeUids: Set<String> = emptySet(),
    val mutedThreadUids: Set<String> = emptySet(),
    val joinedGroupIds: Set<String> = emptySet(),
    val customThreadNames: Map<String, String> = emptyMap(),
    val cachedProfileJson: String? = null,
    val bgmEnabled: Boolean = false,
    val selectedBgmUrl: String? = null,
    val selectedBgmTitle: String? = null,
    val lastUpdatePopupShownMs: Long = 0L,
    val savedAccountsJson: String? = null,
    val biometricEncryptedPins: Map<String, String> = emptyMap(),
    val biometricAccounts: List<BiometricAccountEntry> = emptyList(),
    val biometricLoginCounts: Map<String, Int> = emptyMap(),
    val privacyBlockMessages: Boolean = false,
    val dailyActivityDateKey: String = "",
    val dailyActivitySeconds: Int = 0
)

class AppPreferencesRepository(private val context: Context) {

    private object Keys {
        val PERMISSIONS_PROMPTED = booleanPreferencesKey("permissions_prompted_once")
        val IS_DARK_THEME = booleanPreferencesKey("is_dark_theme")
        val LANGUAGE_CODE = stringPreferencesKey("language_code")
        val CURRENCY_CODE = stringPreferencesKey("currency_code")
        val AUTH_TOKEN = stringPreferencesKey("auth_token")
        val ACTIVE_UID = stringPreferencesKey("active_uid")
        val SHOW_LAST_SEEN = booleanPreferencesKey("show_last_seen")
        val SHOW_PROFILE_PHOTO = booleanPreferencesKey("show_profile_photo")
        val SHOW_TYPING = booleanPreferencesKey("show_typing")
        val SHOW_READ_RECEIPTS = booleanPreferencesKey("show_read_receipts")
        val CUSTOM_ICON = stringPreferencesKey("custom_icon_style")
        val CUSTOM_GRAPHICS = stringPreferencesKey("custom_graphics_mode")
        val CUSTOM_FONT = stringPreferencesKey("custom_font_style")
        val LAST_AD_VIEW_MS = longPreferencesKey("last_ad_view_ms")
        val DAILY_MSG_SENT = intPreferencesKey("daily_msg_sent")
        val DAILY_MSG_DATE = stringPreferencesKey("daily_msg_date")
        val PREVIEW_STORE_JSON = stringPreferencesKey("preview_store_json")
        val QUIZ_STATES_JSON = stringPreferencesKey("quiz_states_json")
        val AD_VIEW_STATES_JSON = stringPreferencesKey("ad_view_states_json")
        val SEEN_VERIFIED_WELCOME_UIDS = stringSetPreferencesKey("seen_verified_welcome_uids")
        val MUTED_THREAD_UIDS = stringSetPreferencesKey("muted_thread_uids")
        val JOINED_GROUP_IDS = stringSetPreferencesKey("joined_group_ids")
        val CUSTOM_THREAD_NAMES_JSON = stringPreferencesKey("custom_thread_names_json")
        val CACHED_PROFILE_JSON = stringPreferencesKey("cached_profile_json")
        val BGM_ENABLED = booleanPreferencesKey("bgm_enabled")
        val SELECTED_BGM_URL = stringPreferencesKey("selected_bgm_url")
        val SELECTED_BGM_TITLE = stringPreferencesKey("selected_bgm_title")
        val LAST_UPDATE_POPUP_MS = longPreferencesKey("last_update_popup_ms")
        val SAVED_ACCOUNTS_JSON = stringPreferencesKey("saved_accounts_json")
        val BIOMETRIC_PINS_JSON = stringPreferencesKey("biometric_pins_json")
        val BIOMETRIC_ACCOUNTS_JSON = stringPreferencesKey("biometric_accounts_json")
        val BIOMETRIC_COUNTS_JSON = stringPreferencesKey("biometric_counts_json")
        val SAVED_ROLE = stringPreferencesKey("saved_role")
        val PRIVACY_BLOCK_MESSAGES = booleanPreferencesKey("privacy_block_messages")
        val DAILY_ACTIVITY_DATE = stringPreferencesKey("daily_activity_date")
        val DAILY_ACTIVITY_SECONDS = intPreferencesKey("daily_activity_seconds")
    }

    val preferencesFlow: Flow<UserAppPreferences> = context.fleearnDataStore.data.map { prefs ->
        UserAppPreferences(
            permissionsPromptedOnce = prefs[Keys.PERMISSIONS_PROMPTED] ?: false,
            isDarkTheme = prefs[Keys.IS_DARK_THEME] ?: true,
            languageCode = prefs[Keys.LANGUAGE_CODE] ?: "en",
            currencyCode = prefs[Keys.CURRENCY_CODE] ?: "FSD",
            authToken = prefs[Keys.AUTH_TOKEN],
            activeUid = prefs[Keys.ACTIVE_UID],
            savedRole = prefs[Keys.SAVED_ROLE],
            showLastSeen = prefs[Keys.SHOW_LAST_SEEN] ?: true,
            showProfilePhoto = prefs[Keys.SHOW_PROFILE_PHOTO] ?: true,
            showTypingIndicator = prefs[Keys.SHOW_TYPING] ?: true,
            showReadReceipts = prefs[Keys.SHOW_READ_RECEIPTS] ?: true,
            customIconStyle = prefs[Keys.CUSTOM_ICON] ?: "Winterlands",
            customGraphicsMode = prefs[Keys.CUSTOM_GRAPHICS] ?: "Obsidian",
            customFontStyle = prefs[Keys.CUSTOM_FONT] ?: "Roboto",
            lastAdViewEpochMs = prefs[Keys.LAST_AD_VIEW_MS] ?: 0L,
            dailyInboxMessagesSent = prefs[Keys.DAILY_MSG_SENT] ?: 0,
            dailyInboxDateKey = prefs[Keys.DAILY_MSG_DATE] ?: "",
            previewStoreJson = prefs[Keys.PREVIEW_STORE_JSON],
            quizStatesJson = prefs[Keys.QUIZ_STATES_JSON],
            adViewStatesJson = prefs[Keys.AD_VIEW_STATES_JSON],
            seenVerifiedWelcomeUids = prefs[Keys.SEEN_VERIFIED_WELCOME_UIDS] ?: emptySet(),
            mutedThreadUids = prefs[Keys.MUTED_THREAD_UIDS] ?: emptySet(),
            joinedGroupIds = prefs[Keys.JOINED_GROUP_IDS] ?: emptySet(),
            customThreadNames = parseStringMap(prefs[Keys.CUSTOM_THREAD_NAMES_JSON]),
            cachedProfileJson = prefs[Keys.CACHED_PROFILE_JSON],
            bgmEnabled = prefs[Keys.BGM_ENABLED] ?: false,
            selectedBgmUrl = prefs[Keys.SELECTED_BGM_URL],
            selectedBgmTitle = prefs[Keys.SELECTED_BGM_TITLE],
            lastUpdatePopupShownMs = prefs[Keys.LAST_UPDATE_POPUP_MS] ?: 0L,
            savedAccountsJson = prefs[Keys.SAVED_ACCOUNTS_JSON],
            biometricEncryptedPins = parseStringMap(prefs[Keys.BIOMETRIC_PINS_JSON]),
            biometricAccounts = parseBiometricAccounts(prefs[Keys.BIOMETRIC_ACCOUNTS_JSON]),
            biometricLoginCounts = parseIntMap(prefs[Keys.BIOMETRIC_COUNTS_JSON]),
            privacyBlockMessages = prefs[Keys.PRIVACY_BLOCK_MESSAGES] ?: false,
            dailyActivityDateKey = prefs[Keys.DAILY_ACTIVITY_DATE] ?: "",
            dailyActivitySeconds = prefs[Keys.DAILY_ACTIVITY_SECONDS] ?: 0
        )
    }

    private fun parseStringMap(raw: String?): Map<String, String> {
        if (raw.isNullOrBlank()) return emptyMap()
        return runCatching {
            val obj = org.json.JSONObject(raw)
            buildMap {
                val keys = obj.keys()
                while (keys.hasNext()) {
                    val k = keys.next()
                    val v = obj.optString(k).trim()
                    if (k.isNotBlank() && v.isNotBlank()) put(k, v)
                }
            }
        }.getOrDefault(emptyMap())
    }

    private fun parseBiometricAccounts(raw: String?): List<BiometricAccountEntry> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = org.json.JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val item = arr.optJSONObject(i) ?: continue
                    val uid = item.optString("uid").trim()
                    val name = item.optString("name").trim()
                    val photo = item.optString("photoUrl").trim().takeIf { it.isNotEmpty() }
                    if (uid.isNotBlank()) {
                        add(BiometricAccountEntry(uid = uid, name = name.ifBlank { uid }, photoUrl = photo))
                    }
                }
            }
        }.getOrDefault(emptyList())
    }

    suspend fun markPermissionsPrompted() {
        context.fleearnDataStore.edit { it[Keys.PERMISSIONS_PROMPTED] = true }
    }

    suspend fun setDarkTheme(dark: Boolean) {
        context.fleearnDataStore.edit { it[Keys.IS_DARK_THEME] = dark }
    }

    suspend fun setLanguage(code: String) {
        context.fleearnDataStore.edit { it[Keys.LANGUAGE_CODE] = code }
    }

    suspend fun setCurrency(code: String) {
        context.fleearnDataStore.edit { it[Keys.CURRENCY_CODE] = code }
    }

    private fun parseIntMap(raw: String?): Map<String, Int> {
        if (raw.isNullOrBlank()) return emptyMap()
        return runCatching {
            val obj = org.json.JSONObject(raw)
            buildMap {
                val keys = obj.keys()
                while (keys.hasNext()) {
                    val k = keys.next()
                    put(k, obj.optInt(k, 0))
                }
            }
        }.getOrDefault(emptyMap())
    }

    suspend fun saveSession(token: String, uid: String, role: String? = null) {
        context.fleearnDataStore.edit {
            it[Keys.AUTH_TOKEN] = token
            it[Keys.ACTIVE_UID] = uid
            if (!role.isNullOrBlank()) it[Keys.SAVED_ROLE] = role
        }
    }

    suspend fun setSavedRole(role: String?) {
        context.fleearnDataStore.edit {
            if (role.isNullOrBlank()) it.remove(Keys.SAVED_ROLE) else it[Keys.SAVED_ROLE] = role
        }
    }

    suspend fun incrementBiometricLoginCount(uid: String): Int {
        var next = 1
        context.fleearnDataStore.edit { prefs ->
            val current = parseIntMap(prefs[Keys.BIOMETRIC_COUNTS_JSON]).toMutableMap()
            next = (current[uid] ?: 0) + 1
            current[uid] = next
            val obj = org.json.JSONObject()
            current.forEach { (k, v) -> obj.put(k, v) }
            prefs[Keys.BIOMETRIC_COUNTS_JSON] = obj.toString()
        }
        return next
    }

    suspend fun resetBiometricLoginCount(uid: String) {
        context.fleearnDataStore.edit { prefs ->
            val current = parseIntMap(prefs[Keys.BIOMETRIC_COUNTS_JSON]).toMutableMap()
            current[uid] = 0
            val obj = org.json.JSONObject()
            current.forEach { (k, v) -> obj.put(k, v) }
            prefs[Keys.BIOMETRIC_COUNTS_JSON] = obj.toString()
        }
    }

    suspend fun clearSession() {
        context.fleearnDataStore.edit {
            it.remove(Keys.AUTH_TOKEN)
            it.remove(Keys.ACTIVE_UID)
            it.remove(Keys.SAVED_ROLE)
            it.remove(Keys.CACHED_PROFILE_JSON)
            // Revert Premium-only visual perks on logout so non-premium/logged-out state never retains them
            it[Keys.CUSTOM_ICON] = "Winterlands"
            it[Keys.CUSTOM_FONT] = "Roboto"
            it[Keys.CUSTOM_GRAPHICS] = "Obsidian"
        }
    }

    suspend fun updateDiscoverPrivacy(
        showLastSeen: Boolean,
        showPhoto: Boolean,
        showTyping: Boolean,
        showRead: Boolean,
        blockIncomingMessages: Boolean? = null
    ) {
        context.fleearnDataStore.edit {
            it[Keys.SHOW_LAST_SEEN] = showLastSeen
            it[Keys.SHOW_PROFILE_PHOTO] = showPhoto
            it[Keys.SHOW_TYPING] = showTyping
            it[Keys.SHOW_READ_RECEIPTS] = showRead
            if (blockIncomingMessages != null) {
                it[Keys.PRIVACY_BLOCK_MESSAGES] = blockIncomingMessages
            }
        }
    }

    suspend fun addDailyActivitySeconds(dateKey: String, deltaSeconds: Int, serverSeconds: Int? = null): Int {
        var resultSec = 0
        context.fleearnDataStore.edit { prefs ->
            val currentDate = prefs[Keys.DAILY_ACTIVITY_DATE] ?: ""
            val currentSec = if (currentDate == dateKey) (prefs[Keys.DAILY_ACTIVITY_SECONDS] ?: 0) else 0
            val next = if (serverSeconds != null) {
                maxOf(currentSec + deltaSeconds, serverSeconds)
            } else {
                currentSec + deltaSeconds
            }.coerceIn(0, 86400)
            prefs[Keys.DAILY_ACTIVITY_DATE] = dateKey
            prefs[Keys.DAILY_ACTIVITY_SECONDS] = next
            resultSec = next
        }
        return resultSec
    }

    suspend fun setPremiumCustomization(iconStyle: String, graphicsMode: String) {
        context.fleearnDataStore.edit {
            it[Keys.CUSTOM_ICON] = iconStyle
            it[Keys.CUSTOM_GRAPHICS] = graphicsMode
        }
    }

    suspend fun setCustomFontStyle(fontKey: String) {
        context.fleearnDataStore.edit {
            it[Keys.CUSTOM_FONT] = fontKey
        }
    }

    suspend fun setBgmSettings(enabled: Boolean, url: String?, title: String?) {
        context.fleearnDataStore.edit { prefs ->
            prefs[Keys.BGM_ENABLED] = enabled
            if (url.isNullOrBlank()) prefs.remove(Keys.SELECTED_BGM_URL) else prefs[Keys.SELECTED_BGM_URL] = url
            if (title.isNullOrBlank()) prefs.remove(Keys.SELECTED_BGM_TITLE) else prefs[Keys.SELECTED_BGM_TITLE] = title
        }
    }

    suspend fun recordUpdatePopupShown(epochMs: Long) {
        context.fleearnDataStore.edit { it[Keys.LAST_UPDATE_POPUP_MS] = epochMs }
    }

    suspend fun saveSavedAccountsJson(json: String?) {
        context.fleearnDataStore.edit { prefs ->
            if (json.isNullOrBlank()) prefs.remove(Keys.SAVED_ACCOUNTS_JSON)
            else prefs[Keys.SAVED_ACCOUNTS_JSON] = json
        }
    }

    suspend fun recordAdViewTimestamp(epochMs: Long) {
        context.fleearnDataStore.edit { it[Keys.LAST_AD_VIEW_MS] = epochMs }
    }

    suspend fun incrementDailyMessageCount(dateKey: String) {
        context.fleearnDataStore.edit { prefs ->
            val currentDate = prefs[Keys.DAILY_MSG_DATE] ?: ""
            val nextCount = if (currentDate == dateKey) (prefs[Keys.DAILY_MSG_SENT] ?: 0) + 1 else 1
            prefs[Keys.DAILY_MSG_DATE] = dateKey
            prefs[Keys.DAILY_MSG_SENT] = nextCount
        }
    }

    suspend fun savePreviewStoreJson(json: String) {
        context.fleearnDataStore.edit { it[Keys.PREVIEW_STORE_JSON] = json }
    }

    suspend fun saveQuizStatesJson(json: String) {
        context.fleearnDataStore.edit { it[Keys.QUIZ_STATES_JSON] = json }
    }

    suspend fun saveAdViewStatesJson(json: String) {
        context.fleearnDataStore.edit { it[Keys.AD_VIEW_STATES_JSON] = json }
    }

    suspend fun markVerifiedWelcomeSeen(uid: String) {
        context.fleearnDataStore.edit { prefs ->
            val current = prefs[Keys.SEEN_VERIFIED_WELCOME_UIDS] ?: emptySet()
            prefs[Keys.SEEN_VERIFIED_WELCOME_UIDS] = current + uid
        }
    }

    suspend fun toggleMuteThread(uid: String): Boolean {
        var nowMuted = false
        context.fleearnDataStore.edit { prefs ->
            val current = prefs[Keys.MUTED_THREAD_UIDS] ?: emptySet()
            if (uid in current) {
                prefs[Keys.MUTED_THREAD_UIDS] = current - uid
                nowMuted = false
            } else {
                prefs[Keys.MUTED_THREAD_UIDS] = current + uid
                nowMuted = true
            }
        }
        return nowMuted
    }

    suspend fun addJoinedGroupId(groupId: String) {
        context.fleearnDataStore.edit { prefs ->
            val current = prefs[Keys.JOINED_GROUP_IDS] ?: emptySet()
            prefs[Keys.JOINED_GROUP_IDS] = current + groupId
        }
    }

    suspend fun removeJoinedGroupId(groupId: String) {
        context.fleearnDataStore.edit { prefs ->
            val current = prefs[Keys.JOINED_GROUP_IDS] ?: emptySet()
            prefs[Keys.JOINED_GROUP_IDS] = current - groupId
        }
    }

    suspend fun setThreadCustomName(uid: String, customName: String) {
        context.fleearnDataStore.edit { prefs ->
            val current = parseStringMap(prefs[Keys.CUSTOM_THREAD_NAMES_JSON]).toMutableMap()
            val cleaned = customName.trim()
            if (cleaned.isEmpty()) current.remove(uid) else current[uid] = cleaned
            val obj = org.json.JSONObject()
            current.forEach { (k, v) -> obj.put(k, v) }
            prefs[Keys.CUSTOM_THREAD_NAMES_JSON] = obj.toString()
        }
    }

    suspend fun saveCachedProfileJson(json: String?) {
        context.fleearnDataStore.edit { prefs ->
            if (json.isNullOrBlank()) {
                prefs.remove(Keys.CACHED_PROFILE_JSON)
            } else {
                prefs[Keys.CACHED_PROFILE_JSON] = json
            }
        }
    }

    suspend fun setBiometricEnrollment(
        uid: String,
        name: String,
        photoUrl: String?,
        encryptedPin: String
    ) {
        context.fleearnDataStore.edit { prefs ->
            val currentPins = parseStringMap(prefs[Keys.BIOMETRIC_PINS_JSON]).toMutableMap()
            currentPins[uid] = encryptedPin
            val pinsObj = org.json.JSONObject()
            currentPins.forEach { (k, v) -> pinsObj.put(k, v) }
            prefs[Keys.BIOMETRIC_PINS_JSON] = pinsObj.toString()

            val accounts = parseBiometricAccounts(prefs[Keys.BIOMETRIC_ACCOUNTS_JSON])
                .filterNot { it.uid == uid }
                .toMutableList()
            accounts.add(0, BiometricAccountEntry(uid = uid, name = name, photoUrl = photoUrl))
            val arr = org.json.JSONArray()
            accounts.take(8).forEach { entry ->
                arr.put(
                    org.json.JSONObject().apply {
                        put("uid", entry.uid)
                        put("name", entry.name)
                        if (!entry.photoUrl.isNullOrBlank()) put("photoUrl", entry.photoUrl)
                    }
                )
            }
            prefs[Keys.BIOMETRIC_ACCOUNTS_JSON] = arr.toString()
        }
    }

    suspend fun removeBiometricEnrollment(uid: String) {
        context.fleearnDataStore.edit { prefs ->
            val currentPins = parseStringMap(prefs[Keys.BIOMETRIC_PINS_JSON]).toMutableMap()
            currentPins.remove(uid)
            if (currentPins.isEmpty()) {
                prefs.remove(Keys.BIOMETRIC_PINS_JSON)
            } else {
                val pinsObj = org.json.JSONObject()
                currentPins.forEach { (k, v) -> pinsObj.put(k, v) }
                prefs[Keys.BIOMETRIC_PINS_JSON] = pinsObj.toString()
            }

            val accounts = parseBiometricAccounts(prefs[Keys.BIOMETRIC_ACCOUNTS_JSON])
                .filterNot { it.uid == uid }
            if (accounts.isEmpty()) {
                prefs.remove(Keys.BIOMETRIC_ACCOUNTS_JSON)
            } else {
                val arr = org.json.JSONArray()
                accounts.forEach { entry ->
                    arr.put(
                        org.json.JSONObject().apply {
                            put("uid", entry.uid)
                            put("name", entry.name)
                            if (!entry.photoUrl.isNullOrBlank()) put("photoUrl", entry.photoUrl)
                        }
                    )
                }
                prefs[Keys.BIOMETRIC_ACCOUNTS_JSON] = arr.toString()
            }
        }
    }
}

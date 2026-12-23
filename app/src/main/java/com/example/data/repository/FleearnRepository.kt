package com.example.data.repository

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Base64
import android.webkit.MimeTypeMap
import com.example.core.crypto.E2ECryptoManager
import com.example.data.local.*
import com.example.data.remote.*
import com.example.domain.model.*
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.File
import java.util.UUID

sealed interface RepoResult<out T> {
    data class Success<T>(val data: T, val message: String? = null) : RepoResult<T>
    data class Error(val message: String) : RepoResult<Nothing>
}

sealed interface LoginOutcome {
    data class Authenticated(val session: AuthSessionResponse, val message: String? = null) : LoginOutcome
    data class TotpSetupRequired(val setup: TotpSetupPayload) : LoginOutcome
    data class Error(val message: String) : LoginOutcome
}

class FleearnRepository(
    private val context: Context,
    private val api: FleearnApiService,
    private val localDao: FleearnLocalDao,
    private val prefs: AppPreferencesRepository
) {
    private val moshi = NetworkModule.createMoshi()
    private val profileAdapter = moshi.adapter(UserProfile::class.java)
    private val authResponseAdapter = moshi.adapter<ApiResponse<AuthSessionResponse>>(
        com.squareup.moshi.Types.newParameterizedType(ApiResponse::class.java, AuthSessionResponse::class.java)
    )
    private val savedAccountsAdapter = moshi.adapter<List<SavedAccountEntry>>(
        com.squareup.moshi.Types.newParameterizedType(List::class.java, SavedAccountEntry::class.java)
    )

    val preferencesFlow: Flow<UserAppPreferences> = prefs.preferencesFlow
    val recentThreadsFlow: Flow<List<E2EMessageEntity>> = localDao.observeRecentThreads()
    val callLogsFlow: Flow<List<CallLogEntity>> = localDao.observeCallLogs()
    val blockedUidsFlow: Flow<List<BlockedUidEntity>> = localDao.observeBlockedUids()
    val favoriteProductsFlow: Flow<List<FavoriteProductEntity>> = localDao.observeFavorites()

    fun observeMessagesForPeer(peerUid: String): Flow<List<E2EMessageEntity>> =
        localDao.observeMessagesForPeer(peerUid)

    fun parseCachedProfile(json: String?): UserProfile? {
        if (json.isNullOrBlank()) return null
        val rawRole = runCatching { org.json.JSONObject(json).optString("role", "") }.getOrNull()
        if (com.example.domain.logic.FleearnDomainEngine.isBlockedPrivilegedRole(rawRole)) return null
        return runCatching { profileAdapter.fromJson(json) }.getOrNull()
    }

    private suspend fun cacheProfile(profile: UserProfile) {
        runCatching { profileAdapter.toJson(profile) }.getOrNull()?.let {
            prefs.saveCachedProfileJson(it)
        }
    }

    suspend fun publishMyE2EPublicKey() {
        if (NetworkModule.isUsingPlaceholderBackend()) return
        withContext(Dispatchers.IO) {
            runCatching {
                val pubKey = E2ECryptoManager.getOrCreatePublicKeyBase64()
                api.publishE2EPublicKey(mapOf("publicKeyBase64" to pubKey))
            }
        }
    }

    private fun friendlyError(t: Throwable): String {
        val offlineMsg =
            "Your internet connection has been disconnected, please reconnect it otherwise the app will not be able to connect to the server."
        return when (t) {
            is retrofit2.HttpException -> {
                val rawBody = runCatching { t.response()?.errorBody()?.string() }.getOrNull().orEmpty()
                val parsedMsg = runCatching {
                    if (rawBody.trimStart().startsWith("{")) {
                        org.json.JSONObject(rawBody).optString("message").takeIf { it.isNotBlank() }
                    } else null
                }.getOrNull()
                val sanitizedParsed = parsedMsg?.let { msg ->
                    if (msg.contains("cloudflare", ignoreCase = true) ||
                        msg.contains("worker", ignoreCase = true)
                    ) {
                        "Unable to complete request on the server. Please try again."
                    } else msg
                }
                when {
                    !sanitizedParsed.isNullOrBlank() -> sanitizedParsed
                    t.code() == 401 -> "Unauthorized client key or credentials"
                    t.code() == 404 -> "Server service endpoint not found. Please try again shortly."
                    t.code() >= 500 -> "Server is temporarily busy. Please try again shortly."
                    else -> "Server returned HTTP ${t.code()}"
                }
            }
            is com.squareup.moshi.JsonDataException ->
                "Server data mismatch: ${t.localizedMessage ?: "unexpected response format"}"
            is com.squareup.moshi.JsonEncodingException,
            is java.io.EOFException ->
                "Server returned an invalid response. Please try again."
            is java.net.UnknownHostException,
            is java.net.ConnectException,
            is java.net.SocketTimeoutException,
            is java.net.NoRouteToHostException,
            is java.io.IOException -> offlineMsg
            else -> {
                val raw = t.localizedMessage.orEmpty()
                if (raw.contains("cloudflare", ignoreCase = true) ||
                    raw.contains("worker", ignoreCase = true) ||
                    raw.contains("unable to resolve host", ignoreCase = true) ||
                    raw.contains("failed to connect", ignoreCase = true) ||
                    raw.contains("timeout", ignoreCase = true) ||
                    raw.contains("network", ignoreCase = true)
                ) {
                    offlineMsg
                } else {
                    raw.ifBlank { "Network communication error" }
                }
            }
        }
    }

    private suspend inline fun <T> safeCall(crossinline block: suspend () -> ApiResponse<T>): RepoResult<T> {
        if (NetworkModule.isUsingPlaceholderBackend()) {
            return RepoResult.Error(
                "Live server URL is not configured."
            )
        }
        return withContext(Dispatchers.IO) {
            try {
                val resp = block()
                if (resp.success && resp.data != null) {
                    RepoResult.Success(resp.data, resp.message)
                } else if (resp.success) {
                    @Suppress("UNCHECKED_CAST")
                    RepoResult.Success(Unit as T, resp.message)
                } else {
                    RepoResult.Error(resp.message ?: "Request rejected by server")
                }
            } catch (t: Throwable) {
                RepoResult.Error(friendlyError(t))
            }
        }
    }

    private fun parseAndGuardAuthResponse(rawJson: String): RepoResult<AuthSessionResponse> {
        val obj = runCatching { org.json.JSONObject(rawJson) }.getOrNull()
            ?: return RepoResult.Error("Server returned an invalid response. Please try again.")
        if (!obj.optBoolean("success", false)) {
            return RepoResult.Error(obj.optString("message").ifBlank { "Request rejected by server" })
        }
        val dataObj = obj.optJSONObject("data")
            ?: return RepoResult.Error("Server returned an empty login session.")
        val profileObj = dataObj.optJSONObject("profile")
            ?: return RepoResult.Error("Server returned an incomplete profile.")
        val rawRole = profileObj.optString("role", "")
        if (com.example.domain.logic.FleearnDomainEngine.isBlockedPrivilegedRole(rawRole)) {
            return RepoResult.Error("Admin accounts are not allowed to sign in to this app.")
        }
        val parsed = runCatching { authResponseAdapter.fromJson(rawJson) }.getOrNull()
            ?: return RepoResult.Error("Server data mismatch: unable to parse login response.")
        val session = parsed.data
            ?: return RepoResult.Error(parsed.message ?: "Request rejected by server")
        return RepoResult.Success(session, parsed.message)
    }

    suspend fun markPermissionsPrompted() = prefs.markPermissionsPrompted()
    suspend fun setDarkTheme(dark: Boolean) = prefs.setDarkTheme(dark)
    suspend fun setLanguage(code: String) = prefs.setLanguage(code)
    suspend fun setCurrency(code: String) = prefs.setCurrency(code)
    suspend fun setPremiumCustomization(icon: String, graphics: String) =
        prefs.setPremiumCustomization(icon, graphics)

    suspend fun setCustomFontStyle(fontKey: String) =
        prefs.setCustomFontStyle(fontKey)

    suspend fun addJoinedGroupId(groupId: String) = prefs.addJoinedGroupId(groupId)
    suspend fun removeJoinedGroupId(groupId: String) = prefs.removeJoinedGroupId(groupId)

    suspend fun updateDiscoverPrivacy(
        showLastSeen: Boolean,
        showPhoto: Boolean,
        showTyping: Boolean,
        showRead: Boolean,
        blockIncomingMessages: Boolean? = null
    ) = prefs.updateDiscoverPrivacy(showLastSeen, showPhoto, showTyping, showRead, blockIncomingMessages)

    suspend fun addDailyActivitySeconds(dateKey: String, deltaSeconds: Int, serverSeconds: Int? = null): Int =
        prefs.addDailyActivitySeconds(dateKey, deltaSeconds, serverSeconds)

    suspend fun recordAdViewTimestamp(epochMs: Long) = prefs.recordAdViewTimestamp(epochMs)

    suspend fun saveQuizStatesJson(json: String) = prefs.saveQuizStatesJson(json)
    suspend fun saveAdViewStatesJson(json: String) = prefs.saveAdViewStatesJson(json)
    suspend fun markVerifiedWelcomeSeen(uid: String) = prefs.markVerifiedWelcomeSeen(uid)
    suspend fun setBgmSettings(enabled: Boolean, url: String?, title: String?) = prefs.setBgmSettings(enabled, url, title)
    suspend fun recordUpdatePopupShown(epochMs: Long) = prefs.recordUpdatePopupShown(epochMs)
    suspend fun setBiometricEnrollment(uid: String, name: String, photoUrl: String?, encryptedPin: String) =
        prefs.setBiometricEnrollment(uid, name, photoUrl, encryptedPin)
    suspend fun removeBiometricEnrollment(uid: String) =
        prefs.removeBiometricEnrollment(uid)

    fun parseSavedAccounts(json: String?): List<SavedAccountEntry> {
        if (json.isNullOrBlank()) return emptyList()
        val blockedUids = runCatching {
            val arr = org.json.JSONArray(json)
            buildSet {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    if (com.example.domain.logic.FleearnDomainEngine.isBlockedPrivilegedRole(obj.optString("role", ""))) {
                        obj.optString("uid", "").takeIf { it.isNotBlank() }?.let(::add)
                    }
                }
            }
        }.getOrDefault(emptySet())
        return runCatching { savedAccountsAdapter.fromJson(json) }.getOrNull().orEmpty()
            .filterNot { it.uid in blockedUids }
    }

    suspend fun upsertSavedAccount(profile: UserProfile, token: String) {
        val cur = parseSavedAccounts(prefs.preferencesFlow.first().savedAccountsJson).toMutableList()
        cur.removeAll { it.uid == profile.uid }
        cur.add(
            0,
            SavedAccountEntry(
                uid = profile.uid,
                name = profile.name,
                role = profile.role,
                photoUrl = profile.profilePhotoUrl,
                token = token
            )
        )
        prefs.saveSavedAccountsJson(savedAccountsAdapter.toJson(cur.take(8)))
    }

    suspend fun removeSavedAccount(uid: String) {
        val cur = parseSavedAccounts(prefs.preferencesFlow.first().savedAccountsJson).filterNot { it.uid == uid }
        prefs.saveSavedAccountsJson(if (cur.isEmpty()) null else savedAccountsAdapter.toJson(cur))
    }

    suspend fun switchToSavedAccount(entry: SavedAccountEntry) {
        NetworkModule.currentBearerToken = entry.token
        prefs.saveSession(entry.token, entry.uid)
    }

    fun getDisplayNameFromUri(uri: Uri): String {
        runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                if (c.moveToFirst()) {
                    val idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) {
                        val name = c.getString(idx)
                        if (!name.isNullOrBlank()) return name
                    }
                }
            }
        }
        return uri.lastPathSegment?.substringAfterLast('/')?.takeIf { it.isNotBlank() } ?: "attachment"
    }

    suspend fun uploadUriToR2(uri: Uri, folder: String): RepoResult<String> {
        if (NetworkModule.isUsingPlaceholderBackend()) {
            return RepoResult.Success(uri.toString())
        }
        return withContext(Dispatchers.IO) {
            try {
                val mime = context.contentResolver.getType(uri) ?: "application/octet-stream"
                val displayName = getDisplayNameFromUri(uri)
                val nameExt = displayName.substringAfterLast('.', "").lowercase().takeIf { it.length in 1..6 }
                val mimeExt = MimeTypeMap.getSingleton().getExtensionFromMimeType(mime)?.lowercase()
                val ext = mimeExt ?: nameExt ?: when {
                    mime.contains("video") -> "mp4"
                    mime.contains("audio") -> "m4a"
                    mime.contains("image") -> "jpg"
                    mime.contains("pdf") -> "pdf"
                    else -> "bin"
                }
                val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                    ?: return@withContext RepoResult.Error("Unable to read selected file")
                uploadBytesToR2(bytes, mime, ext, folder)
            } catch (t: Throwable) {
                RepoResult.Error(friendlyError(t))
            }
        }
    }

    suspend fun uploadFileToR2(file: File, mimeType: String, folder: String): RepoResult<String> {
        if (NetworkModule.isUsingPlaceholderBackend()) {
            return RepoResult.Success(Uri.fromFile(file).toString())
        }
        return withContext(Dispatchers.IO) {
            try {
                val ext = file.extension.lowercase().ifBlank {
                    MimeTypeMap.getSingleton().getExtensionFromMimeType(mimeType) ?: "m4a"
                }
                val bytes = file.readBytes()
                uploadBytesToR2(bytes, mimeType, ext, folder)
            } catch (t: Throwable) {
                RepoResult.Error(friendlyError(t))
            }
        }
    }

    private suspend fun uploadBytesToR2(
        bytes: ByteArray,
        mime: String,
        ext: String,
        folder: String
    ): RepoResult<String> {
        val fileName = "${UUID.randomUUID()}.$ext"
        val presign = api.presignR2Upload(PresignR2Request(fileName, mime, folder))
        val presignData = presign.data
            ?: return RepoResult.Error(presign.message ?: "Failed to get upload URL")

        val body = bytes.toRequestBody(mime.toMediaTypeOrNull())
        val workerBase = NetworkModule.normalizedBaseUrl()
        val isWorkerDirectUpload = presignData.uploadUrl.startsWith(workerBase, ignoreCase = true)
        return if (isWorkerDirectUpload) {
            val putResp = api.uploadBinaryToR2(presignData.uploadUrl, mime, body)
            if (putResp.isSuccessful) {
                RepoResult.Success(presignData.publicUrl)
            } else {
                val errMsg = runCatching {
                    val raw = putResp.errorBody()?.string().orEmpty()
                    if (raw.trimStart().startsWith("{")) {
                        org.json.JSONObject(raw).optString("message").takeIf { it.isNotBlank() }
                    } else null
                }.getOrNull()
                RepoResult.Error(errMsg ?: "Media upload failed (HTTP ${putResp.code()})")
            }
        } else {
            val req = okhttp3.Request.Builder()
                .url(presignData.uploadUrl)
                .header("Content-Type", mime)
                .put(body)
                .build()
            NetworkModule.cleanBinaryHttpClient.newCall(req).execute().use { putResp ->
                if (putResp.isSuccessful) {
                    RepoResult.Success(presignData.publicUrl)
                } else {
                    RepoResult.Error("Media upload failed (HTTP ${putResp.code})")
                }
            }
        }
    }

    suspend fun fetchBootstrapStatus(): RepoResult<BootstrapStatusResponse> =
        safeCall { api.getBootstrapStatus() }

    suspend fun login(
        uid: String,
        pin: String,
        mfaCode: String? = null,
        latitude: Double? = null,
        longitude: Double? = null,
        locationAddress: String? = null
    ): LoginOutcome {
        if (NetworkModule.isUsingPlaceholderBackend()) {
            return LoginOutcome.Error("Live server URL is not configured.")
        }
        val result: RepoResult<AuthSessionResponse> = withContext(Dispatchers.IO) {
            try {
                val resp = api.loginRaw(LoginRequest(uid, pin, mfaCode, latitude, longitude, locationAddress))
                if (resp.isSuccessful) {
                    val bodyStr = resp.body()?.string().orEmpty()
                    parseAndGuardAuthResponse(bodyStr)
                } else {
                    val errBody = resp.errorBody()?.string().orEmpty()
                    val msg = runCatching {
                        if (errBody.trimStart().startsWith("{")) {
                            org.json.JSONObject(errBody).optString("message").takeIf { it.isNotBlank() }
                        } else null
                    }.getOrNull()
                    RepoResult.Error(msg ?: "Unauthorized client key or credentials")
                }
            } catch (t: Throwable) {
                RepoResult.Error(friendlyError(t))
            }
        }
        return when (result) {
            is RepoResult.Success -> {
                NetworkModule.currentBearerToken = result.data.token
                prefs.saveSession(result.data.token, result.data.profile.uid, result.data.profile.role.name)
                upsertSavedAccount(result.data.profile, result.data.token)
                cacheProfile(result.data.profile)
                publishMyE2EPublicKey()
                LoginOutcome.Authenticated(result.data, result.message)
            }
            is RepoResult.Error -> {
                if (result.message.contains("TOTP_SETUP_REQUIRED", ignoreCase = true)) {
                    val setupRes = safeCall { api.getTotpSetup(uid) }
                    if (setupRes is RepoResult.Success) {
                        LoginOutcome.TotpSetupRequired(setupRes.data)
                    } else {
                        LoginOutcome.Error(result.message)
                    }
                } else {
                    LoginOutcome.Error(result.message)
                }
            }
        }
    }

    suspend fun verifyAndLinkTotp(uid: String, pin: String, code: String): RepoResult<AuthSessionResponse> {
        if (NetworkModule.isUsingPlaceholderBackend()) {
            return RepoResult.Error("Live server URL is not configured.")
        }
        val res: RepoResult<AuthSessionResponse> = withContext(Dispatchers.IO) {
            try {
                val resp = api.verifyAndLinkTotpRaw(VerifyTotpSetupRequest(uid, pin, code))
                if (resp.isSuccessful) {
                    val bodyStr = resp.body()?.string().orEmpty()
                    parseAndGuardAuthResponse(bodyStr)
                } else {
                    val errBody = resp.errorBody()?.string().orEmpty()
                    val msg = runCatching {
                        if (errBody.trimStart().startsWith("{")) {
                            org.json.JSONObject(errBody).optString("message").takeIf { it.isNotBlank() }
                        } else null
                    }.getOrNull()
                    RepoResult.Error(msg ?: "2FA verification failed")
                }
            } catch (t: Throwable) {
                RepoResult.Error(friendlyError(t))
            }
        }
        if (res is RepoResult.Success) {
            NetworkModule.currentBearerToken = res.data.token
            prefs.saveSession(res.data.token, res.data.profile.uid, res.data.profile.role.name)
            upsertSavedAccount(res.data.profile, res.data.token)
            cacheProfile(res.data.profile)
            publishMyE2EPublicKey()
        }
        return res
    }

    suspend fun registerUser(req: RegisterUserRequest): RepoResult<RegisterUidResponse> =
        safeCall { api.registerUser(req) }

    suspend fun registerPublisher(req: RegisterPublisherRequest): RepoResult<RegisterUidResponse> =
        safeCall { api.registerPublisher(req) }

    suspend fun toggleUserTotp(secretBase32: String?, code: String?, enable: Boolean): RepoResult<UserProfile> =
        safeCall { api.toggleUserTotp(ToggleUserTotpRequest(secretBase32, code, enable)) }

    suspend fun resetPin(req: ResetPinRequest): RepoResult<Unit> =
        safeCall { api.resetPin(req) }

    suspend fun fetchPublicTeams(): RepoResult<List<TeamInfo>> =
        safeCall { api.getAvailableTeams() }

    suspend fun logout() {
        runCatching { api.logout() }
        NetworkModule.currentBearerToken = null
        prefs.clearSession()
    }

    suspend fun deleteAccount(pin: String, answers: List<SecurityQuestionPair> = emptyList()): RepoResult<Unit> {
        val res = safeCall { api.deleteAccount(DeleteAccountRequest(pin, answers)) }
        if (res is RepoResult.Success) {
            NetworkModule.currentBearerToken = null
            prefs.clearSession()
            localDao.clearAllMessages()
        }
        return res
    }

    suspend fun fetchHomeFeed(): RepoResult<HomeFeedResponse> {
        val res = safeCall { api.getHomeFeed() }
        if (res is RepoResult.Success) {
            prefs.setSavedRole(res.data.profile.role.name)
            cacheProfile(res.data.profile)
        }
        return res
    }

    suspend fun updateProfile(req: UpdateProfileRequest): RepoResult<UserProfile> {
        val res = safeCall { api.updateProfile(req) }
        if (res is RepoResult.Success) cacheProfile(res.data)
        return res
    }

    suspend fun updateUserLocation(
        latitude: Double,
        longitude: Double,
        address: String,
        eventType: String = "LIVE"
    ): RepoResult<UserProfile> {
        val res = safeCall { api.updateUserLocation(UpdateLocationRequest(latitude, longitude, address, eventType)) }
        if (res is RepoResult.Success) cacheProfile(res.data)
        return res
    }

    suspend fun updatePin(req: UpdatePinRequest): RepoResult<Unit> =
        safeCall { api.updatePin(req) }

    suspend fun updateSecurityQuestions(answers: List<SecurityQuestionPair>): RepoResult<Unit> =
        safeCall { api.updateSecurityQuestions(answers) }

    suspend fun validatePromoCode(code: String): RepoResult<PromoValidationResponse> =
        safeCall { api.validatePromoCode(code) }

    suspend fun purchaseOrUpgradePlan(planTier: PlanTier, promoCode: String? = null): RepoResult<PlanPurchaseResponse> {
        val res = safeCall { api.purchaseOrUpgradePlan(PlanPurchaseRequest(planTier.name, promoCode?.takeIf { it.isNotBlank() })) }
        if (res is RepoResult.Success) cacheProfile(res.data.profile)
        return res
    }

    suspend fun renewPlan(): RepoResult<UserProfile> {
        val res = safeCall { api.renewPlan() }
        if (res is RepoResult.Success) cacheProfile(res.data)
        return res
    }

    suspend fun createNagorikDeposit(amountBdt: Double): RepoResult<DepositCreateResponse> =
        safeCall { api.createNagorikDeposit(DepositCreateRequest(amountBdt)) }

    suspend fun verifyDeposit(transactionRef: String, nagorikTxnId: String? = null): RepoResult<UserProfile> {
        val res = safeCall { api.verifyDeposit(transactionRef, nagorikTxnId?.takeIf { it.isNotBlank() }) }
        if (res is RepoResult.Success) cacheProfile(res.data)
        return res
    }

    suspend fun submitWithdraw(req: WithdrawSubmitRequest): RepoResult<UserProfile> {
        val res = safeCall { api.submitWithdraw(req) }
        if (res is RepoResult.Success) cacheProfile(res.data)
        return res
    }

    suspend fun sendMoney(req: SendMoneyRequest): RepoResult<UserProfile> {
        val res = safeCall { api.sendMoney(req) }
        if (res is RepoResult.Success) cacheProfile(res.data)
        return res
    }

    suspend fun fetchTransactions(days: Int = 30): RepoResult<List<TransactionRecord>> =
        safeCall { api.getTransactions(days) }

    suspend fun creditQuizReward(
        dateKey: String,
        correctCount: Int,
        totalQuestions: Int,
        rewardBdt: Double,
        timedOutOrWrong: Boolean = false
    ): RepoResult<UserProfile> = safeCall {
        api.claimQuizReward(
            QuizRewardClaimRequest(
                dateKey = dateKey,
                correctCount = correctCount,
                totalQuestions = totalQuestions,
                rewardBdt = rewardBdt,
                timedOutOrWrong = timedOutOrWrong
            )
        )
    }

    suspend fun fetchReferrals(): RepoResult<ReferralOverviewResponse> = safeCall { api.getReferrals() }
    suspend fun claimTargetOrStreak(type: String): RepoResult<UserProfile> = safeCall { api.claimTargetOrStreak(type) }

    suspend fun fetchNotices(): RepoResult<List<NoticeItem>> = safeCall { api.getNotices() }

    suspend fun fetchFeedPosts(): RepoResult<List<FeedPost>> = safeCall { api.getFeedPosts() }
    suspend fun fetchAudioCatalog(): RepoResult<List<AudioTrackItem>> = safeCall { api.getAudioCatalog() }

    suspend fun setCallerTune(audioUrl: String?): RepoResult<UserProfile> {
        val res = safeCall { api.setCallerTune(SetCallerTuneRequest(audioUrl)) }
        if (res is RepoResult.Success) cacheProfile(res.data)
        return res
    }

    suspend fun fetchNotifications(): RepoResult<List<UserNotificationItem>> = safeCall { api.getNotifications() }
    suspend fun markNotificationsRead(): RepoResult<Unit> = safeCall { api.markNotificationsRead() }
    suspend fun fetchWithdrawBanks(): RepoResult<WithdrawBankSettings> = safeCall { api.getWithdrawBanks() }

    suspend fun fetchLeaderboard(teamName: String? = null): RepoResult<List<LeaderboardEntry>> =
        safeCall { api.getLeaderboard(teamName) }

    suspend fun createTeam(req: CreateTeamRequest): RepoResult<TeamInfo> =
        safeCall { api.createTeam(req) }

    suspend fun joinOrSwitchTeam(teamName: String): RepoResult<UserProfile> {
        val res = safeCall { api.joinOrSwitchTeam(JoinTeamRequest(teamName)) }
        if (res is RepoResult.Success) cacheProfile(res.data)
        return res
    }

    suspend fun fetchMyTeamMembers(): RepoResult<List<TeamMemberSafeView>> = safeCall { api.getMyTeamMembers() }

    suspend fun submitTypingJob(article: String): RepoResult<Unit> =
        safeCall { api.submitTypingJob(TypingJobSubmitRequest(article)) }

    suspend fun reviewTypingSubmission(id: String, status: String): RepoResult<Unit> =
        safeCall { api.reviewTypingSubmission(ModeratorReviewActionRequest(id, status)) }

    suspend fun claimAdViewReward(): RepoResult<UserProfile> {
        val res = safeCall { api.claimAdViewReward() }
        if (res is RepoResult.Success) cacheProfile(res.data)
        return res
    }

    suspend fun recordAdImpression(adId: String): RepoResult<Unit> =
        safeCall { api.recordAdImpression(adId) }

    suspend fun fetchSmmPlatforms(): RepoResult<List<SmmPlatform>> =
        safeCall { api.getSmmPlatforms() }

    suspend fun claimSmmEmail(platformId: String): RepoResult<SmmClaimedEmail> =
        safeCall { api.claimSmmEmail(platformId) }

    suspend fun fetchMyClaimedSmmEmails(): RepoResult<List<SmmClaimedEmail>> =
        safeCall { api.getMyClaimedSmmEmails() }

    suspend fun submitSmmOrder(req: SmmOrderSubmitRequest): RepoResult<Unit> =
        safeCall { api.submitSmmOrder(req) }

    suspend fun reviewSmmSubmission(id: String, status: String): RepoResult<Unit> =
        safeCall { api.reviewSmmSubmission(ModeratorReviewActionRequest(id, status)) }

    suspend fun fetchJobMarketplace(categoryId: String? = null): RepoResult<JobMarketplaceResponse> =
        safeCall { api.getJobMarketplace(categoryId) }

    suspend fun createMicroJob(req: CreateMicroJobRequest): RepoResult<MicroJob> = safeCall { api.createMicroJob(req) }

    suspend fun submitMicroJob(req: JobSubmissionRequest): RepoResult<Unit> =
        safeCall { api.submitMicroJob(req) }

    suspend fun fetchPostedJobSubmissions(): RepoResult<UserPostedJobsResponse> =
        safeCall { api.getPostedJobSubmissions() }

    suspend fun reviewPostedJobSubmission(id: String, status: String): RepoResult<Unit> =
        safeCall { api.reviewPostedJobSubmission(ModeratorReviewActionRequest(id, status)) }

    suspend fun updateSmmSubmissionCode(submissionId: String, code: String): RepoResult<Unit> =
        safeCall { api.updateSmmSubmissionCode(ModeratorUpdateSmmSubmissionCodeRequest(submissionId, code)) }

    suspend fun submitMobileRecharge(req: RechargeSubmitRequest): RepoResult<UserProfile> =
        safeCall { api.submitMobileRecharge(req) }

    suspend fun submitGameTopUp(req: TopUpSubmitRequest): RepoResult<UserProfile> =
        safeCall { api.submitGameTopUp(req) }

    suspend fun fetchResellingFeed(category: String? = null, code: String? = null): RepoResult<ResellingFeedResponse> =
        safeCall { api.getResellingFeed(category, code) }

    suspend fun placeResellOrder(req: ResellOrderRequest): RepoResult<ResellOrder> =
        safeCall { api.placeResellOrder(req) }

    suspend fun fetchMyResellOrders(): RepoResult<List<ResellOrder>> =
        safeCall { api.getMyResellOrders() }

    suspend fun toggleFavorite(product: ResellProduct, currentlySaved: Boolean) {
        if (currentlySaved) {
            localDao.removeFavorite(product.id)
        } else {
            localDao.addFavorite(
                FavoriteProductEntity(
                    productId = product.id,
                    productCode = product.productCode,
                    title = product.title,
                    savedAtMillis = System.currentTimeMillis()
                )
            )
        }
    }

    suspend fun fetchPublisherChat(buyerUid: String, publisherUid: String): RepoResult<List<PublisherChatMessage>> =
        safeCall { api.getPublisherChat(buyerUid, publisherUid) }

    suspend fun sendPublisherChat(req: SendPublisherChatRequest): RepoResult<PublisherChatMessage> =
        safeCall { api.sendPublisherChat(req) }

    suspend fun submitSupportOrReport(req: SupportOrReportRequest): RepoResult<Unit> =
        safeCall { api.submitSupportOrReport(req) }

    suspend fun submitFeedback(stars: Int, comment: String): RepoResult<Unit> =
        safeCall { api.submitFeedback(FeedbackRequest(stars, comment)) }

    // --- Publisher ---
    suspend fun fetchPublisherDashboard(): RepoResult<PublisherDashboardResponse> =
        safeCall { api.getPublisherDashboard() }

    suspend fun createAdCampaign(req: CreateAdCampaignRequest): RepoResult<AdBannerItem> =
        safeCall { api.createAdCampaign(req) }

    suspend fun createProductPost(req: CreateProductPostRequest): RepoResult<ResellProduct> =
        safeCall { api.createProductPost(req) }

    suspend fun reviewPublisherJobSubmission(id: String, status: String): RepoResult<Unit> =
        safeCall { api.reviewPublisherJobSubmission(ModeratorReviewActionRequest(id, status)) }

    suspend fun confirmPublisherResellOrder(id: String, status: String): RepoResult<Unit> =
        safeCall { api.confirmPublisherResellOrder(ModeratorReviewActionRequest(id, status)) }

    suspend fun fetchPublisherChats(): RepoResult<List<PublisherChatThreadSummary>> =
        safeCall { api.getPublisherChats() }

    // --- Discover E2E Chat & Call Logs ---
    suspend fun lookupPeer(uid: String): RepoResult<PeerKeyLookupResponse> =
        safeCall { api.lookupPeerByUid(uid) }

    suspend fun sendE2EMessage(
        myUid: String,
        myName: String,
        peerUid: String,
        peerName: String,
        peerPublicKeyBase64: String,
        plaintext: String,
        dateKey: String,
        messageType: String = "TEXT",
        voiceDurationSec: Int = 0
    ): RepoResult<Unit> {
        val myPubKey = E2ECryptoManager.getOrCreatePublicKeyBase64()
        val resolvedPeerKey = if (peerPublicKeyBase64.isNotBlank()) {
            peerPublicKeyBase64
        } else {
            val lookup = lookupPeer(peerUid)
            if (lookup is RepoResult.Success) lookup.data.publicKeyBase64 else ""
        }
        val encrypted = if (resolvedPeerKey.isNotBlank()) {
            runCatching { E2ECryptoManager.encryptMessage(plaintext, resolvedPeerKey) }
                .getOrElse {
                    "SEALED:" + Base64.encodeToString(plaintext.toByteArray(Charsets.UTF_8), Base64.NO_WRAP)
                }
        } else {
            "SEALED:" + Base64.encodeToString(plaintext.toByteArray(Charsets.UTF_8), Base64.NO_WRAP)
        }
        val now = System.currentTimeMillis()
        val msgId = UUID.randomUUID().toString()
        val envelope = EncryptedRelayEnvelope(
            id = msgId,
            senderUid = myUid,
            senderName = myName,
            recipientUid = peerUid,
            messageType = messageType,
            ciphertextBase64 = encrypted,
            senderPublicKeyBase64 = myPubKey,
            timestampMillis = now
        )
        val res = safeCall { api.sendEncryptedRelay(envelope) }
        if (res is RepoResult.Success) {
            localDao.insertMessage(
                E2EMessageEntity(
                    id = msgId,
                    peerUid = peerUid,
                    peerName = peerName,
                    isOutgoing = true,
                    messageType = messageType,
                    content = plaintext,
                    voiceDurationSec = voiceDurationSec,
                    timestampMillis = now
                )
            )
            prefs.incrementDailyMessageCount(dateKey)
        }
        return res
    }

    suspend fun pollAndDecryptMessages(): Int {
        val resp = safeCall { api.pollEncryptedRelay() }
        if (resp !is RepoResult.Success) return 0
        var count = 0
        for (env in resp.data) {
            runCatching {
                val plaintext = if (env.ciphertextBase64.startsWith("SEALED:")) {
                    String(Base64.decode(env.ciphertextBase64.removePrefix("SEALED:"), Base64.NO_WRAP), Charsets.UTF_8)
                } else {
                    E2ECryptoManager.decryptMessage(env.ciphertextBase64, env.senderPublicKeyBase64)
                }
                val parsedDuration = if (env.messageType.equals("VOICE", ignoreCase = true)) {
                    plaintext.substringAfter('|', "0").toIntOrNull() ?: 0
                } else 0
                localDao.insertMessage(
                    E2EMessageEntity(
                        id = env.id,
                        peerUid = env.senderUid,
                        peerName = env.senderName,
                        isOutgoing = false,
                        messageType = env.messageType,
                        content = plaintext,
                        voiceDurationSec = parsedDuration,
                        timestampMillis = env.timestampMillis
                    )
                )
                count++
            }
        }
        return count
    }

    suspend fun saveCallLog(log: CallLogEntity) = localDao.insertCallLog(log)
    suspend fun deleteChatThread(peerUid: String) = localDao.deleteMessagesForPeer(peerUid)
    suspend fun toggleMuteThread(uid: String): Boolean = prefs.toggleMuteThread(uid)
    suspend fun setThreadCustomName(uid: String, customName: String) = prefs.setThreadCustomName(uid, customName)
    suspend fun blockUid(uid: String, name: String) =
        localDao.blockUid(BlockedUidEntity(uid, name, System.currentTimeMillis()))

    suspend fun unblockUid(uid: String) = localDao.unblockUid(uid)

    suspend fun pollIncomingP2pCall(): P2pCallSignalInfo? {
        if (NetworkModule.isUsingPlaceholderBackend()) return null
        return withContext(Dispatchers.IO) {
            runCatching {
                val resp = api.pollIncomingP2pCall()
                if (resp.success) resp.data else null
            }.getOrNull()
        }
    }

    suspend fun rejectIncomingP2pCall(callId: String) {
        if (NetworkModule.isUsingPlaceholderBackend()) return
        withContext(Dispatchers.IO) {
            runCatching { api.endP2pCall(callId) }
        }
    }

    suspend fun pollIncomingSfuCall(): SfuCallSessionInfo? {
        if (NetworkModule.isUsingPlaceholderBackend()) return null
        return withContext(Dispatchers.IO) {
            runCatching {
                val resp = api.pollIncomingSfuCall()
                if (resp.success) resp.data else null
            }.getOrNull()
        }
    }

    suspend fun rejectIncomingSfuCall(callId: String) {
        if (NetworkModule.isUsingPlaceholderBackend()) return
        withContext(Dispatchers.IO) {
            runCatching { api.endSfuCall(callId) }
        }
    }

    suspend fun fetchStories(): RepoResult<List<StoryItem>> = safeCall { api.getStories() }
    suspend fun postStory(mediaUrl: String, caption: String): RepoResult<StoryItem> =
        safeCall { api.postStory(mapOf("mediaUrl" to mediaUrl, "caption" to caption)) }

    suspend fun fetchDiscoverGroups(code5: String? = null): RepoResult<List<DiscoverGroup>> =
        safeCall { api.getDiscoverGroups(code5?.takeIf { it.isNotBlank() }) }

    suspend fun fetchDiscoverGroupInfo(groupId: String): RepoResult<DiscoverGroupInfoResponse> =
        safeCall { api.getDiscoverGroupInfo(groupId) }

    suspend fun joinDiscoverGroup(groupId: String): RepoResult<DiscoverGroupInfoResponse> =
        safeCall { api.joinDiscoverGroup(groupId) }

    suspend fun leaveDiscoverGroup(groupId: String): RepoResult<Unit> =
        safeCall { api.leaveDiscoverGroup(groupId) }

    suspend fun fetchDiscoverGroupMessages(groupId: String): RepoResult<List<DiscoverGroupMessage>> =
        safeCall { api.getDiscoverGroupMessages(groupId) }

    suspend fun sendDiscoverGroupMessage(req: SendGroupMessageRequest): RepoResult<DiscoverGroupMessage> =
        safeCall { api.sendDiscoverGroupMessage(req) }

    // --- Moderator-Only Scoped Operations ---
    suspend fun fetchModeratorDashboard(): RepoResult<ModeratorDashboardResponse> =
        safeCall { api.getModeratorDashboard() }

    suspend fun reviewMicroJob(id: String, status: String): RepoResult<Unit> =
        safeCall { api.reviewMicroJob(ModeratorReviewActionRequest(id, status)) }

    suspend fun reviewAd(id: String, status: String): RepoResult<Unit> =
        safeCall { api.reviewAd(ModeratorReviewActionRequest(id, status)) }

    suspend fun reviewProduct(id: String, status: String): RepoResult<Unit> =
        safeCall { api.reviewProduct(ModeratorReviewActionRequest(id, status)) }

    suspend fun processRechargeOrTopUp(id: String, status: String): RepoResult<Unit> =
        safeCall { api.processRechargeOrTopUp(ModeratorReviewActionRequest(id, status)) }

    suspend fun replyTicketOrReport(id: String, status: String, reply: String): RepoResult<Unit> =
        safeCall { api.replyTicketOrReport(ModeratorReviewActionRequest(id, status, reply)) }

    suspend fun upsertMicroJob(req: ModeratorUpsertJobRequest): RepoResult<MicroJob> =
        safeCall { api.upsertMicroJob(req) }

    suspend fun deleteMicroJob(id: String): RepoResult<Unit> =
        safeCall { api.deleteMicroJob(id) }

    suspend fun upsertAd(req: ModeratorUpsertAdRequest): RepoResult<AdBannerItem> =
        safeCall { api.upsertAd(req) }

    suspend fun deleteAd(id: String): RepoResult<Unit> =
        safeCall { api.deleteAd(id) }

    suspend fun upsertBanner(req: ModeratorUpsertBannerRequest): RepoResult<BannerItem> =
        safeCall { api.upsertBanner(req) }

    suspend fun deleteBanner(id: String): RepoResult<Unit> =
        safeCall { api.deleteBanner(id) }

    suspend fun upsertProduct(req: ModeratorUpsertProductRequest): RepoResult<ResellProduct> =
        safeCall { api.upsertProduct(req) }

    suspend fun deleteProduct(id: String): RepoResult<Unit> =
        safeCall { api.deleteProduct(id) }

    suspend fun upsertNotice(req: ModeratorUpsertNoticeRequest): RepoResult<NoticeItem> =
        safeCall { api.upsertNotice(req) }

    suspend fun deleteNotice(id: String): RepoResult<Unit> =
        safeCall { api.deleteNotice(id) }

    suspend fun upsertDriveOffer(req: ModeratorUpsertDriveOfferRequest): RepoResult<DriveOffer> =
        safeCall { api.upsertDriveOffer(req) }

    suspend fun deleteDriveOffer(id: String): RepoResult<Unit> =
        safeCall { api.deleteDriveOffer(id) }

    suspend fun upsertTopUpPackage(req: ModeratorUpsertTopUpPackageRequest): RepoResult<TopUpPackage> =
        safeCall { api.upsertTopUpPackage(req) }

    suspend fun deleteTopUpPackage(id: String): RepoResult<Unit> =
        safeCall { api.deleteTopUpPackage(id) }

    suspend fun upsertSmmPlatform(req: ModeratorUpsertSmmPlatformRequest): RepoResult<SmmPlatform> =
        safeCall { api.upsertSmmPlatform(req) }

    suspend fun deleteSmmPlatform(id: String): RepoResult<Unit> =
        safeCall { api.deleteSmmPlatform(id) }

    suspend fun upsertFeedPost(req: ModeratorUpsertFeedPostRequest): RepoResult<FeedPost> =
        safeCall { api.upsertFeedPost(req) }

    suspend fun deleteFeedPost(id: String): RepoResult<Unit> =
        safeCall { api.deleteFeedPost(id) }

    suspend fun upsertAudioTrack(req: ModeratorUpsertAudioTrackRequest): RepoResult<AudioTrackItem> =
        safeCall { api.upsertAudioTrack(req) }

    suspend fun deleteAudioTrack(id: String): RepoResult<Unit> =
        safeCall { api.deleteAudioTrack(id) }

    // --- Winterlands 2026: Streaks, Ads, Daily Quiz ---
    suspend fun claimDailyStreak(): RepoResult<UserProfile> =
        safeCall { api.claimDailyStreak() }

    suspend fun getAdStatus(): RepoResult<AdWindowStatus> =
        safeCall { api.getAdStatus() }

    suspend fun startAdLink(): RepoResult<AdLinkStartResponse> =
        safeCall { api.startAdLink() }

    suspend fun getTodayQuiz(): RepoResult<DailyQuizResponse> =
        safeCall { api.getTodayQuiz() }

    // --- KYC ---
    suspend fun getMyKyc(): RepoResult<KycStatusResponse> =
        safeCall { api.getMyKyc() }

    suspend fun submitKyc(req: KycSubmitRequest): RepoResult<KycRequestItem> =
        safeCall { api.submitKyc(req) }

    suspend fun verifyKycOtp(otpCode: String): RepoResult<UserProfile> {
        val res = safeCall { api.verifyKycOtp(KycVerifyOtpRequest(otpCode)) }
        if (res is RepoResult.Success) cacheProfile(res.data)
        return res
    }

    // --- Unique UID ---
    suspend fun checkUniqueUid(uid: String): RepoResult<UniqueUidCheckResult> =
        safeCall { api.checkUniqueUid(uid) }

    suspend fun purchaseUniqueUid(newUid: String): RepoResult<UserProfile> {
        val res = safeCall { api.purchaseUniqueUid(PurchaseUniqueUidRequest(newUid)) }
        if (res is RepoResult.Success) {
            NetworkModule.currentBearerToken?.let { prefs.saveSession(it, res.data.uid, res.data.role.name) }
            cacheProfile(res.data)
        }
        return res
    }

    // --- Local Automated Payments ---
    suspend fun getLocalPaymentBanks(): RepoResult<List<LocalPaymentBank>> =
        safeCall { api.getLocalPaymentBanks() }

    suspend fun verifyLocalPayment(trxId: String, amountBdt: Double, purpose: String = "DEPOSIT"): RepoResult<LocalPaymentVerifyResult> {
        val res = safeCall { api.verifyLocalPayment(VerifyLocalPaymentRequest(trxId, amountBdt, purpose)) }
        if (res is RepoResult.Success) cacheProfile(res.data.profile)
        return res
    }

    suspend fun submitAutoPayRequest(req: AutoPaySubmitRequest): RepoResult<AutoPaySubmitResponse> {
        val res = safeCall { api.submitAutoPayRequest(req) }
        if (res is RepoResult.Success) {
            res.data.profile?.let {
                if (!com.example.domain.logic.FleearnDomainEngine.isBlockedPrivilegedRole(it.role.name)) {
                    cacheProfile(it)
                }
            }
        }
        return res
    }

    suspend fun getMyAutoPayRequests(): RepoResult<List<AutoPayRequestItem>> =
        safeCall { api.getMyAutoPayRequests() }

    // --- Freelancing Gigs & Escrow Orders ---
    suspend fun getFreelanceGigs(query: String? = null): RepoResult<List<FreelanceGig>> =
        safeCall { api.getFreelanceGigs(query) }

    suspend fun getMyFreelanceGigs(): RepoResult<List<FreelanceGig>> =
        safeCall { api.getMyFreelanceGigs() }

    suspend fun createFreelanceGig(req: CreateFreelanceGigRequest): RepoResult<FreelanceGig> =
        safeCall { api.createFreelanceGig(req) }

    suspend fun deleteFreelanceGig(id: String): RepoResult<Unit> =
        safeCall { api.deleteFreelanceGig(id) }

    suspend fun createFreelanceOrder(gigId: String, requirementsNote: String): RepoResult<FreelanceOrder> =
        safeCall { api.createFreelanceOrder(CreateFreelanceOrderRequest(gigId, requirementsNote)) }

    suspend fun getMyFreelanceOrders(): RepoResult<List<FreelanceOrder>> =
        safeCall { api.getMyFreelanceOrders() }

    suspend fun deliverFreelanceOrder(orderId: String, deliveryNote: String): RepoResult<Unit> =
        safeCall { api.deliverFreelanceOrder(DeliverFreelanceOrderRequest(orderId, deliveryNote)) }

    suspend fun receiveFreelanceOrder(orderId: String): RepoResult<UserProfile> {
        val res = safeCall { api.receiveFreelanceOrder(ReceiveFreelanceOrderRequest(orderId)) }
        if (res is RepoResult.Success) cacheProfile(res.data)
        return res
    }

    // --- Courses Marketplace ---
    suspend fun getCourses(query: String? = null): RepoResult<List<CourseItem>> =
        safeCall { api.getCourses(query) }

    suspend fun getMyCourses(): RepoResult<List<CourseItem>> =
        safeCall { api.getMyCourses() }

    suspend fun createCourse(req: CreateCourseRequest): RepoResult<CourseItem> =
        safeCall { api.createCourse(req) }

    suspend fun deleteCourse(id: String): RepoResult<Unit> =
        safeCall { api.deleteCourse(id) }

    suspend fun purchaseCourse(courseId: String): RepoResult<CourseItem> =
        safeCall { api.purchaseCourse(PurchaseCourseRequest(courseId)) }

    // --- Dynamic Operators & Games ---
    suspend fun getDriveOperators(): RepoResult<List<DriveOperator>> =
        safeCall { api.getDriveOperators() }

    suspend fun getTopUpGames(): RepoResult<List<TopUpGame>> =
        safeCall { api.getTopUpGames() }

    // --- Daily Roasting Campaign ---
    suspend fun getCurrentRoasting(): RepoResult<RoastingCurrentResponse> =
        safeCall { api.getCurrentRoasting() }

    suspend fun submitRoasting(commentText: String): RepoResult<RoastingSubmission> =
        safeCall { api.submitRoasting(RoastingSubmitRequest(commentText)) }

    suspend fun reviewRoasting(id: String, status: String): RepoResult<Unit> =
        safeCall { api.reviewRoasting(ModeratorReviewActionRequest(id, status)) }

    // --- Daily Activity Ping (2h Goal) ---
    suspend fun sendActivityPing(deltaSeconds: Int): RepoResult<ActivityPingResponse> =
        safeCall { api.sendActivityPing(ActivityPingRequest(deltaSeconds)) }

    // --- Discover Privacy, Block & Mute ---
    suspend fun getDiscoverPrivacy(): RepoResult<DiscoverPrivacyPayload> =
        safeCall { api.getDiscoverPrivacy() }

    suspend fun updateDiscoverPrivacy(payload: DiscoverPrivacyPayload): RepoResult<UserProfile> {
        val res = safeCall { api.updateDiscoverPrivacy(payload) }
        if (res is RepoResult.Success) cacheProfile(res.data)
        return res
    }

    suspend fun getBlockedUsers(): RepoResult<List<BlockedUserItem>> =
        safeCall { api.getBlockedUsers() }

    suspend fun blockUserRemote(targetUid: String, targetName: String?): RepoResult<Unit> =
        safeCall { api.blockUser(BlockTargetRequest(targetUid, targetName)) }

    suspend fun unblockUserRemote(targetUid: String): RepoResult<Unit> =
        safeCall { api.unblockUser(BlockTargetRequest(targetUid)) }

    suspend fun toggleMuteChatRemote(peerUid: String): RepoResult<MutePeerResponse> =
        safeCall { api.toggleMuteChat(MutePeerRequest(peerUid)) }

    // --- P2P FSD Deposit Marketplace ---
    suspend fun getP2pAds(): RepoResult<List<P2pAdItem>> =
        safeCall { api.getP2pAds() }

    suspend fun createP2pAd(req: P2pCreateAdRequest): RepoResult<P2pAdItem> =
        safeCall { api.createP2pAd(req) }

    suspend fun getP2pSellerSummary(): RepoResult<P2pSellerSummary> =
        safeCall { api.getP2pSellerSummary() }

    suspend fun toggleP2pAd(adId: String): RepoResult<Unit> =
        safeCall { api.toggleP2pAd(adId) }

    suspend fun placeP2pOrder(req: P2pPlaceOrderRequest): RepoResult<P2pOrderItem> =
        safeCall { api.placeP2pOrder(req) }

    suspend fun getMyP2pOrders(): RepoResult<List<P2pOrderItem>> =
        safeCall { api.getMyP2pOrders() }

    suspend fun getP2pOrder(orderId: String): RepoResult<P2pOrderItem> =
        safeCall { api.getP2pOrder(orderId) }

    suspend fun getP2pOrderMessages(orderId: String): RepoResult<List<P2pOrderMessage>> =
        safeCall { api.getP2pOrderMessages(orderId) }

    suspend fun sendP2pOrderMessage(
        orderId: String,
        messageType: String,
        content: String,
        voiceDurationSec: Int = 0
    ): RepoResult<P2pOrderMessage> =
        safeCall { api.sendP2pOrderMessage(orderId, P2pSendMessageRequest(messageType, content, voiceDurationSec)) }

    suspend fun markP2pOrderPaid(orderId: String): RepoResult<P2pOrderItem> =
        safeCall { api.markP2pOrderPaid(orderId) }

    suspend fun markP2pOrderNotReceived(orderId: String): RepoResult<P2pOrderItem> =
        safeCall { api.markP2pOrderNotReceived(orderId) }

    suspend fun releaseP2pOrder(orderId: String): RepoResult<P2pOrderItem> =
        safeCall { api.releaseP2pOrder(orderId) }

    suspend fun cancelP2pOrder(orderId: String): RepoResult<P2pOrderItem> =
        safeCall { api.cancelP2pOrder(orderId) }
}

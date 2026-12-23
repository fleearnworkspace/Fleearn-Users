package com.example.ui.viewmodel

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.BuildConfig
import com.example.core.audio.AudioPlayerManager
import com.example.core.crypto.E2ECryptoManager
import com.example.core.launcher.AppIconSwitcher
import com.example.core.localization.AppCurrency
import com.example.core.localization.AppLanguage
import com.example.core.localization.stringsForLanguage
import com.example.core.network.NetworkConnectivityObserver
import com.example.core.rtc.CloudflareSfuManager
import com.example.core.security.BiometricAuthManager
import com.example.data.local.*
import com.example.data.remote.*
import com.example.data.repository.FleearnRepository
import com.example.data.repository.LoginOutcome
import com.example.data.repository.RepoResult
import com.example.domain.logic.ModeratorPermission
import com.example.domain.logic.DailyQuizState
import com.example.domain.logic.FleearnDomainEngine
import com.example.domain.logic.QuizBank
import com.example.domain.logic.QuizQuestion
import com.example.domain.model.*
import com.example.ui.theme.AppFontOption
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private fun todayDateKey(): String = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

data class PendingTotpLoginState(
    val setup: TotpSetupPayload,
    val pin: String
)

data class PendingPublisherLocationLoginState(
    val uid: String,
    val pin: String? = null,
    val mfaCode: String? = null,
    val isBiometric: Boolean = false
)

sealed interface ServerConnectionState {
    data object Checking : ServerConnectionState
    data class LiveReady(
        val d1Ready: Boolean,
        val r2Ready: Boolean
    ) : ServerConnectionState
    data class SetupIncomplete(val reason: String) : ServerConnectionState
}

data class FleearnUiState(
    val isLoading: Boolean = false,
    val statusBanner: String? = null,
    val errorBanner: String? = null,
    val serverConnection: ServerConnectionState = ServerConnectionState.Checking,
    val preferences: UserAppPreferences = UserAppPreferences(),
    val currentUser: UserProfile? = null,
    val homeBanners: List<BannerItem> = emptyList(),
    val targetProgress: TargetProgress = TargetProgress(),
    val companyConfig: CompanyConfig = CompanyConfig(),
    val ratesConfig: PlatformRatesConfig = PlatformRatesConfig(),
    val availableTeams: List<TeamInfo> = emptyList(),
    val transactions: List<TransactionRecord> = emptyList(),
    val notices: List<NoticeItem> = emptyList(),
    val leaderboard: List<LeaderboardEntry> = emptyList(),
    val referrals: ReferralOverviewResponse? = null,
    val myTeamMembers: List<TeamMemberSafeView> = emptyList(),
    val smmPlatforms: List<SmmPlatform> = emptyList(),
    val jobMarketplace: JobMarketplaceResponse? = null,
    val resellingFeed: ResellingFeedResponse? = null,
    val myResellOrders: List<ResellOrder> = emptyList(),
    val publisherDashboard: PublisherDashboardResponse? = null,
    val moderatorDashboard: ModeratorDashboardResponse? = null,
    val stories: List<StoryItem> = emptyList(),
    val activeNagorikCheckout: DepositCreateResponse? = null,
    val activePeerLookup: PeerKeyLookupResponse? = null,
    val generatedUidResult: String? = null,
    val pendingTotpSetup: PendingTotpLoginState? = null,
    val verifiedWelcomeInfo: VerifiedWelcomeInfo? = null,
    val dailyQuizQuestions: List<QuizQuestion> = QuizBank.dailyQuestionsForDate(todayDateKey()),
    val dailyQuizState: DailyQuizState = DailyQuizState(),
    val dailyAdViewState: DailyAdViewState = DailyAdViewState(),
    val incomingSfuCall: SfuCallSessionInfo? = null,
    val incomingP2pCall: P2pCallSignalInfo? = null,
    val maintenancePopupTitle: String? = null,
    val claimedSmmEmails: List<SmmClaimedEmail> = emptyList(),
    val appliedPromoValidation: PromoValidationResponse? = null,
    val discoverGroups: List<DiscoverGroup> = emptyList(),
    val activeGroupMessages: List<DiscoverGroupMessage> = emptyList(),
    val activeGroupInfo: DiscoverGroupInfoResponse? = null,
    val activePublisherChatMessages: List<PublisherChatMessage> = emptyList(),
    val jobRegionFilter: String = "LOCAL",
    val jobRateSort: String = "DEFAULT",
    val resellRegionFilter: String = "LOCAL",
    val feedPosts: List<FeedPost> = emptyList(),
    val audioTracks: List<AudioTrackItem> = emptyList(),
    val notifications: List<UserNotificationItem> = emptyList(),
    val unreadNotificationCount: Int = 0,
    val withdrawBanks: WithdrawBankSettings = WithdrawBankSettings(),
    val appUpdatePopup: AppUpdatePopupConfig = AppUpdatePopupConfig(),
    val showUpdatePopupDialog: Boolean = false,
    val publisherChats: List<PublisherChatThreadSummary> = emptyList(),
    val savedAccounts: List<SavedAccountEntry> = emptyList(),
    val userPostedJobs: UserPostedJobsResponse? = null,
    val lastQuizAttemptAtMs: Long = 0L,
    val isInternetConnected: Boolean = true,
    val isPreparingDeposit: Boolean = false,
    val moderatorBusySection: String? = null,
    val isModeratorRefreshing: Boolean = false,
    val pendingPublisherLocationLogin: PendingPublisherLocationLoginState? = null,
    val pendingUserPostLoginLocationUid: String? = null,
    val localPaymentBanks: List<LocalPaymentBank> = emptyList(),
    val myKycStatus: String = "NONE",
    val myKycRequest: KycRequestItem? = null,
    val uniqueUidCheck: UniqueUidCheckResult? = null,
    val freelanceGigs: List<FreelanceGig> = emptyList(),
    val myFreelanceGigs: List<FreelanceGig> = emptyList(),
    val myFreelanceOrders: List<FreelanceOrder> = emptyList(),
    val courses: List<CourseItem> = emptyList(),
    val myCourses: List<CourseItem> = emptyList(),
    val adWindowStatus: AdWindowStatus? = null,
    val todayQuiz: DailyQuizResponse? = null,
    val roastingCurrent: RoastingCurrentResponse? = null,
    val driveOperators: List<DriveOperator> = emptyList(),
    val topUpGames: List<TopUpGame> = emptyList(),
    val winterlandsReceiptInfo: VerifiedWelcomeInfo? = null,
    val myAutoPayRequests: List<AutoPayRequestItem> = emptyList(),
    val isAutoPayBusy: Boolean = false,
    val blockedUsersRemote: List<BlockedUserItem> = emptyList(),
    val p2pAds: List<P2pAdItem> = emptyList(),
    val p2pSellerSummary: P2pSellerSummary = P2pSellerSummary(),
    val myP2pOrders: List<P2pOrderItem> = emptyList(),
    val activeP2pOrder: P2pOrderItem? = null,
    val activeP2pMessages: List<P2pOrderMessage> = emptyList(),
    val p2pReleasedPopupOrder: P2pOrderItem? = null,
    val isP2pBusy: Boolean = false
) {
    val language: AppLanguage get() = AppLanguage.fromCode(preferences.languageCode)
    val currency: AppCurrency get() = AppCurrency.fromCode(preferences.currencyCode)
    val isBackendConfigured: Boolean get() = !NetworkModule.isUsingPlaceholderBackend()
    val isCurrentUserPremiumActive: Boolean
        get() = currentUser?.let { it.activePlan == PlanTier.PREMIUM && !it.planExpired } == true
    val isCurrentUserBiometricEnabled: Boolean
        get() = isCurrentUserPremiumActive && (currentUser?.uid in preferences.biometricEncryptedPins)
}

class FleearnViewModel(application: Application) : AndroidViewModel(application) {

    private val database = FleearnDatabase.getInstance(application)
    private val prefsRepo = AppPreferencesRepository(application)
    private val repository = FleearnRepository(
        context = application,
        api = NetworkModule.apiService,
        localDao = database.localDao(),
        prefs = prefsRepo
    )
    val sfuManager = CloudflareSfuManager(application, NetworkModule.apiService)
    private val connectivityObserver = NetworkConnectivityObserver(application)

    private val _uiState = MutableStateFlow(
        FleearnUiState(isInternetConnected = connectivityObserver.isConnected.value)
    )
    val uiState: StateFlow<FleearnUiState> = _uiState.asStateFlow()

    @Volatile
    private var sessionVerifiedPin: String? = null

    private fun s() = stringsForLanguage(_uiState.value.language)

    val recentThreads: StateFlow<List<E2EMessageEntity>> = repository.recentThreadsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val callLogs: StateFlow<List<CallLogEntity>> = repository.callLogsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val blockedUids: StateFlow<List<BlockedUidEntity>> = repository.blockedUidsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val favorites: StateFlow<List<FavoriteProductEntity>> = repository.favoriteProductsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val moshi = Moshi.Builder().addLast(KotlinJsonAdapterFactory()).build()
    private val quizMapAdapter = moshi.adapter<Map<String, DailyQuizState>>(
        Types.newParameterizedType(Map::class.java, String::class.java, DailyQuizState::class.java)
    )
    private val adViewMapAdapter = moshi.adapter<Map<String, DailyAdViewState>>(
        Types.newParameterizedType(Map::class.java, String::class.java, DailyAdViewState::class.java)
    )

    init {
        E2ECryptoManager.init(application)
        viewModelScope.launch {
            var wasConnected = connectivityObserver.isConnected.value
            connectivityObserver.isConnected.collect { connected ->
                _uiState.update { it.copy(isInternetConnected = connected) }
                if (!wasConnected && connected) {
                    checkServerConnection()
                    if (_uiState.value.currentUser != null) {
                        refreshSessionData()
                    }
                }
                wasConnected = connected
            }
        }
        viewModelScope.launch {
            var lastBootstrappedSessionKey: String? = null
            repository.preferencesFlow.collect { prefs ->
                if (!prefs.authToken.isNullOrBlank() && FleearnDomainEngine.isBlockedPrivilegedRole(prefs.savedRole)) {
                    logout()
                    return@collect
                }
                NetworkModule.currentBearerToken = prefs.authToken
                val cachedUser = if (!prefs.authToken.isNullOrBlank() && _uiState.value.currentUser == null) {
                    repository.parseCachedProfile(prefs.cachedProfileJson)
                } else null
                val parsedSaved = repository.parseSavedAccounts(prefs.savedAccountsJson)
                _uiState.update { state ->
                    val withUser = when {
                        prefs.authToken.isNullOrBlank() -> state.copy(
                            preferences = prefs,
                            savedAccounts = parsedSaved,
                            currentUser = null,
                            pendingUserPostLoginLocationUid = null,
                            moderatorDashboard = null,
                            publisherDashboard = null,
                            activeGroupInfo = null
                        )
                        cachedUser != null && state.currentUser == null -> state.copy(
                            preferences = prefs,
                            savedAccounts = parsedSaved,
                            currentUser = cachedUser,
                            moderatorDashboard = null,
                            publisherDashboard = null
                        )
                        else -> state.copy(preferences = prefs, savedAccounts = parsedSaved)
                    }
                    syncQuizState(withUser)
                }
                syncBgmForCurrentState()
                val sessionKey = if (prefs.authToken.isNullOrBlank()) {
                    null
                } else {
                    "${prefs.authToken}|${prefs.activeUid.orEmpty()}"
                }
                if (sessionKey != null && sessionKey != lastBootstrappedSessionKey) {
                    lastBootstrappedSessionKey = sessionKey
                    if (cachedUser != null) {
                        refreshRoleWorkspace(cachedUser.role, fetchHomeFeedInUserFeeds = false)
                    }
                    refreshSessionData()
                } else if (sessionKey == null) {
                    lastBootstrappedSessionKey = null
                }
            }
        }
        checkServerConnection()
        startLiveSyncLoop()
    }

    override fun onCleared() {
        connectivityObserver.release()
        super.onCleared()
    }

    fun recheckInternetConnection() {
        val online = connectivityObserver.refreshNow()
        _uiState.update { it.copy(isInternetConnected = online) }
        if (online) {
            checkServerConnection()
            if (_uiState.value.currentUser != null) {
                refreshSessionData()
            }
        }
    }

    fun syncUserLocation(
        latitude: Double,
        longitude: Double,
        address: String,
        eventType: String = "LIVE"
    ) {
        if (_uiState.value.currentUser == null) return
        viewModelScope.launch {
            val res = repository.updateUserLocation(latitude, longitude, address, eventType)
            if (res is RepoResult.Success) {
                _uiState.update { it.copy(currentUser = res.data) }
            }
        }
    }

    private fun syncBgmForCurrentState() {
        val state = _uiState.value
        val user = state.currentUser
        val hasPremium = user != null && user.activePlan == PlanTier.PREMIUM && !user.planExpired
        AudioPlayerManager.updateBgmPreference(
            context = getApplication(),
            enabled = hasPremium && state.preferences.bgmEnabled,
            url = state.preferences.selectedBgmUrl
        )
    }

    private fun maybeTriggerUpdatePopup(popup: AppUpdatePopupConfig, prefs: UserAppPreferences): Boolean {
        if (popup.latestVersionCode <= BuildConfig.VERSION_CODE || popup.title.isBlank()) return false
        val now = System.currentTimeMillis()
        if ((now - prefs.lastUpdatePopupShownMs) < 3_600_000L) return false
        viewModelScope.launch { repository.recordUpdatePopupShown(now) }
        return true
    }

    private fun startLiveSyncLoop() {
        viewModelScope.launch {
            while (true) {
                kotlinx.coroutines.delay(8000L)
                val user = _uiState.value.currentUser ?: continue
                if (!_uiState.value.isInternetConnected) continue
                if (NetworkModule.isUsingPlaceholderBackend()) continue

                try {
                    val home = repository.fetchHomeFeed()
                    if (home is RepoResult.Success) {
                        val triggerPopup = maybeTriggerUpdatePopup(home.data.appUpdatePopup, _uiState.value.preferences)
                        _uiState.update {
                            syncQuizState(
                                it.copy(
                                    currentUser = home.data.profile,
                                    homeBanners = home.data.homeBanners,
                                    targetProgress = home.data.targetProgress,
                                    companyConfig = home.data.companyConfig,
                                    ratesConfig = home.data.ratesConfig,
                                    lastQuizAttemptAtMs = home.data.lastQuizAttemptAtMs,
                                    unreadNotificationCount = home.data.unreadNotificationCount,
                                    withdrawBanks = home.data.withdrawBanks,
                                    appUpdatePopup = home.data.appUpdatePopup,
                                    showUpdatePopupDialog = it.showUpdatePopupDialog || triggerPopup
                                )
                            )
                        }
                        syncBgmForCurrentState()
                        checkAndEnforceMaintenance(home.data.profile, home.data.ratesConfig)
                    }
                    if (user.role == UserRole.USER) {
                        repository.pollAndDecryptMessages()
                        if (sfuManager.callState.value is com.example.core.rtc.CallUiState.Idle) {
                            val incomingP2p = repository.pollIncomingP2pCall()
                            _uiState.update {
                                it.copy(incomingP2pCall = incomingP2p, incomingSfuCall = null)
                            }
                        }
                    } else if (user.role == UserRole.PUBLISHER) {
                        val pub = repository.fetchPublisherDashboard()
                        if (pub is RepoResult.Success) {
                            _uiState.update { it.copy(publisherDashboard = pub.data, currentUser = pub.data.profile) }
                        }
                        if (sfuManager.callState.value is com.example.core.rtc.CallUiState.Idle) {
                            val incomingP2p = repository.pollIncomingP2pCall()
                            _uiState.update { it.copy(incomingP2pCall = incomingP2p, incomingSfuCall = null) }
                        }
                    } else if (user.role == UserRole.MODERATOR) {
                        val mod = repository.fetchModeratorDashboard()
                        if (mod is RepoResult.Success) {
                            _uiState.update { it.copy(moderatorDashboard = mod.data) }
                        }
                    }
                } catch (ce: kotlinx.coroutines.CancellationException) {
                    throw ce
                } catch (_: Throwable) {
                    // Prevent transient network/JSON issues in background live-sync from crashing the app
                }
            }
        }
    }

    private fun checkAndEnforceMaintenance(user: UserProfile, rates: PlatformRatesConfig) {
        if (rates.maintenanceMode && user.role in setOf(UserRole.USER, UserRole.PUBLISHER)) {
            val title = rates.maintenanceTitle.trim().ifBlank { s().maintenanceDefaultTitle }
            viewModelScope.launch {
                sfuManager.endCall()
                repository.logout()
                _uiState.update {
                    it.copy(
                        currentUser = null,
                        incomingP2pCall = null,
                        incomingSfuCall = null,
                        maintenancePopupTitle = title
                    )
                }
            }
        }
    }

    private fun parseQuizStates(json: String?): Map<String, DailyQuizState> {
        if (json.isNullOrBlank()) return emptyMap()
        return runCatching { quizMapAdapter.fromJson(json) }.getOrNull() ?: emptyMap()
    }

    private fun parseAdViewStates(json: String?): Map<String, DailyAdViewState> {
        if (json.isNullOrBlank()) return emptyMap()
        return runCatching { adViewMapAdapter.fromJson(json) }.getOrNull() ?: emptyMap()
    }

    private fun normalizeAdSlotStatuses(raw: List<String>): List<String> {
        val padded = (raw + List(FleearnDomainEngine.AD_VIEW_DAILY_LIMIT) { "PENDING" })
            .take(FleearnDomainEngine.AD_VIEW_DAILY_LIMIT)
        return padded.map { if (it == "COMPLETED" || it == "LOCKED") it else "PENDING" }
    }

    private fun syncQuizState(state: FleearnUiState): FleearnUiState {
        val today = todayDateKey()
        val nowMs = System.currentTimeMillis()
        val serverQuestions = state.todayQuiz
            ?.takeIf { it.dateKey == today && it.questions.isNotEmpty() }
            ?.questions
            ?.mapIndexed { idx, q ->
                QuizQuestion(
                    id = idx + 1,
                    question = q.question,
                    options = q.options,
                    correctIndex = q.correctIndex,
                    category = "Daily"
                )
            }
        val resolvedQuestions = serverQuestions ?: QuizBank.dailyQuestionsForDate(today, state.language)
        val uid = state.currentUser?.uid ?: return state.copy(
            dailyQuizQuestions = resolvedQuestions,
            dailyQuizState = DailyQuizState(),
            dailyAdViewState = DailyAdViewState()
        )
        val stored = parseQuizStates(state.preferences.quizStatesJson)[uid]
        val cooldownMs = state.currentUser?.let {
            FleearnDomainEngine.quizCooldownMsForPlan(it.activePlan, it.planExpired)
        } ?: FleearnDomainEngine.quizCooldownMsForPlan(PlanTier.BASIC, false)
        val serverLastMs = state.lastQuizAttemptAtMs
        val localLastMs = stored?.lastAttemptAtMs ?: 0L
        val effectiveLastMs = maxOf(serverLastMs, localLastMs)
        val cooldownCleared = effectiveLastMs > 0L && (nowMs - effectiveLastMs) >= cooldownMs
        val active = when {
            stored == null -> DailyQuizState(uid = uid, dateKey = today, lastAttemptAtMs = serverLastMs)
            cooldownCleared -> DailyQuizState(uid = uid, dateKey = today, lastAttemptAtMs = effectiveLastMs)
            stored.dateKey != today && effectiveLastMs > 0L && (nowMs - effectiveLastMs) < cooldownMs ->
                stored.copy(lastAttemptAtMs = effectiveLastMs)
            stored.dateKey != today -> DailyQuizState(uid = uid, dateKey = today, lastAttemptAtMs = serverLastMs)
            else -> stored.copy(lastAttemptAtMs = effectiveLastMs)
        }
        val storedAd = parseAdViewStates(state.preferences.adViewStatesJson)[uid]
        val activeAd = when {
            storedAd == null -> DailyAdViewState(uid = uid, dateKey = today)
            storedAd.cycleStartedAtMs > 0L && (nowMs - storedAd.cycleStartedAtMs) >= FleearnDomainEngine.AD_VIEW_COOLDOWN_MS ->
                DailyAdViewState(uid = uid, dateKey = today, slotStatuses = List(FleearnDomainEngine.AD_VIEW_DAILY_LIMIT) { "PENDING" }, cycleStartedAtMs = 0L)
            storedAd.cycleStartedAtMs == 0L && storedAd.dateKey != today ->
                DailyAdViewState(uid = uid, dateKey = today)
            else -> storedAd.copy(slotStatuses = normalizeAdSlotStatuses(storedAd.slotStatuses))
        }
        return state.copy(
            dailyQuizQuestions = resolvedQuestions,
            dailyQuizState = active,
            dailyAdViewState = activeAd
        )
    }

    fun dismissVerifiedWelcome() {
        _uiState.update { it.copy(verifiedWelcomeInfo = null) }
    }

    fun observeChatMessages(peerUid: String): Flow<List<E2EMessageEntity>> =
        repository.observeMessagesForPeer(peerUid)

    fun clearBanners() {
        _uiState.update { it.copy(statusBanner = null, errorBanner = null) }
    }

    fun showMessage(message: String, isError: Boolean = true) {
        _uiState.update {
            if (isError) it.copy(errorBanner = message, statusBanner = null)
            else it.copy(statusBanner = message, errorBanner = null)
        }
    }

    fun markStartupPermissionsPrompted() {
        viewModelScope.launch { repository.markPermissionsPrompted() }
    }

    fun setDarkTheme(dark: Boolean) {
        viewModelScope.launch { repository.setDarkTheme(dark) }
    }

    fun setLanguage(code: String) {
        viewModelScope.launch { repository.setLanguage(code) }
    }

    fun setCurrency(code: String) {
        viewModelScope.launch { repository.setCurrency(code) }
    }

    fun setPremiumCustomization(icon: String, graphics: String) {
        val me = _uiState.value.currentUser
        val hasPremium = me?.activePlan == PlanTier.PREMIUM && !me.planExpired
        if (!hasPremium && (icon != "Classic" || !graphics.equals("Obsidian", ignoreCase = true))) {
            _uiState.update { it.copy(errorBanner = "Custom App Icons & Graphics require an active Premium plan.") }
            return
        }
        val prevIcon = _uiState.value.preferences.customIconStyle
        viewModelScope.launch {
            if (!prevIcon.equals(icon, ignoreCase = true)) {
                AppIconSwitcher.applyLauncherIcon(getApplication(), icon)
            }
            repository.setPremiumCustomization(icon, graphics)
            _uiState.update { it.copy(statusBanner = "Customization updated ($icon · $graphics)") }
        }
    }

    fun setCustomFont(fontKey: String) {
        val option = AppFontOption.fromKey(fontKey)
        val me = _uiState.value.currentUser
        val hasPremium = me?.activePlan == PlanTier.PREMIUM && !me.planExpired
        if (option.premiumOnly && !hasPremium) {
            _uiState.update { it.copy(errorBanner = "Custom Fonts require an active Premium plan.") }
            return
        }
        viewModelScope.launch {
            repository.setCustomFontStyle(option.key)
            _uiState.update { it.copy(statusBanner = "App font updated to ${option.label}") }
        }
    }

    fun updateDiscoverPrivacy(
        lastSeen: Boolean,
        photo: Boolean,
        typing: Boolean,
        read: Boolean,
        blockIncomingMessages: Boolean = _uiState.value.preferences.privacyBlockMessages
    ) {
        viewModelScope.launch {
            repository.updateDiscoverPrivacy(lastSeen, photo, typing, read, blockIncomingMessages)
            when (
                val res = repository.updateDiscoverPrivacy(
                    DiscoverPrivacyPayload(
                        blockIncomingMessages = blockIncomingMessages,
                        showReadReceipts = read,
                        showTypingIndicator = typing,
                        showLastSeen = lastSeen,
                        showProfilePhoto = photo
                    )
                )
            ) {
                is RepoResult.Success -> _uiState.update {
                    it.copy(currentUser = res.data, statusBanner = "Privacy settings saved.")
                }
                is RepoResult.Error -> _uiState.update { it.copy(errorBanner = res.message) }
            }
        }
    }

    fun checkServerConnection() {
        viewModelScope.launch {
            _uiState.update { it.copy(serverConnection = ServerConnectionState.Checking) }
            if (NetworkModule.isUsingPlaceholderBackend()) {
                _uiState.update {
                    it.copy(serverConnection = ServerConnectionState.SetupIncomplete("Live server URL is not configured."))
                }
                return@launch
            }
            if (NetworkModule.isClientKeyMissing()) {
                _uiState.update {
                    it.copy(serverConnection = ServerConnectionState.SetupIncomplete("Server client key is missing."))
                }
                return@launch
            }
            when (val res = repository.fetchBootstrapStatus()) {
                is RepoResult.Success -> {
                    val status = res.data
                    val nextState = when {
                        status.d1SchemaMissing ->
                            ServerConnectionState.SetupIncomplete("Server database setup is incomplete.")
                        !status.d1Ready || !status.r2Ready ->
                            ServerConnectionState.SetupIncomplete("Server storage bindings are incomplete.")
                        else ->
                            ServerConnectionState.LiveReady(
                                d1Ready = status.d1Ready,
                                r2Ready = status.r2Ready
                            )
                    }
                    val popup = status.appUpdatePopup
                    val showPopup = maybeTriggerUpdatePopup(popup, _uiState.value.preferences)
                    _uiState.update {
                        it.copy(
                            serverConnection = nextState,
                            appUpdatePopup = popup,
                            showUpdatePopupDialog = it.showUpdatePopupDialog || showPopup
                        )
                    }
                    val curUser = _uiState.value.currentUser
                    if (status.maintenanceMode && curUser != null && curUser.role in setOf(UserRole.USER, UserRole.PUBLISHER)) {
                        val title = status.maintenanceTitle.trim().ifBlank { s().maintenanceDefaultTitle }
                        sfuManager.endCall()
                        repository.logout()
                        _uiState.update {
                            it.copy(
                                currentUser = null,
                                incomingP2pCall = null,
                                incomingSfuCall = null,
                                maintenancePopupTitle = title
                            )
                        }
                    }
                }
                is RepoResult.Error -> {
                    _uiState.update {
                        it.copy(serverConnection = ServerConnectionState.SetupIncomplete(res.message))
                    }
                }
            }
        }
    }

    fun loadPublicTeams() {
        viewModelScope.launch {
            when (val res = repository.fetchPublicTeams()) {
                is RepoResult.Success -> _uiState.update { it.copy(availableTeams = res.data) }
                is RepoResult.Error -> Unit
            }
        }
    }

    fun dismissMaintenancePopup() {
        _uiState.update { it.copy(maintenancePopupTitle = null) }
    }

    fun login(
        uid: String,
        pin: String,
        mfaCode: String? = null,
        latitude: Double? = null,
        longitude: Double? = null,
        locationAddress: String? = null
    ) {
        val cleanUid = uid.trim()
        val cleanPin = pin.trim()
        val cleanMfa = mfaCode?.trim()?.takeIf { it.isNotEmpty() }
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isLoading = true,
                    errorBanner = null,
                    statusBanner = null,
                    maintenancePopupTitle = null
                )
            }
            when (val res = repository.login(cleanUid, cleanPin, cleanMfa, latitude, longitude, locationAddress)) {
                is LoginOutcome.Authenticated -> {
                    sessionVerifiedPin = cleanPin
                    val profile = res.session.profile
                    val isActivePremium = profile.activePlan == PlanTier.PREMIUM && !profile.planExpired
                    if (!isActivePremium && profile.uid in _uiState.value.preferences.biometricEncryptedPins) {
                        repository.removeBiometricEnrollment(profile.uid)
                    } else if (isActivePremium && profile.uid in _uiState.value.preferences.biometricEncryptedPins) {
                        BiometricAuthManager.encryptPin(cleanPin)?.let { enc ->
                            repository.setBiometricEnrollment(profile.uid, profile.name, profile.profilePhotoUrl, enc)
                        }
                    }
                    _uiState.update {
                        syncQuizState(
                            it.copy(
                                isLoading = false,
                                currentUser = profile,
                                moderatorDashboard = null,
                                publisherDashboard = null,
                                transactions = emptyList(),
                                referrals = null,
                                myResellOrders = emptyList(),
                                activeGroupInfo = null,
                                pendingTotpSetup = null,
                                pendingPublisherLocationLogin = null,
                                pendingUserPostLoginLocationUid = if (profile.role == UserRole.USER && !profile.firstLoginLocationDone) profile.uid else null,
                                maintenancePopupTitle = null,
                                statusBanner = res.message ?: "Welcome back, ${profile.name}"
                            )
                        )
                    }
                    refreshRoleWorkspace(profile.role)
                }
                is LoginOutcome.TotpSetupRequired -> {
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            pendingPublisherLocationLogin = null,
                            pendingTotpSetup = PendingTotpLoginState(res.setup, cleanPin),
                            statusBanner = "Link Google Authenticator to activate Moderator access."
                        )
                    }
                }
                is LoginOutcome.Error -> {
                    if (res.message.contains("PUBLISHER_LOCATION_REQUIRED:")) {
                        _uiState.update {
                            it.copy(
                                isLoading = false,
                                errorBanner = null,
                                pendingPublisherLocationLogin = PendingPublisherLocationLoginState(
                                    uid = cleanUid,
                                    pin = cleanPin,
                                    mfaCode = cleanMfa,
                                    isBiometric = false
                                )
                            )
                        }
                    } else if (res.message.contains("MAINTENANCE_MODE:")) {
                        val title = res.message.substringAfter("MAINTENANCE_MODE:")
                            .trim()
                            .ifBlank { s().maintenanceDefaultTitle }
                        _uiState.update {
                            it.copy(
                                isLoading = false,
                                errorBanner = null,
                                pendingPublisherLocationLogin = null,
                                maintenancePopupTitle = title
                            )
                        }
                    } else {
                        _uiState.update {
                            it.copy(
                                isLoading = false,
                                pendingPublisherLocationLogin = null,
                                errorBanner = res.message
                            )
                        }
                    }
                }
            }
        }
    }

    fun loginWithBiometric(
        targetUid: String,
        mfaCode: String? = null,
        latitude: Double? = null,
        longitude: Double? = null,
        locationAddress: String? = null
    ) {
        val cleanUid = targetUid.trim()
        val cleanMfa = mfaCode?.trim()?.takeIf { it.isNotEmpty() }
        val encrypted = _uiState.value.preferences.biometricEncryptedPins[cleanUid]
        val decryptedPin = BiometricAuthManager.decryptPin(encrypted)
        if (decryptedPin.isNullOrBlank() || decryptedPin.length != 6) {
            viewModelScope.launch { repository.removeBiometricEnrollment(cleanUid) }
            showMessage(s().biometricNotFound)
            return
        }
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isLoading = true,
                    errorBanner = null,
                    statusBanner = null,
                    maintenancePopupTitle = null
                )
            }
            when (val res = repository.login(cleanUid, decryptedPin, cleanMfa, latitude, longitude, locationAddress)) {
                is LoginOutcome.Authenticated -> {
                    val profile = res.session.profile
                    val isActivePremium = profile.activePlan == PlanTier.PREMIUM && !profile.planExpired
                    if (!isActivePremium) {
                        sessionVerifiedPin = null
                        repository.logout()
                        repository.removeBiometricEnrollment(profile.uid)
                        _uiState.update {
                            it.copy(
                                isLoading = false,
                                currentUser = null,
                                pendingPublisherLocationLogin = null,
                                errorBanner = s().biometricPremiumOnly
                            )
                        }
                        return@launch
                    }
                    sessionVerifiedPin = decryptedPin
                    if (!encrypted.isNullOrBlank()) {
                        repository.setBiometricEnrollment(profile.uid, profile.name, profile.profilePhotoUrl, encrypted)
                    }
                    _uiState.update {
                        syncQuizState(
                            it.copy(
                                isLoading = false,
                                currentUser = profile,
                                moderatorDashboard = null,
                                publisherDashboard = null,
                                transactions = emptyList(),
                                referrals = null,
                                myResellOrders = emptyList(),
                                activeGroupInfo = null,
                                pendingTotpSetup = null,
                                pendingPublisherLocationLogin = null,
                                pendingUserPostLoginLocationUid = if (profile.role == UserRole.USER && !profile.firstLoginLocationDone) profile.uid else null,
                                maintenancePopupTitle = null,
                                statusBanner = "${s().biometricLoginSuccess}, ${profile.name}"
                            )
                        )
                    }
                    refreshRoleWorkspace(profile.role)
                }
                is LoginOutcome.TotpSetupRequired -> {
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            pendingPublisherLocationLogin = null,
                            pendingTotpSetup = PendingTotpLoginState(res.setup, decryptedPin),
                            statusBanner = "Link Google Authenticator to activate Moderator access."
                        )
                    }
                }
                is LoginOutcome.Error -> {
                    if (res.message.contains("PUBLISHER_LOCATION_REQUIRED:")) {
                        _uiState.update {
                            it.copy(
                                isLoading = false,
                                errorBanner = null,
                                pendingPublisherLocationLogin = PendingPublisherLocationLoginState(
                                    uid = cleanUid,
                                    pin = null,
                                    mfaCode = cleanMfa,
                                    isBiometric = true
                                )
                            )
                        }
                    } else if (res.message.contains("MAINTENANCE_MODE:")) {
                        val title = res.message.substringAfter("MAINTENANCE_MODE:")
                            .trim()
                            .ifBlank { s().maintenanceDefaultTitle }
                        _uiState.update {
                            it.copy(
                                isLoading = false,
                                errorBanner = null,
                                pendingPublisherLocationLogin = null,
                                maintenancePopupTitle = title
                            )
                        }
                    } else {
                        _uiState.update {
                            it.copy(
                                isLoading = false,
                                pendingPublisherLocationLogin = null,
                                errorBanner = res.message
                            )
                        }
                    }
                }
            }
        }
    }

    fun requirePublisherLocationBeforeLogin(
        uid: String,
        pin: String?,
        mfaCode: String?,
        isBiometric: Boolean
    ) {
        _uiState.update {
            it.copy(
                pendingPublisherLocationLogin = PendingPublisherLocationLoginState(
                    uid = uid.trim(),
                    pin = pin?.trim(),
                    mfaCode = mfaCode?.trim()?.takeIf { c -> c.isNotEmpty() },
                    isBiometric = isBiometric
                )
            )
        }
    }

    fun completePendingPublisherLocationLogin(
        latitude: Double,
        longitude: Double,
        locationAddress: String
    ) {
        val pending = _uiState.value.pendingPublisherLocationLogin ?: return
        _uiState.update { it.copy(pendingPublisherLocationLogin = null) }
        if (pending.isBiometric) {
            loginWithBiometric(
                targetUid = pending.uid,
                mfaCode = pending.mfaCode,
                latitude = latitude,
                longitude = longitude,
                locationAddress = locationAddress
            )
        } else {
            login(
                uid = pending.uid,
                pin = pending.pin.orEmpty(),
                mfaCode = pending.mfaCode,
                latitude = latitude,
                longitude = longitude,
                locationAddress = locationAddress
            )
        }
    }

    fun dismissPendingPublisherLocationLogin() {
        _uiState.update { it.copy(pendingPublisherLocationLogin = null) }
    }

    fun dismissUserPostLoginLocationPrompt() {
        _uiState.update { it.copy(pendingUserPostLoginLocationUid = null) }
    }

    fun enableBiometricForCurrentUser(pin: String) {
        val user = _uiState.value.currentUser ?: return
        val isActivePremium = user.activePlan == PlanTier.PREMIUM && !user.planExpired
        if (!isActivePremium) {
            showMessage(s().biometricEnablePremiumOnly)
            return
        }
        val cleanPin = pin.trim()
        if (cleanPin.length != 6 || cleanPin.any { !it.isDigit() }) {
            showMessage(s().biometricEnterValidPin)
            return
        }
        val cachedPin = sessionVerifiedPin
        if (cachedPin != null && cachedPin != cleanPin) {
            showMessage(s().biometricPinMismatch)
            return
        }
        val encrypted = BiometricAuthManager.encryptPin(cleanPin)
        if (encrypted.isNullOrBlank()) {
            showMessage(s().biometricKeySaveFailed)
            return
        }
        sessionVerifiedPin = cleanPin
        viewModelScope.launch {
            repository.setBiometricEnrollment(user.uid, user.name, user.profilePhotoUrl, encrypted)
            _uiState.update {
                it.copy(statusBanner = s().biometricEnabledBanner)
            }
        }
    }

    fun disableBiometricForCurrentUser() {
        val uid = _uiState.value.currentUser?.uid ?: return
        viewModelScope.launch {
            repository.removeBiometricEnrollment(uid)
            _uiState.update {
                it.copy(statusBanner = s().biometricDisabledBanner)
            }
        }
    }

    fun decryptCurrentUserBiometricPin(): String? {
        val state = _uiState.value
        if (!state.isCurrentUserBiometricEnabled) {
            showMessage(s().biometricBypassPremiumOnly)
            return null
        }
        val uid = state.currentUser?.uid ?: return null
        val decrypted = BiometricAuthManager.decryptPin(state.preferences.biometricEncryptedPins[uid])
        if (decrypted.isNullOrBlank() || decrypted.length != 6) {
            viewModelScope.launch { repository.removeBiometricEnrollment(uid) }
            showMessage(s().biometricResetNeeded)
            return null
        }
        return decrypted
    }

    fun verifyInitialTotpAndLogin(code: String) {
        val pending = _uiState.value.pendingTotpSetup ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorBanner = null) }
            when (val res = repository.verifyAndLinkTotp(pending.setup.uid, pending.pin, code.trim())) {
                is RepoResult.Success -> {
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            pendingTotpSetup = null,
                            moderatorDashboard = null,
                            publisherDashboard = null,
                            transactions = emptyList(),
                            referrals = null,
                            myResellOrders = emptyList(),
                            activeGroupInfo = null,
                            currentUser = res.data.profile,
                            pendingUserPostLoginLocationUid = if (res.data.profile.role == UserRole.USER && !res.data.profile.firstLoginLocationDone) res.data.profile.uid else null,
                            statusBanner = "Google Authenticator verified & linked!"
                        )
                    }
                    refreshRoleWorkspace(res.data.profile.role)
                }
                is RepoResult.Error -> {
                    _uiState.update { it.copy(isLoading = false, errorBanner = res.message) }
                }
            }
        }
    }

    fun dismissPendingTotpSetup() {
        _uiState.update { it.copy(pendingTotpSetup = null) }
    }

    fun registerUser(
        name: String,
        fatherName: String,
        profilePhotoUri: Uri?,
        mobile: String,
        address: String,
        email: String,
        gender: String,
        age: Int,
        country: String,
        nid: String?,
        referralCode: String?,
        teamName: String?,
        pin: String,
        mfaEnabled: Boolean = false,
        mfaSecretBase32: String? = null
    ) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorBanner = null, generatedUidResult = null) }
            var photoUrl: String? = null
            if (profilePhotoUri != null) {
                when (val up = repository.uploadUriToR2(profilePhotoUri, "avatars")) {
                    is RepoResult.Success -> photoUrl = up.data
                    is RepoResult.Error -> {
                        _uiState.update { it.copy(isLoading = false, errorBanner = up.message) }
                        return@launch
                    }
                }
            }
            val req = RegisterUserRequest(
                name = name,
                fatherName = fatherName,
                profilePhotoUrl = photoUrl,
                mobile = mobile,
                address = address,
                email = email,
                gender = gender,
                age = age,
                country = country,
                nidOrBirthReg = nid?.takeIf { it.isNotBlank() },
                referralCode = referralCode?.takeIf { it.isNotBlank() },
                teamName = teamName?.takeIf { it.isNotBlank() },
                pin = pin,
                mfaEnabled = mfaEnabled,
                mfaSecretBase32 = mfaSecretBase32?.takeIf { mfaEnabled && it.isNotBlank() }
            )
            when (val res = repository.registerUser(req)) {
                is RepoResult.Success -> {
                    val uid = res.data.uid.ifBlank {
                        FleearnDomainEngine.generateUid(res.data.serialNumber, mobile)
                    }
                    _uiState.update { it.copy(isLoading = false, generatedUidResult = uid) }
                }
                is RepoResult.Error -> {
                    _uiState.update { it.copy(isLoading = false, errorBanner = res.message) }
                }
            }
        }
    }

    fun registerPublisher(
        name: String,
        profilePhotoUri: Uri?,
        mobile: String,
        address: String,
        email: String,
        gender: String,
        age: Int,
        country: String,
        nid: String?,
        orgName: String,
        orgEmailOrWeb: String,
        orgPhotoUri: Uri?,
        pin: String,
        mfaEnabled: Boolean = false,
        mfaSecretBase32: String? = null,
        latitude: Double,
        longitude: Double,
        locationAddress: String
    ) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorBanner = null, generatedUidResult = null) }
            var photoUrl: String? = null
            if (profilePhotoUri != null) {
                when (val up = repository.uploadUriToR2(profilePhotoUri, "avatars")) {
                    is RepoResult.Success -> photoUrl = up.data
                    is RepoResult.Error -> {
                        _uiState.update { it.copy(isLoading = false, errorBanner = up.message) }
                        return@launch
                    }
                }
            }
            var orgPhotoUrl: String? = null
            if (orgPhotoUri != null) {
                when (val up = repository.uploadUriToR2(orgPhotoUri, "organizations")) {
                    is RepoResult.Success -> orgPhotoUrl = up.data
                    is RepoResult.Error -> {
                        _uiState.update { it.copy(isLoading = false, errorBanner = up.message) }
                        return@launch
                    }
                }
            }
            val req = RegisterPublisherRequest(
                name = name,
                profilePhotoUrl = photoUrl,
                mobile = mobile,
                address = address,
                email = email,
                gender = gender,
                age = age,
                country = country,
                nidOrBirthReg = nid?.takeIf { it.isNotBlank() },
                organizationName = orgName,
                organizationEmailOrWeb = orgEmailOrWeb,
                organizationPhotoUrl = orgPhotoUrl,
                pin = pin,
                mfaEnabled = mfaEnabled,
                mfaSecretBase32 = mfaSecretBase32?.takeIf { mfaEnabled && it.isNotBlank() },
                latitude = latitude,
                longitude = longitude,
                locationAddress = locationAddress
            )
            when (val res = repository.registerPublisher(req)) {
                is RepoResult.Success -> {
                    val uid = res.data.uid.ifBlank {
                        FleearnDomainEngine.generateUid(res.data.serialNumber, mobile)
                    }
                    _uiState.update { it.copy(isLoading = false, generatedUidResult = uid) }
                }
                is RepoResult.Error -> {
                    val cleanMsg = res.message.substringAfter("PUBLISHER_LOCATION_REQUIRED:").trim()
                    _uiState.update { it.copy(isLoading = false, errorBanner = cleanMsg) }
                }
            }
        }
    }

    fun clearGeneratedUid() {
        _uiState.update { it.copy(generatedUidResult = null, errorBanner = null) }
    }

    fun resetPin(uid: String, contactVerification: String, mfaCode: String?, newPin: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorBanner = null) }
            val req = ResetPinRequest(
                uid = uid.trim(),
                newPin = newPin.trim(),
                contactVerification = contactVerification.trim(),
                mfaCode = mfaCode?.trim()?.takeIf { it.isNotEmpty() }
            )
            when (val res = repository.resetPin(req)) {
                is RepoResult.Success -> _uiState.update {
                    it.copy(isLoading = false, statusBanner = "PIN reset successful. Please login.")
                }
                is RepoResult.Error -> _uiState.update { it.copy(isLoading = false, errorBanner = res.message) }
            }
        }
    }

    fun refreshSessionData() {
        viewModelScope.launch {
            launch { repository.publishMyE2EPublicKey() }
            when (val home = repository.fetchHomeFeed()) {
                is RepoResult.Success -> {
                    val triggerPopup = maybeTriggerUpdatePopup(home.data.appUpdatePopup, _uiState.value.preferences)
                    _uiState.update {
                        syncQuizState(
                            it.copy(
                                currentUser = home.data.profile,
                                homeBanners = home.data.homeBanners,
                                targetProgress = home.data.targetProgress,
                                companyConfig = home.data.companyConfig,
                                ratesConfig = home.data.ratesConfig,
                                lastQuizAttemptAtMs = home.data.lastQuizAttemptAtMs,
                                unreadNotificationCount = home.data.unreadNotificationCount,
                                withdrawBanks = home.data.withdrawBanks,
                                appUpdatePopup = home.data.appUpdatePopup,
                                showUpdatePopupDialog = it.showUpdatePopupDialog || triggerPopup
                            )
                        )
                    }
                    syncBgmForCurrentState()
                    checkAndEnforceMaintenance(home.data.profile, home.data.ratesConfig)
                    refreshRoleWorkspace(home.data.profile.role, fetchHomeFeedInUserFeeds = false)
                }
                is RepoResult.Error -> Unit
            }
        }
    }

    private fun refreshRoleWorkspace(role: UserRole, fetchHomeFeedInUserFeeds: Boolean = true) {
        when (role) {
            UserRole.USER -> {
                _uiState.update { it.copy(moderatorDashboard = null, publisherDashboard = null) }
                loadUserFeeds(includeHomeFeed = fetchHomeFeedInUserFeeds)
                loadPublisherChats()
                loadBlockedUsersFromServer()
                loadP2pAds()
                loadMyP2pOrders()
            }
            UserRole.PUBLISHER -> {
                _uiState.update { it.copy(moderatorDashboard = null) }
                loadPublisherDashboard()
                loadNotices()
                loadPublisherChats()
                loadBlockedUsersFromServer()
                loadAudioCatalog()
                loadP2pSellerSummary()
                loadMyP2pOrders()
                loadTransactions()
                loadNotifications()
                loadLocalPaymentBanks()
                loadMyAutoPayRequests()
                loadP2pAds()
            }
            UserRole.MODERATOR -> {
                loadModeratorDashboard()
                loadAudioCatalog()
            }
        }
    }

    fun loadUserFeeds(includeHomeFeed: Boolean = true) {
        viewModelScope.launch {
            if (includeHomeFeed) {
                launch {
                    val res = repository.fetchHomeFeed()
                    if (res is RepoResult.Success) {
                        val triggerPopup = maybeTriggerUpdatePopup(res.data.appUpdatePopup, _uiState.value.preferences)
                        _uiState.update {
                            syncQuizState(
                                it.copy(
                                    currentUser = res.data.profile,
                                    homeBanners = res.data.homeBanners,
                                    targetProgress = res.data.targetProgress,
                                    companyConfig = res.data.companyConfig,
                                    ratesConfig = res.data.ratesConfig,
                                    lastQuizAttemptAtMs = res.data.lastQuizAttemptAtMs,
                                    unreadNotificationCount = res.data.unreadNotificationCount,
                                    withdrawBanks = res.data.withdrawBanks,
                                    localPaymentBanks = res.data.localPaymentBanks,
                                    myKycStatus = res.data.profile.kycStatus,
                                    appUpdatePopup = res.data.appUpdatePopup,
                                    showUpdatePopupDialog = it.showUpdatePopupDialog || triggerPopup
                                )
                            )
                        }
                        syncBgmForCurrentState()
                    }
                }
            }
            launch {
                val res = repository.fetchJobMarketplace()
                if (res is RepoResult.Success) _uiState.update { it.copy(jobMarketplace = res.data) }
            }
            launch {
                val res = repository.fetchResellingFeed()
                if (res is RepoResult.Success) _uiState.update { it.copy(resellingFeed = res.data) }
            }
            launch {
                val res = repository.fetchFeedPosts()
                if (res is RepoResult.Success) _uiState.update { it.copy(feedPosts = res.data) }
            }
            launch {
                val res = repository.fetchAudioCatalog()
                if (res is RepoResult.Success) _uiState.update { it.copy(audioTracks = res.data) }
            }
            launch { loadTodayQuiz() }
            launch { loadRoastingCampaign() }
            launch { repository.pollAndDecryptMessages() }
        }
    }

    fun initiateNagorikDeposit(amountBdt: Double) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, isPreparingDeposit = true, errorBanner = null) }
            when (val res = repository.createNagorikDeposit(amountBdt)) {
                is RepoResult.Success -> _uiState.update {
                    it.copy(isLoading = false, isPreparingDeposit = false, activeNagorikCheckout = res.data)
                }
                is RepoResult.Error -> _uiState.update {
                    it.copy(isLoading = false, isPreparingDeposit = false, errorBanner = res.message)
                }
            }
        }
    }

    fun completeNagorikCheckout(transactionRef: String, nagorikTxnId: String? = null) {
        viewModelScope.launch {
            _uiState.update { it.copy(activeNagorikCheckout = null, isLoading = true, errorBanner = null) }
            var res = repository.verifyDeposit(transactionRef, nagorikTxnId)
            var attempt = 0
            while (res is RepoResult.Error && attempt < 2 &&
                (res.message.contains("not completed", ignoreCase = true) ||
                    res.message.contains("incomplete", ignoreCase = true))
            ) {
                attempt += 1
                kotlinx.coroutines.delay(1600L)
                res = repository.verifyDeposit(transactionRef, nagorikTxnId)
            }
            when (val finalRes = res) {
                is RepoResult.Success -> {
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            currentUser = finalRes.data,
                            statusBanner = "Deposit verified and credited to your balance!"
                        )
                    }
                    loadTransactions()
                    when (finalRes.data.role) {
                        UserRole.USER -> loadUserFeeds()
                        UserRole.PUBLISHER -> loadPublisherDashboard()
                        UserRole.MODERATOR -> loadModeratorDashboard()
                    }
                }
                is RepoResult.Error -> _uiState.update { it.copy(isLoading = false, errorBanner = finalRes.message) }
            }
        }
    }

    fun dismissNagorikCheckout() {
        _uiState.update { it.copy(activeNagorikCheckout = null) }
    }

    fun submitWithdraw(
        method: String,
        walletNumber: String,
        amountBdt: Double,
        pin: String,
        bankDetails: BankDetailsPayload? = null
    ) {
        val user = _uiState.value.currentUser ?: return
        val banks = _uiState.value.withdrawBanks
        val bankEnabled = when (method.lowercase()) {
            "bkash" -> banks.bkashEnabled
            "nagad" -> banks.nagadEnabled
            "upay" -> banks.upayEnabled
            "redotpay" -> banks.redotpayEnabled
            "binance" -> banks.binanceEnabled
            "wise" -> banks.wiseEnabled
            "payoneer" -> banks.payoneerEnabled
            "visa card" -> banks.visaCardEnabled
            else -> banks.swiftEnabled
        }
        if (!bankEnabled) {
            _uiState.update { it.copy(errorBanner = s().withdrawBankClosed) }
            return
        }
        val err = FleearnDomainEngine.validateWithdrawal(
            amountBdt = amountBdt,
            plan = user.activePlan,
            monthlyWithdrawsUsed = user.monthlyWithdrawalsUsed,
            balanceBdt = user.balanceBdt,
            planExpired = user.planExpired,
            role = user.role
        )
        if (err != null) {
            _uiState.update { it.copy(errorBanner = err) }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorBanner = null) }
            when (val res = repository.submitWithdraw(WithdrawSubmitRequest(method, walletNumber, amountBdt, pin, bankDetails))) {
                is RepoResult.Success -> _uiState.update {
                    it.copy(
                        isLoading = false,
                        currentUser = res.data,
                        statusBanner = s().withdrawRequestSubmitted
                    )
                }
                is RepoResult.Error -> _uiState.update { it.copy(isLoading = false, errorBanner = res.message) }
            }
        }
    }

    fun sendMoney(receiverUid: String, amountBdt: Double, pin: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorBanner = null) }
            when (val res = repository.sendMoney(SendMoneyRequest(receiverUid, amountBdt, pin))) {
                is RepoResult.Success -> _uiState.update {
                    it.copy(
                        isLoading = false,
                        currentUser = res.data,
                        statusBanner = "Sent ${amountBdt.toInt()} BDT (+10 BDT fee) to $receiverUid"
                    )
                }
                is RepoResult.Error -> _uiState.update { it.copy(isLoading = false, errorBanner = res.message) }
            }
        }
    }

    fun validatePromoCode(code: String) {
        val clean = code.trim()
        if (clean.isBlank()) {
            _uiState.update { it.copy(appliedPromoValidation = null, errorBanner = "Enter a promo code first.") }
            return
        }
        viewModelScope.launch {
            when (val res = repository.validatePromoCode(clean)) {
                is RepoResult.Success -> _uiState.update {
                    it.copy(
                        appliedPromoValidation = res.data,
                        statusBanner = if (res.data.valid) "Promo '${res.data.code}' applied (-${res.data.discountBdt} BDT)!" else null,
                        errorBanner = if (!res.data.valid) (res.data.message ?: "Invalid or inactive promo code.") else null
                    )
                }
                is RepoResult.Error -> _uiState.update { it.copy(appliedPromoValidation = null, errorBanner = res.message) }
            }
        }
    }

    fun clearPromoValidation() {
        _uiState.update { it.copy(appliedPromoValidation = null) }
    }

    fun purchasePlan(planTier: PlanTier, promoCode: String? = null) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorBanner = null) }
            when (val res = repository.purchaseOrUpgradePlan(planTier, promoCode)) {
                is RepoResult.Success -> {
                    val dtFmt = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.US)
                    val dateFmt = SimpleDateFormat("dd MMM yyyy", Locale.US)
                    val purchasedAt = if (res.data.purchasedAtMs > 0L) res.data.purchasedAtMs else System.currentTimeMillis()
                    val expiresAt = if (res.data.expiresAtMs > 0L) res.data.expiresAtMs else purchasedAt + 30L * 86_400_000L
                    val receipt = VerifiedWelcomeInfo(
                        userName = res.data.profile.name,
                        uid = res.data.profile.uid,
                        planName = planTier.displayName,
                        purchasedAtFormatted = dtFmt.format(Date(purchasedAt)),
                        planPriceBdt = res.data.originalPriceBdt.takeIf { it > 0.0 } ?: planTier.lifetimePriceBdt,
                        discountBdt = res.data.discountBdt,
                        netPaidBdt = res.data.netPaidBdt.takeIf { it > 0.0 } ?: planTier.lifetimePriceBdt,
                        expiresAtFormatted = dateFmt.format(Date(expiresAt))
                    )
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            currentUser = res.data.profile,
                            appliedPromoValidation = null,
                            verifiedWelcomeInfo = receipt,
                            statusBanner = "${planTier.displayName} plan activated!"
                        )
                    }
                    loadTransactions()
                }
                is RepoResult.Error -> _uiState.update { it.copy(isLoading = false, errorBanner = res.message) }
            }
        }
    }

    fun renewPlan() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorBanner = null) }
            when (val res = repository.renewPlan()) {
                is RepoResult.Success -> _uiState.update {
                    it.copy(isLoading = false, currentUser = res.data, statusBanner = "Plan renewed successfully")
                }
                is RepoResult.Error -> _uiState.update { it.copy(isLoading = false, errorBanner = res.message) }
            }
        }
    }

    fun loadTransactions() {
        viewModelScope.launch {
            when (val res = repository.fetchTransactions(30)) {
                is RepoResult.Success -> _uiState.update { it.copy(transactions = res.data) }
                is RepoResult.Error -> _uiState.update { it.copy(errorBanner = res.message) }
            }
        }
    }

    fun loadReferrals() {
        viewModelScope.launch {
            when (val res = repository.fetchReferrals()) {
                is RepoResult.Success -> _uiState.update { it.copy(referrals = res.data) }
                is RepoResult.Error -> _uiState.update { it.copy(errorBanner = res.message) }
            }
        }
    }

    fun claimTargetOrBonus(type: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true) }
            when (val res = repository.claimTargetOrStreak(type)) {
                is RepoResult.Success -> {
                    _uiState.update {
                        it.copy(isLoading = false, currentUser = res.data, statusBanner = "Bonus claimed!")
                    }
                    loadUserFeeds()
                }
                is RepoResult.Error -> _uiState.update { it.copy(isLoading = false, errorBanner = res.message) }
            }
        }
    }

    fun claimDailyStreak() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorBanner = null) }
            when (val res = repository.claimDailyStreak()) {
                is RepoResult.Success -> {
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            currentUser = res.data,
                            statusBanner = res.message ?: "Daily streak claimed!"
                        )
                    }
                    loadUserFeeds()
                }
                is RepoResult.Error -> _uiState.update { it.copy(isLoading = false, errorBanner = res.message) }
            }
        }
    }

    fun loadNotices() {
        viewModelScope.launch {
            when (val res = repository.fetchNotices()) {
                is RepoResult.Success -> _uiState.update { it.copy(notices = res.data) }
                is RepoResult.Error -> Unit
            }
        }
    }

    fun loadLeaderboard(teamName: String? = null) {
        viewModelScope.launch {
            when (val res = repository.fetchLeaderboard(teamName)) {
                is RepoResult.Success -> _uiState.update { it.copy(leaderboard = res.data) }
                is RepoResult.Error -> _uiState.update { it.copy(errorBanner = res.message) }
            }
        }
    }

    fun createTeam(
        name: String,
        description: String = "",
        teamLink: String = "",
        leaderTelegram: String = "",
        admin1Telegram: String = "",
        admin2Telegram: String = ""
    ) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true) }
            val req = CreateTeamRequest(
                teamName = name,
                description = description,
                teamLink = teamLink,
                leaderTelegram = leaderTelegram,
                admin1Telegram = admin1Telegram,
                admin2Telegram = admin2Telegram
            )
            when (val res = repository.createTeam(req)) {
                is RepoResult.Success -> {
                    _uiState.update { it.copy(isLoading = false, statusBanner = "Team '${res.data.name}' created!") }
                    refreshSessionData()
                    loadMyTeamMembers()
                    loadPublicTeams()
                }
                is RepoResult.Error -> _uiState.update { it.copy(isLoading = false, errorBanner = res.message) }
            }
        }
    }

    fun switchTeam(teamName: String) {
        val clean = teamName.trim()
        if (clean.isBlank()) return
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true) }
            when (val res = repository.joinOrSwitchTeam(clean)) {
                is RepoResult.Success -> {
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            currentUser = res.data,
                            statusBanner = "${s().joinedTeamBanner} '${res.data.teamName}'"
                        )
                    }
                    loadMyTeamMembers()
                    loadPublicTeams()
                    refreshSessionData()
                }
                is RepoResult.Error -> _uiState.update { it.copy(isLoading = false, errorBanner = res.message) }
            }
        }
    }

    fun loadMyTeamMembers() {
        viewModelScope.launch {
            when (val res = repository.fetchMyTeamMembers()) {
                is RepoResult.Success -> _uiState.update { it.copy(myTeamMembers = res.data) }
                is RepoResult.Error -> _uiState.update { it.copy(errorBanner = res.message) }
            }
        }
    }

    fun submitTypingJob(articleText: String) {
        val user = _uiState.value.currentUser
        val reward = if (user != null) FleearnDomainEngine.typingRewardForPlan(user.activePlan, user.planExpired) else FleearnDomainEngine.TYPING_JOB_REWARD_BDT
        val err = FleearnDomainEngine.validateTypingArticle(articleText)
        if (err != null) {
            _uiState.update { it.copy(errorBanner = err) }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true) }
            when (val res = repository.submitTypingJob(articleText)) {
                is RepoResult.Success -> _uiState.update {
                    it.copy(
                        isLoading = false,
                        statusBanner = "Article submitted for Moderator review (+৳${String.format(java.util.Locale.US, "%.2f", reward)} upon approval)."
                    )
                }
                is RepoResult.Error -> _uiState.update { it.copy(isLoading = false, errorBanner = res.message) }
            }
        }
    }

    fun claimAdViewReward() {
        val user = _uiState.value.currentUser ?: return
        if (!FleearnDomainEngine.canPerformWork(user)) {
            _uiState.update { it.copy(errorBanner = "Please activate a membership plan before starting tasks.") }
            return
        }
        val reward = FleearnDomainEngine.adRewardForPlan(user.activePlan, user.planExpired)
        val poisha = (reward * 100).toInt()
        viewModelScope.launch {
            when (val res = repository.claimAdViewReward()) {
                is RepoResult.Success -> {
                    repository.recordAdViewTimestamp(System.currentTimeMillis())
                    _uiState.update {
                        it.copy(
                            currentUser = res.data,
                            statusBanner = "৳${String.format(java.util.Locale.US, "%.2f", reward)} ($poisha Poisha) Ad View reward added!"
                        )
                    }
                }
                is RepoResult.Error -> _uiState.update { it.copy(errorBanner = res.message) }
            }
        }
    }

    fun recordAdImpression(adId: String) {
        if (adId.isBlank()) return
        viewModelScope.launch {
            repository.recordAdImpression(adId)
        }
    }

    fun lockAdViewSlot(slotIndex: Int) {
        val user = _uiState.value.currentUser ?: return
        if (slotIndex !in 0 until FleearnDomainEngine.AD_VIEW_DAILY_LIMIT) return
        val today = todayDateKey()
        val nowMs = System.currentTimeMillis()
        val currentMap = parseAdViewStates(_uiState.value.preferences.adViewStatesJson).toMutableMap()
        val existing = currentMap[user.uid]
        val prev = if (existing != null && (existing.cycleStartedAtMs == 0L || (nowMs - existing.cycleStartedAtMs) < FleearnDomainEngine.AD_VIEW_COOLDOWN_MS)) {
            existing
        } else {
            DailyAdViewState(uid = user.uid, dateKey = today)
        }
        val nextSlots = normalizeAdSlotStatuses(prev.slotStatuses).toMutableList()
        if (nextSlots[slotIndex] != "PENDING") return
        nextSlots[slotIndex] = "LOCKED"
        val updated = prev.copy(
            dateKey = today,
            slotStatuses = nextSlots,
            cycleStartedAtMs = if (prev.cycleStartedAtMs > 0L) prev.cycleStartedAtMs else nowMs
        )
        currentMap[user.uid] = updated
        _uiState.update {
            it.copy(
                dailyAdViewState = updated,
                errorBanner = "Exited before 1m 30s finished. No reward was added and this link is locked until the 1-hour reset."
            )
        }
        viewModelScope.launch {
            repository.saveAdViewStatesJson(adViewMapAdapter.toJson(currentMap))
        }
    }

    fun completeAdViewSlot(slotIndex: Int) {
        val user = _uiState.value.currentUser ?: return
        if (!FleearnDomainEngine.canPerformWork(user)) {
            _uiState.update { it.copy(errorBanner = "Please activate a membership plan before starting tasks.") }
            return
        }
        if (slotIndex !in 0 until FleearnDomainEngine.AD_VIEW_DAILY_LIMIT) return
        val today = todayDateKey()
        val nowMs = System.currentTimeMillis()
        val reward = FleearnDomainEngine.adRewardForPlan(user.activePlan, user.planExpired)
        val poisha = (reward * 100).toInt()
        val currentMap = parseAdViewStates(_uiState.value.preferences.adViewStatesJson).toMutableMap()
        val existing = currentMap[user.uid]
        val prev = if (existing != null && (existing.cycleStartedAtMs == 0L || (nowMs - existing.cycleStartedAtMs) < FleearnDomainEngine.AD_VIEW_COOLDOWN_MS)) {
            existing
        } else {
            DailyAdViewState(uid = user.uid, dateKey = today)
        }
        val nextSlots = normalizeAdSlotStatuses(prev.slotStatuses).toMutableList()
        if (nextSlots[slotIndex] != "PENDING") return

        viewModelScope.launch {
            when (val res = repository.claimAdViewReward()) {
                is RepoResult.Success -> {
                    nextSlots[slotIndex] = "COMPLETED"
                    val updated = prev.copy(
                        dateKey = today,
                        slotStatuses = nextSlots,
                        cycleStartedAtMs = if (prev.cycleStartedAtMs > 0L) prev.cycleStartedAtMs else nowMs
                    )
                    currentMap[user.uid] = updated
                    repository.recordAdViewTimestamp(nowMs)
                    repository.saveAdViewStatesJson(adViewMapAdapter.toJson(currentMap))
                    _uiState.update {
                        it.copy(
                            currentUser = res.data,
                            dailyAdViewState = updated,
                            statusBanner = "Congratulations! ৳${String.format(java.util.Locale.US, "%.2f", reward)} ($poisha Poisha) added to your account."
                        )
                    }
                }
                is RepoResult.Error -> _uiState.update { it.copy(errorBanner = res.message) }
            }
        }
    }

    fun loadTodayQuiz() {
        viewModelScope.launch {
            when (val res = repository.getTodayQuiz()) {
                is RepoResult.Success -> _uiState.update { state ->
                    syncQuizState(state.copy(todayQuiz = res.data))
                }
                is RepoResult.Error -> Unit
            }
        }
    }

    fun loadRoastingCampaign() {
        viewModelScope.launch {
            when (val res = repository.getCurrentRoasting()) {
                is RepoResult.Success -> _uiState.update { it.copy(roastingCurrent = res.data) }
                is RepoResult.Error -> Unit
            }
        }
    }

    fun submitRoastingComment(commentText: String) {
        val clean = commentText.trim()
        if (clean.length < 3) {
            _uiState.update { it.copy(errorBanner = s().roastingCommentHint) }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorBanner = null) }
            when (val res = repository.submitRoasting(clean)) {
                is RepoResult.Success -> {
                    _uiState.update { it.copy(isLoading = false, statusBanner = s().roastingSubmitSuccess) }
                    loadRoastingCampaign()
                }
                is RepoResult.Error -> _uiState.update { it.copy(isLoading = false, errorBanner = res.message) }
            }
        }
    }

    private fun resolveQuizRewardForUser(user: UserProfile): Double {
        val tQuiz = _uiState.value.todayQuiz
        val rates = _uiState.value.ratesConfig
        return when {
            user.planExpired -> 0.0
            user.activePlan == PlanTier.BASIC -> tQuiz?.basicRewardBdt?.takeIf { it > 0.0 } ?: rates.quizRewardBasicBdt
            user.activePlan == PlanTier.STANDARD -> tQuiz?.standardRewardBdt?.takeIf { it > 0.0 } ?: rates.quizRewardStandardBdt
            user.activePlan == PlanTier.PREMIUM -> tQuiz?.premiumRewardBdt?.takeIf { it > 0.0 } ?: rates.quizRewardPremiumBdt
            else -> FleearnDomainEngine.quizRewardForPlan(user.activePlan, rates, user.planExpired)
        }
    }

    fun submitQuizAnswer(selectedIndex: Int) {
        val user = _uiState.value.currentUser ?: return
        if (!FleearnDomainEngine.canPerformWork(user)) {
            _uiState.update { it.copy(errorBanner = s().quizPlanRequired) }
            return
        }
        val today = todayDateKey()
        val nowMs = System.currentTimeMillis()
        val questions = _uiState.value.dailyQuizQuestions
            .ifEmpty { QuizBank.dailyQuestionsForDate(today, _uiState.value.language) }
        val totalQuestions = questions.size.coerceAtLeast(1)
        val currentMap = parseQuizStates(_uiState.value.preferences.quizStatesJson).toMutableMap()
        val prev = _uiState.value.dailyQuizState.takeIf { it.uid == user.uid } ?: DailyQuizState(uid = user.uid, dateKey = today)
        val cooldownMs = FleearnDomainEngine.quizCooldownMsForPlan(user.activePlan, user.planExpired)
        val inCooldown = prev.lastAttemptAtMs > 0L && (nowMs - prev.lastAttemptAtMs) < cooldownMs && (prev.lockedWrong || prev.rewardClaimed)
        if (inCooldown || prev.lockedWrong || prev.rewardClaimed || prev.answeredCount >= totalQuestions) {
            return
        }
        val q = questions.getOrNull(prev.answeredCount) ?: return
        val isCorrect = selectedIndex == q.correctIndex
        if (!isCorrect) {
            val lockedState = prev.copy(
                dateKey = today,
                answeredCount = prev.answeredCount + 1,
                lockedWrong = true,
                rewardClaimed = false,
                lastAttemptAtMs = nowMs
            )
            currentMap[user.uid] = lockedState
            viewModelScope.launch {
                quizMapAdapter.toJson(currentMap)?.let { repository.saveQuizStatesJson(it) }
                _uiState.update {
                    it.copy(
                        dailyQuizState = lockedState,
                        lastQuizAttemptAtMs = nowMs,
                        errorBanner = s().quizWrongLocked
                    )
                }
                repository.creditQuizReward(today, lockedState.correctCount, totalQuestions, 0.0, timedOutOrWrong = true)
            }
            return
        }

        val nextCorrect = prev.correctCount + 1
        val completedAll = nextCorrect >= totalQuestions
        if (!completedAll) {
            val progressState = prev.copy(
                dateKey = today,
                answeredCount = prev.answeredCount + 1,
                correctCount = nextCorrect
            )
            currentMap[user.uid] = progressState
            viewModelScope.launch {
                quizMapAdapter.toJson(currentMap)?.let { repository.saveQuizStatesJson(it) }
                _uiState.update {
                    it.copy(
                        dailyQuizState = progressState,
                        statusBanner = "${s().quizCorrectProgress} (${progressState.correctCount}/$totalQuestions)"
                    )
                }
            }
        } else {
            val expectedReward = resolveQuizRewardForUser(user)
            viewModelScope.launch {
                _uiState.update { it.copy(isLoading = true, errorBanner = null) }
                when (val res = repository.creditQuizReward(today, totalQuestions, totalQuestions, expectedReward, timedOutOrWrong = false)) {
                    is RepoResult.Success -> {
                        val claimedState = prev.copy(
                            dateKey = today,
                            answeredCount = totalQuestions,
                            correctCount = totalQuestions,
                            rewardClaimed = true,
                            lastAttemptAtMs = nowMs
                        )
                        currentMap[user.uid] = claimedState
                        quizMapAdapter.toJson(currentMap)?.let { repository.saveQuizStatesJson(it) }
                        _uiState.update {
                            it.copy(
                                isLoading = false,
                                currentUser = res.data,
                                dailyQuizState = claimedState,
                                lastQuizAttemptAtMs = nowMs,
                                todayQuiz = it.todayQuiz?.copy(alreadyAttemptedToday = true),
                                statusBanner = "$totalQuestions/$totalQuestions — ${s().quizCompletedRewardBanner} (+৳${String.format(Locale.US, "%.2f", expectedReward)})"
                            )
                        }
                    }
                    is RepoResult.Error -> _uiState.update {
                        it.copy(isLoading = false, errorBanner = res.message)
                    }
                }
            }
        }
    }

    fun handleQuizTimeout() {
        val user = _uiState.value.currentUser ?: return
        val prev = _uiState.value.dailyQuizState
        val today = todayDateKey()
        val questions = _uiState.value.dailyQuizQuestions
            .ifEmpty { QuizBank.dailyQuestionsForDate(today, _uiState.value.language) }
        val totalQuestions = questions.size.coerceAtLeast(1)
        if (prev.lockedWrong || prev.rewardClaimed || prev.answeredCount >= totalQuestions) return
        val nowMs = System.currentTimeMillis()
        val currentMap = parseQuizStates(_uiState.value.preferences.quizStatesJson).toMutableMap()
        val nextState = prev.copy(
            dateKey = today,
            answeredCount = prev.answeredCount + 1,
            lockedWrong = true,
            rewardClaimed = false,
            lastAttemptAtMs = nowMs
        )
        currentMap[user.uid] = nextState
        viewModelScope.launch {
            quizMapAdapter.toJson(currentMap)?.let { repository.saveQuizStatesJson(it) }
            _uiState.update { it.copy(dailyQuizState = nextState, lastQuizAttemptAtMs = nowMs) }
            repository.creditQuizReward(today, nextState.correctCount, totalQuestions, 0.0, timedOutOrWrong = true)
            _uiState.update {
                it.copy(errorBanner = s().quizTimeoutLocked)
            }
        }
    }

    fun loadSmmPlatforms() {
        viewModelScope.launch {
            when (val res = repository.fetchSmmPlatforms()) {
                is RepoResult.Success -> _uiState.update { it.copy(smmPlatforms = res.data) }
                is RepoResult.Error -> _uiState.update { it.copy(errorBanner = res.message) }
            }
        }
    }

    fun claimSmmEmail(platformId: String) {
        _uiState.update { it.copy(errorBanner = "SMM Email option has been disabled.") }
    }

    fun submitSmmOrder(platformId: String, credential: String, password: String) {
        submitDynamicSmmOrder(
            platformId = platformId,
            entries = listOf(
                SmmFieldEntry("Credential", credential),
                SmmFieldEntry("Password", password)
            ).filter { it.value.isNotBlank() }
        )
    }

    fun submitDynamicSmmOrder(platformId: String, entries: List<SmmFieldEntry>) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true) }
            val req = SmmOrderSubmitRequest(
                platformId = platformId,
                credential = entries.getOrNull(0)?.value.orEmpty(),
                password = entries.getOrNull(1)?.value.orEmpty(),
                entries = entries
            )
            when (val res = repository.submitSmmOrder(req)) {
                is RepoResult.Success -> {
                    _uiState.update {
                        it.copy(isLoading = false, statusBanner = "SMM submission sent! You can submit again anytime.")
                    }
                    loadSmmPlatforms()
                }
                is RepoResult.Error -> _uiState.update { it.copy(isLoading = false, errorBanner = res.message) }
            }
        }
    }

    fun setJobRegionFilter(region: String) {
        _uiState.update { it.copy(jobRegionFilter = region) }
    }

    fun setJobRateSort(sort: String) {
        _uiState.update { it.copy(jobRateSort = sort) }
    }

    fun setResellRegionFilter(region: String) {
        _uiState.update { it.copy(resellRegionFilter = region) }
    }

    fun createMicroJobWithUploads(
        title: String,
        description: String,
        categoryId: String,
        thumbnailUris: List<Uri>,
        pricePerSlot: Double,
        totalSlots: Int,
        regionType: String = "LOCAL",
        categoryName: String = "",
        proofFields: List<MicroJobProofField> = emptyList()
    ) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorBanner = null) }
            val uploadedUrls = mutableListOf<String>()
            for (uri in thumbnailUris.take(5)) {
                val up = repository.uploadUriToR2(uri, "jobs")
                if (up is RepoResult.Success) uploadedUrls.add(up.data)
            }
            val req = CreateMicroJobRequest(
                title = title,
                description = description,
                categoryId = categoryId,
                categoryName = categoryName.ifBlank { categoryId },
                thumbnails = uploadedUrls,
                proofFields = proofFields,
                pricePerSlotBdt = pricePerSlot,
                totalSlots = totalSlots,
                regionType = regionType
            )
            when (val res = repository.createMicroJob(req)) {
                is RepoResult.Success -> {
                    _uiState.update {
                        it.copy(isLoading = false, statusBanner = "Micro job posted (+10% platform fee applied).")
                    }
                    loadUserFeeds()
                    loadUserPostedJobs()
                    if (_uiState.value.currentUser?.role == UserRole.PUBLISHER) {
                        loadPublisherDashboard()
                    }
                }
                is RepoResult.Error -> _uiState.update { it.copy(isLoading = false, errorBanner = res.message) }
            }
        }
    }

    fun submitMicroJobProof(
        jobId: String,
        proofText: String,
        proofUri: Uri?,
        proofEntries: List<MicroJobProofEntry> = emptyList()
    ) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true) }
            var mediaUrl: String? = null
            if (proofUri != null) {
                val up = repository.uploadUriToR2(proofUri, "job_proofs")
                if (up is RepoResult.Success) mediaUrl = up.data
            }
            when (val res = repository.submitMicroJob(JobSubmissionRequest(jobId, proofText, mediaUrl, proofEntries))) {
                is RepoResult.Success -> _uiState.update {
                    it.copy(isLoading = false, statusBanner = "Job proof submitted for review.")
                }
                is RepoResult.Error -> _uiState.update { it.copy(isLoading = false, errorBanner = res.message) }
            }
        }
    }

    fun loadUserPostedJobs() {
        viewModelScope.launch {
            when (val res = repository.fetchPostedJobSubmissions()) {
                is RepoResult.Success -> _uiState.update { it.copy(userPostedJobs = res.data) }
                is RepoResult.Error -> Unit
            }
        }
    }

    fun reviewUserPostedJobSubmission(submissionId: String, status: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true) }
            when (val res = repository.reviewPostedJobSubmission(submissionId, status)) {
                is RepoResult.Success -> {
                    _uiState.update { it.copy(isLoading = false, statusBanner = "Job submission $status") }
                    loadUserPostedJobs()
                    refreshSessionData()
                }
                is RepoResult.Error -> _uiState.update { it.copy(isLoading = false, errorBanner = res.message) }
            }
        }
    }

    fun submitMobileRecharge(operatorName: String, mobileNumber: String, amountBdt: Double, driveOfferId: String? = null) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true) }
            when (val res = repository.submitMobileRecharge(RechargeSubmitRequest(operatorName, mobileNumber, amountBdt, driveOfferId))) {
                is RepoResult.Success -> _uiState.update {
                    it.copy(isLoading = false, currentUser = res.data, statusBanner = s().rechargeSubmittedBanner)
                }
                is RepoResult.Error -> _uiState.update { it.copy(isLoading = false, errorBanner = res.message) }
            }
        }
    }

    fun submitGameTopUp(gameName: String, packageId: String, playerUid: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true) }
            when (val res = repository.submitGameTopUp(TopUpSubmitRequest(gameName, packageId, playerUid))) {
                is RepoResult.Success -> _uiState.update {
                    it.copy(isLoading = false, currentUser = res.data, statusBanner = s().topUpSubmittedBanner)
                }
                is RepoResult.Error -> _uiState.update { it.copy(isLoading = false, errorBanner = res.message) }
            }
        }
    }

    fun searchReselling(category: String? = null, code: String? = null) {
        viewModelScope.launch {
            when (val res = repository.fetchResellingFeed(category, code)) {
                is RepoResult.Success -> _uiState.update { it.copy(resellingFeed = res.data) }
                is RepoResult.Error -> _uiState.update { it.copy(errorBanner = res.message) }
            }
        }
    }

    fun placeResellOrder(
        product: ResellProduct,
        name: String,
        mobile: String,
        address: String,
        email: String?,
        customerVillage: String = "",
        customerUpazila: String = "",
        customerDistrict: String = "",
        customerDivision: String = "",
        customerCountry: String = "",
        customerGender: String = "",
        selectedVariants: List<SmmFieldEntry> = emptyList()
    ) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true) }
            val req = ResellOrderRequest(
                productId = product.id,
                customerName = name,
                customerMobile = mobile,
                customerAddress = address,
                customerEmail = email?.takeIf { it.isNotBlank() },
                customerVillage = customerVillage,
                customerUpazila = customerUpazila,
                customerDistrict = customerDistrict,
                customerDivision = customerDivision,
                customerCountry = customerCountry,
                customerGender = customerGender,
                selectedVariants = selectedVariants
            )
            when (val res = repository.placeResellOrder(req)) {
                is RepoResult.Success -> {
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            statusBanner = "${s().resellOrderPlacedBanner} (${product.resellPriceBdt.toInt()} BDT)"
                        )
                    }
                    refreshSessionData()
                    loadResellOrders()
                }
                is RepoResult.Error -> _uiState.update { it.copy(isLoading = false, errorBanner = res.message) }
            }
        }
    }

    fun loadPublisherChat(buyerUid: String, publisherUid: String) {
        viewModelScope.launch {
            when (val res = repository.fetchPublisherChat(buyerUid, publisherUid)) {
                is RepoResult.Success -> _uiState.update { it.copy(activePublisherChatMessages = res.data) }
                is RepoResult.Error -> _uiState.update { it.copy(errorBanner = res.message) }
            }
        }
    }

    fun sendPublisherChatText(buyerUid: String, publisherUid: String, contextId: String = "", text: String) {
        if (text.isBlank()) return
        viewModelScope.launch {
            val req = SendPublisherChatRequest(
                buyerUid = buyerUid,
                publisherUid = publisherUid,
                contextId = contextId,
                messageType = "TEXT",
                content = text.trim()
            )
            when (val res = repository.sendPublisherChat(req)) {
                is RepoResult.Success -> _uiState.update {
                    it.copy(activePublisherChatMessages = it.activePublisherChatMessages + res.data)
                }
                is RepoResult.Error -> _uiState.update { it.copy(errorBanner = res.message) }
            }
        }
    }

    fun sendPublisherChatVoice(
        buyerUid: String,
        publisherUid: String,
        contextId: String = "",
        audioFile: File,
        durationSec: Int
    ) {
        viewModelScope.launch {
            _uiState.update { it.copy(statusBanner = "Sending voice note...") }
            when (val up = repository.uploadFileToR2(audioFile, "audio/mp4", "publisher_chat_voice")) {
                is RepoResult.Success -> {
                    val req = SendPublisherChatRequest(
                        buyerUid = buyerUid,
                        publisherUid = publisherUid,
                        contextId = contextId,
                        messageType = "VOICE",
                        content = up.data,
                        voiceDurationSec = durationSec.coerceAtLeast(1)
                    )
                    when (val res = repository.sendPublisherChat(req)) {
                        is RepoResult.Success -> _uiState.update {
                            it.copy(activePublisherChatMessages = it.activePublisherChatMessages + res.data, statusBanner = null)
                        }
                        is RepoResult.Error -> _uiState.update { it.copy(errorBanner = res.message, statusBanner = null) }
                    }
                }
                is RepoResult.Error -> _uiState.update { it.copy(errorBanner = up.message, statusBanner = null) }
            }
            runCatching { audioFile.delete() }
        }
    }

    fun loadResellOrders() {
        viewModelScope.launch {
            when (val res = repository.fetchMyResellOrders()) {
                is RepoResult.Success -> _uiState.update { it.copy(myResellOrders = res.data) }
                is RepoResult.Error -> Unit
            }
        }
    }

    fun toggleFavoriteProduct(product: ResellProduct, saved: Boolean) {
        viewModelScope.launch { repository.toggleFavorite(product, saved) }
    }

    fun updateProfile(address: String, gender: String, age: Int, country: String, nid: String?, fatherName: String?, newPhotoUri: Uri?) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true) }
            var photoUrl = _uiState.value.currentUser?.profilePhotoUrl
            if (newPhotoUri != null) {
                when (val up = repository.uploadUriToR2(newPhotoUri, "avatars")) {
                    is RepoResult.Success -> photoUrl = up.data
                    is RepoResult.Error -> {
                        _uiState.update { it.copy(isLoading = false, errorBanner = up.message) }
                        return@launch
                    }
                }
            }
            val req = UpdateProfileRequest(address, gender, age, country, nid, fatherName, photoUrl)
            when (val res = repository.updateProfile(req)) {
                is RepoResult.Success -> _uiState.update {
                    it.copy(isLoading = false, currentUser = res.data, statusBanner = "Profile updated.")
                }
                is RepoResult.Error -> _uiState.update { it.copy(isLoading = false, errorBanner = res.message) }
            }
        }
    }

    fun updatePin(oldPin: String, newPin: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true) }
            when (val res = repository.updatePin(UpdatePinRequest(oldPin, newPin))) {
                is RepoResult.Success -> {
                    sessionVerifiedPin = newPin.trim()
                    val user = _uiState.value.currentUser
                    if (user != null && _uiState.value.isCurrentUserBiometricEnabled) {
                        BiometricAuthManager.encryptPin(newPin.trim())?.let { enc ->
                            repository.setBiometricEnrollment(user.uid, user.name, user.profilePhotoUrl, enc)
                        }
                    }
                    _uiState.update { it.copy(isLoading = false, statusBanner = "PIN updated.") }
                }
                is RepoResult.Error -> _uiState.update { it.copy(isLoading = false, errorBanner = res.message) }
            }
        }
    }

    fun toggleUserTotp(secretBase32: String?, code: String?, enable: Boolean) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorBanner = null) }
            when (val res = repository.toggleUserTotp(secretBase32, code, enable)) {
                is RepoResult.Success -> _uiState.update {
                    it.copy(
                        isLoading = false,
                        currentUser = res.data,
                        statusBanner = res.message ?: if (enable) "2FA enabled." else "2FA disabled."
                    )
                }
                is RepoResult.Error -> _uiState.update { it.copy(isLoading = false, errorBanner = res.message) }
            }
        }
    }

    fun submitSupportOrReport(type: String, title: String, desc: String, telegram: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true) }
            when (val res = repository.submitSupportOrReport(SupportOrReportRequest(type, title, desc, telegram))) {
                is RepoResult.Success -> _uiState.update {
                    it.copy(isLoading = false, statusBanner = "$type ticket submitted! Our team will reach out on Telegram.")
                }
                is RepoResult.Error -> _uiState.update { it.copy(isLoading = false, errorBanner = res.message) }
            }
        }
    }

    fun submitFeedback(stars: Int, comment: String) {
        viewModelScope.launch {
            when (val res = repository.submitFeedback(stars, comment)) {
                is RepoResult.Success -> _uiState.update { it.copy(statusBanner = "Thank you for your $stars-star feedback!") }
                is RepoResult.Error -> _uiState.update { it.copy(errorBanner = res.message) }
            }
        }
    }

    fun logout() {
        sessionVerifiedPin = null
        viewModelScope.launch {
            AudioPlayerManager.stopAll()
            sfuManager.endCall()
            repository.logout()
            prefsRepo.setPremiumCustomization("Winterlands", "Obsidian")
            prefsRepo.setCustomFontStyle("Roboto")
            _uiState.update {
                it.copy(
                    currentUser = null,
                    moderatorDashboard = null,
                    publisherDashboard = null,
                    transactions = emptyList(),
                    referrals = null,
                    myResellOrders = emptyList(),
                    activeGroupMessages = emptyList(),
                    activeGroupInfo = null,
                    incomingSfuCall = null,
                    incomingP2pCall = null,
                    activePeerLookup = null,
                    pendingUserPostLoginLocationUid = null,
                    myKycStatus = "NONE",
                    myKycRequest = null,
                    uniqueUidCheck = null,
                    activeP2pOrder = null,
                    activeP2pMessages = emptyList(),
                    p2pReleasedPopupOrder = null,
                    blockedUsersRemote = emptyList(),
                    myAutoPayRequests = emptyList(),
                    statusBanner = "Logged out safely."
                )
            }
        }
    }

    fun switchSavedAccount(entry: SavedAccountEntry) {
        sessionVerifiedPin = null
        viewModelScope.launch {
            AudioPlayerManager.stopAll()
            sfuManager.endCall()
            repository.switchToSavedAccount(entry)
            prefsRepo.setPremiumCustomization("Winterlands", "Obsidian")
            prefsRepo.setCustomFontStyle("Roboto")
            _uiState.update {
                it.copy(
                    moderatorDashboard = null,
                    publisherDashboard = null,
                    transactions = emptyList(),
                    referrals = null,
                    myResellOrders = emptyList(),
                    activeGroupMessages = emptyList(),
                    activeGroupInfo = null,
                    activeP2pOrder = null,
                    activeP2pMessages = emptyList(),
                    p2pReleasedPopupOrder = null,
                    myP2pOrders = emptyList(),
                    p2pSellerSummary = P2pSellerSummary(),
                    blockedUsersRemote = emptyList(),
                    myAutoPayRequests = emptyList(),
                    pendingUserPostLoginLocationUid = null,
                    statusBanner = "Switched account (${entry.name})"
                )
            }
            refreshSessionData()
        }
    }

    fun removeSavedAccount(uid: String) {
        viewModelScope.launch {
            repository.removeSavedAccount(uid)
        }
    }

    fun deleteAccount(pin: String) {
        val deletedUid = _uiState.value.currentUser?.uid
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true) }
            when (val res = repository.deleteAccount(pin)) {
                is RepoResult.Success -> {
                    sessionVerifiedPin = null
                    if (!deletedUid.isNullOrBlank()) {
                        repository.removeBiometricEnrollment(deletedUid)
                    }
                    AudioPlayerManager.stopAll()
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            currentUser = null,
                            moderatorDashboard = null,
                            publisherDashboard = null,
                            transactions = emptyList(),
                            referrals = null,
                            myResellOrders = emptyList(),
                            activeGroupMessages = emptyList(),
                            activeGroupInfo = null,
                            activeP2pOrder = null,
                            activeP2pMessages = emptyList(),
                            p2pReleasedPopupOrder = null,
                            myP2pOrders = emptyList(),
                            p2pSellerSummary = P2pSellerSummary(),
                            blockedUsersRemote = emptyList(),
                            myAutoPayRequests = emptyList(),
                            pendingUserPostLoginLocationUid = null,
                            statusBanner = "Account deleted permanently."
                        )
                    }
                }
                is RepoResult.Error -> _uiState.update { it.copy(isLoading = false, errorBanner = res.message) }
            }
        }
    }

    // --- Feed, Audio, Notifications, Update Popup ---
    fun loadFeedPosts() {
        viewModelScope.launch {
            when (val res = repository.fetchFeedPosts()) {
                is RepoResult.Success -> _uiState.update { it.copy(feedPosts = res.data) }
                is RepoResult.Error -> Unit
            }
        }
    }

    fun loadAudioCatalog() {
        viewModelScope.launch {
            when (val res = repository.fetchAudioCatalog()) {
                is RepoResult.Success -> _uiState.update { it.copy(audioTracks = res.data) }
                is RepoResult.Error -> Unit
            }
        }
    }

    fun setBgmSettings(enabled: Boolean, track: AudioTrackItem?) {
        val me = _uiState.value.currentUser
        val hasPremium = me != null && me.activePlan == PlanTier.PREMIUM && !me.planExpired
        if (!hasPremium && enabled) {
            _uiState.update { it.copy(errorBanner = s().bgmPremiumOnly) }
            return
        }
        viewModelScope.launch {
            val url = track?.audioUrl ?: _uiState.value.preferences.selectedBgmUrl
            val title = track?.title ?: _uiState.value.preferences.selectedBgmTitle
            repository.setBgmSettings(enabled, url, title)
            _uiState.update {
                it.copy(statusBanner = if (enabled) s().bgmEnabledBanner else s().bgmDisabledBanner)
            }
        }
    }

    fun selectCallerTune(track: AudioTrackItem?) {
        val me = _uiState.value.currentUser
        val hasPremium = me != null && me.activePlan == PlanTier.PREMIUM && !me.planExpired
        if (!hasPremium) {
            _uiState.update { it.copy(errorBanner = s().callerTunePremiumOnly) }
            return
        }
        viewModelScope.launch {
            when (val res = repository.setCallerTune(track?.audioUrl)) {
                is RepoResult.Success -> _uiState.update {
                    it.copy(
                        currentUser = res.data,
                        statusBanner = if (track != null) "${s().callerTuneSetBanner} ${track.title}" else s().callerTuneRemovedBanner
                    )
                }
                is RepoResult.Error -> _uiState.update { it.copy(errorBanner = res.message) }
            }
        }
    }

    fun loadNotifications() {
        viewModelScope.launch {
            when (val res = repository.fetchNotifications()) {
                is RepoResult.Success -> _uiState.update {
                    it.copy(
                        notifications = res.data,
                        unreadNotificationCount = res.data.count { n -> !n.isRead }
                    )
                }
                is RepoResult.Error -> Unit
            }
        }
    }

    fun markNotificationsRead() {
        viewModelScope.launch {
            when (repository.markNotificationsRead()) {
                is RepoResult.Success -> _uiState.update {
                    it.copy(
                        unreadNotificationCount = 0,
                        notifications = it.notifications.map { n -> n.copy(isRead = true) }
                    )
                }
                is RepoResult.Error -> Unit
            }
        }
    }

    fun dismissAppUpdatePopup() {
        _uiState.update { it.copy(showUpdatePopupDialog = false) }
    }

    // --- Publisher Operations ---
    fun loadPublisherDashboard() {
        viewModelScope.launch {
            when (val res = repository.fetchPublisherDashboard()) {
                is RepoResult.Success -> _uiState.update {
                    it.copy(publisherDashboard = res.data, currentUser = res.data.profile)
                }
                is RepoResult.Error -> Unit
            }
        }
    }

    fun loadPublisherChats() {
        viewModelScope.launch {
            when (val res = repository.fetchPublisherChats()) {
                is RepoResult.Success -> _uiState.update { it.copy(publisherChats = res.data) }
                is RepoResult.Error -> Unit
            }
        }
    }

    fun createAdCampaign(title: String, mediaUri: Uri?, isVideo: Boolean, pkg: AdPackageOption, targetUrl: String? = null) {
        createAdCampaignByCode(title, mediaUri, isVideo, pkg.name, targetUrl)
    }

    fun createAdCampaignByCode(title: String, mediaUri: Uri?, isVideo: Boolean, packageCode: String, targetUrl: String? = null) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true) }
            val uri = mediaUri ?: run {
                _uiState.update { it.copy(isLoading = false, errorBanner = "Please select a banner image or video.") }
                return@launch
            }
            val up = repository.uploadUriToR2(uri, "ads")
            if (up !is RepoResult.Success) {
                _uiState.update { it.copy(isLoading = false, errorBanner = (up as RepoResult.Error).message) }
                return@launch
            }
            val req = CreateAdCampaignRequest(
                title = title,
                mediaUrl = up.data,
                isVideo = isVideo,
                packageCode = packageCode,
                targetUrl = targetUrl?.trim()?.takeIf { it.isNotBlank() }
            )
            when (val res = repository.createAdCampaign(req)) {
                is RepoResult.Success -> {
                    _uiState.update { it.copy(isLoading = false, statusBanner = "Ad campaign submitted for approval.") }
                    loadPublisherDashboard()
                }
                is RepoResult.Error -> _uiState.update { it.copy(isLoading = false, errorBanner = res.message) }
            }
        }
    }

    fun createProductPost(
        title: String,
        description: String,
        category: String,
        imageUris: List<Uri>,
        stockSlots: Int,
        adminPriceBdt: Double,
        resellPriceBdt: Double,
        variants: List<ProductVariantBox> = emptyList(),
        regionType: String = "LOCAL"
    ) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true) }
            val urls = mutableListOf<String>()
            for (u in imageUris.take(7)) {
                val up = repository.uploadUriToR2(u, "products")
                if (up is RepoResult.Success) urls.add(up.data)
            }
            val fee = FleearnDomainEngine.calculateProductPlacementFee(adminPriceBdt)
            val req = CreateProductPostRequest(
                title = title,
                description = description,
                category = category,
                images = urls,
                variants = variants,
                stockSlots = stockSlots,
                adminPriceBdt = adminPriceBdt,
                resellPriceBdt = resellPriceBdt,
                regionType = regionType
            )
            when (val res = repository.createProductPost(req)) {
                is RepoResult.Success -> {
                    _uiState.update { it.copy(isLoading = false, statusBanner = "Product posted (${String.format("%.2f", fee)} BDT 10% placement fee applied).") }
                    loadPublisherDashboard()
                }
                is RepoResult.Error -> _uiState.update { it.copy(isLoading = false, errorBanner = res.message) }
            }
        }
    }

    fun publisherReviewJobSubmission(submissionId: String, status: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true) }
            when (val res = repository.reviewPublisherJobSubmission(submissionId, status)) {
                is RepoResult.Success -> {
                    _uiState.update { it.copy(isLoading = false, statusBanner = "Job submission $status") }
                    loadPublisherDashboard()
                }
                is RepoResult.Error -> _uiState.update { it.copy(isLoading = false, errorBanner = res.message) }
            }
        }
    }

    fun publisherConfirmResellOrder(orderId: String, status: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true) }
            when (val res = repository.confirmPublisherResellOrder(orderId, status)) {
                is RepoResult.Success -> {
                    _uiState.update { it.copy(isLoading = false, statusBanner = "Resell order $status") }
                    loadPublisherDashboard()
                }
                is RepoResult.Error -> _uiState.update { it.copy(isLoading = false, errorBanner = res.message) }
            }
        }
    }

    // --- Discover E2E, Groups & Calls ---
    fun lookupPeerForDiscover(uid: String) {
        val trimmed = uid.trim()
        if (trimmed.isBlank()) {
            _uiState.update { it.copy(activePeerLookup = null) }
            return
        }
        viewModelScope.launch {
            when (val res = repository.lookupPeer(trimmed)) {
                is RepoResult.Success -> _uiState.update { it.copy(activePeerLookup = res.data) }
                is RepoResult.Error -> _uiState.update { it.copy(activePeerLookup = null, errorBanner = res.message) }
            }
        }
    }

    fun loadDiscoverGroups(code5: String? = null) {
        viewModelScope.launch {
            when (val res = repository.fetchDiscoverGroups(code5)) {
                is RepoResult.Success -> _uiState.update { it.copy(discoverGroups = res.data) }
                is RepoResult.Error -> _uiState.update { it.copy(errorBanner = res.message) }
            }
        }
    }

    fun joinDiscoverGroupInbox(groupId: String) {
        viewModelScope.launch {
            repository.addJoinedGroupId(groupId)
            when (val res = repository.joinDiscoverGroup(groupId)) {
                is RepoResult.Success -> _uiState.update { it.copy(activeGroupInfo = res.data) }
                is RepoResult.Error -> Unit
            }
            loadDiscoverGroups()
        }
    }

    fun leaveDiscoverGroupInbox(groupId: String) {
        viewModelScope.launch {
            repository.removeJoinedGroupId(groupId)
            repository.leaveDiscoverGroup(groupId)
            _uiState.update {
                if (it.activeGroupInfo?.groupId == groupId) it.copy(activeGroupInfo = null) else it
            }
            loadDiscoverGroups()
        }
    }

    fun loadDiscoverGroupInfo(groupId: String) {
        viewModelScope.launch {
            when (val res = repository.fetchDiscoverGroupInfo(groupId)) {
                is RepoResult.Success -> _uiState.update { it.copy(activeGroupInfo = res.data) }
                is RepoResult.Error -> _uiState.update { it.copy(errorBanner = res.message) }
            }
        }
    }

    fun clearDiscoverGroupInfo() {
        _uiState.update { it.copy(activeGroupInfo = null) }
    }

    fun loadDiscoverGroupMessages(groupId: String) {
        viewModelScope.launch {
            when (val res = repository.fetchDiscoverGroupMessages(groupId)) {
                is RepoResult.Success -> _uiState.update { it.copy(activeGroupMessages = res.data) }
                is RepoResult.Error -> _uiState.update { it.copy(errorBanner = res.message) }
            }
        }
    }

    fun sendDiscoverGroupMessage(groupId: String, text: String) {
        val me = _uiState.value.currentUser ?: return
        if (me.activePlan != PlanTier.PREMIUM || me.planExpired) {
            _uiState.update { it.copy(errorBanner = "Discover Group messaging requires an active Premium plan.") }
            return
        }
        viewModelScope.launch {
            when (val res = repository.sendDiscoverGroupMessage(SendGroupMessageRequest(groupId, "TEXT", text.trim()))) {
                is RepoResult.Success -> _uiState.update {
                    it.copy(activeGroupMessages = it.activeGroupMessages + res.data)
                }
                is RepoResult.Error -> _uiState.update { it.copy(errorBanner = res.message) }
            }
        }
    }

    fun sendDiscoverGroupAttachment(groupId: String, uri: Uri, kind: String) {
        val me = _uiState.value.currentUser ?: return
        if (me.activePlan != PlanTier.PREMIUM || me.planExpired) {
            _uiState.update { it.copy(errorBanner = "Group media attachments require an active Premium plan.") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(statusBanner = "Uploading attachment...") }
            val fileName = repository.getDisplayNameFromUri(uri)
            when (val up = repository.uploadUriToR2(uri, "group_media")) {
                is RepoResult.Success -> {
                    val payload = "${up.data}|$fileName"
                    when (val res = repository.sendDiscoverGroupMessage(SendGroupMessageRequest(groupId, kind, payload))) {
                        is RepoResult.Success -> _uiState.update {
                            it.copy(activeGroupMessages = it.activeGroupMessages + res.data, statusBanner = null)
                        }
                        is RepoResult.Error -> _uiState.update { it.copy(errorBanner = res.message, statusBanner = null) }
                    }
                }
                is RepoResult.Error -> _uiState.update { it.copy(errorBanner = up.message, statusBanner = null) }
            }
        }
    }

    fun sendDiscoverGroupVoiceNote(groupId: String, audioFile: File, durationSec: Int) {
        val me = _uiState.value.currentUser ?: return
        if (me.activePlan != PlanTier.PREMIUM || me.planExpired) {
            runCatching { audioFile.delete() }
            _uiState.update { it.copy(errorBanner = "Voice messages require an active Premium plan.") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(statusBanner = "Sending voice note...") }
            when (val up = repository.uploadFileToR2(audioFile, "audio/mp4", "group_voice")) {
                is RepoResult.Success -> {
                    val safeDuration = durationSec.coerceAtLeast(1)
                    val payload = "${up.data}|$safeDuration"
                    when (val res = repository.sendDiscoverGroupMessage(SendGroupMessageRequest(groupId, "VOICE", payload, safeDuration))) {
                        is RepoResult.Success -> _uiState.update {
                            it.copy(activeGroupMessages = it.activeGroupMessages + res.data, statusBanner = null)
                        }
                        is RepoResult.Error -> _uiState.update { it.copy(errorBanner = res.message, statusBanner = null) }
                    }
                }
                is RepoResult.Error -> _uiState.update { it.copy(errorBanner = up.message, statusBanner = null) }
            }
            runCatching { audioFile.delete() }
        }
    }

    fun startDiscoverGroupCall(groupId: String, groupName: String, isVideo: Boolean) {
        val me = _uiState.value.currentUser ?: return
        if (me.activePlan != PlanTier.PREMIUM || me.planExpired) {
            _uiState.update { it.copy(errorBanner = "Group Audio/Video calls require an active Premium plan.") }
            return
        }
        sfuManager.startOrJoinGroupCall(groupId = groupId, groupName = groupName, myUid = me.uid, isVideo = isVideo)
    }

    fun sendDiscoverMessage(peerUid: String, peerName: String, peerPubKey: String, text: String) {
        val me = _uiState.value.currentUser ?: return
        val today = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
        if (me.activePlan != PlanTier.PREMIUM || me.planExpired) {
            _uiState.update { it.copy(errorBanner = "Discover inbox messaging is exclusive to the Premium plan.") }
            return
        }
        viewModelScope.launch {
            when (val res = repository.sendE2EMessage(me.uid, me.name, peerUid, peerName, peerPubKey, text, today)) {
                is RepoResult.Success -> Unit
                is RepoResult.Error -> _uiState.update { it.copy(errorBanner = res.message) }
            }
        }
    }

    fun startDiscoverCall(peerUid: String, peerName: String, isVideo: Boolean) {
        val me = _uiState.value.currentUser ?: return
        if (me.activePlan != PlanTier.PREMIUM || me.planExpired) {
            _uiState.update { it.copy(errorBanner = "Voice and Video calls require an active Premium plan.") }
            return
        }
        sfuManager.startCall(peerUid, peerName, isVideo)
        viewModelScope.launch {
            repository.saveCallLog(
                CallLogEntity(
                    id = "${System.currentTimeMillis()}_$peerUid",
                    peerUid = peerUid,
                    peerName = peerName,
                    isVideo = isVideo,
                    isOutgoing = true,
                    durationSeconds = 0,
                    status = "STARTED",
                    timestampMillis = System.currentTimeMillis()
                )
            )
        }
    }

    fun acceptIncomingP2pCall(callInfo: P2pCallSignalInfo) {
        _uiState.update { it.copy(incomingP2pCall = null) }
        sfuManager.answerIncomingP2pCall(callInfo)
        viewModelScope.launch {
            repository.saveCallLog(
                CallLogEntity(
                    id = callInfo.callId,
                    peerUid = callInfo.callerUid,
                    peerName = callInfo.callerName,
                    isVideo = callInfo.isVideo,
                    isOutgoing = false,
                    durationSeconds = 0,
                    status = "CONNECTED",
                    timestampMillis = System.currentTimeMillis()
                )
            )
        }
    }

    fun declineIncomingP2pCall(callInfo: P2pCallSignalInfo) {
        _uiState.update { it.copy(incomingP2pCall = null) }
        viewModelScope.launch {
            repository.rejectIncomingP2pCall(callInfo.callId)
        }
    }

    fun acceptIncomingCall(callInfo: SfuCallSessionInfo) {
        _uiState.update { it.copy(incomingSfuCall = null) }
        sfuManager.answerIncomingCall(callInfo)
        viewModelScope.launch {
            repository.saveCallLog(
                CallLogEntity(
                    id = callInfo.callId,
                    peerUid = callInfo.callerUid,
                    peerName = callInfo.callerName,
                    isVideo = callInfo.isVideo,
                    isOutgoing = false,
                    durationSeconds = 0,
                    status = "CONNECTED",
                    timestampMillis = System.currentTimeMillis()
                )
            )
        }
    }

    fun declineIncomingCall(callInfo: SfuCallSessionInfo) {
        _uiState.update { it.copy(incomingSfuCall = null) }
        viewModelScope.launch {
            repository.rejectIncomingSfuCall(callInfo.callId)
        }
    }

    fun postStory(mediaUri: Uri?, caption: String) {
        viewModelScope.launch {
            val url = if (mediaUri != null) {
                when (val up = repository.uploadUriToR2(mediaUri, "stories")) {
                    is RepoResult.Success -> up.data
                    is RepoResult.Error -> {
                        _uiState.update { it.copy(errorBanner = up.message) }
                        return@launch
                    }
                }
            } else ""
            when (val res = repository.postStory(url, caption)) {
                is RepoResult.Success -> {
                    _uiState.update { it.copy(statusBanner = "Story published!") }
                    loadUserFeeds()
                }
                is RepoResult.Error -> _uiState.update { it.copy(errorBanner = res.message) }
            }
        }
    }

    fun sendDiscoverAttachment(
        peerUid: String,
        peerName: String,
        peerPubKey: String,
        uri: Uri,
        kind: String // IMAGE, VIDEO, FILE
    ) {
        val me = _uiState.value.currentUser ?: return
        if (me.activePlan != PlanTier.PREMIUM) {
            _uiState.update { it.copy(errorBanner = "Sending photos, videos, and files requires the Premium plan.") }
            return
        }
        val today = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
        viewModelScope.launch {
            _uiState.update { it.copy(statusBanner = "Uploading attachment...") }
            val fileName = repository.getDisplayNameFromUri(uri)
            when (val up = repository.uploadUriToR2(uri, "chat_media")) {
                is RepoResult.Success -> {
                    val payload = "${up.data}|$fileName"
                    when (val res = repository.sendE2EMessage(
                        myUid = me.uid,
                        myName = me.name,
                        peerUid = peerUid,
                        peerName = peerName,
                        peerPublicKeyBase64 = peerPubKey,
                        plaintext = payload,
                        dateKey = today,
                        messageType = kind
                    )) {
                        is RepoResult.Success -> _uiState.update { it.copy(statusBanner = null) }
                        is RepoResult.Error -> _uiState.update { it.copy(errorBanner = res.message, statusBanner = null) }
                    }
                }
                is RepoResult.Error -> _uiState.update { it.copy(errorBanner = up.message, statusBanner = null) }
            }
        }
    }

    fun sendDiscoverVoiceNote(
        peerUid: String,
        peerName: String,
        peerPubKey: String,
        audioFile: File,
        durationSec: Int
    ) {
        val me = _uiState.value.currentUser ?: return
        if (me.activePlan != PlanTier.PREMIUM) {
            runCatching { audioFile.delete() }
            _uiState.update { it.copy(errorBanner = "Voice messages require the Premium plan.") }
            return
        }
        val today = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
        viewModelScope.launch {
            _uiState.update { it.copy(statusBanner = "Sending voice note...") }
            when (val up = repository.uploadFileToR2(audioFile, "audio/mp4", "chat_voice")) {
                is RepoResult.Success -> {
                    val safeDuration = durationSec.coerceAtLeast(1)
                    val payload = "${up.data}|$safeDuration"
                    when (val res = repository.sendE2EMessage(
                        myUid = me.uid,
                        myName = me.name,
                        peerUid = peerUid,
                        peerName = peerName,
                        peerPublicKeyBase64 = peerPubKey,
                        plaintext = payload,
                        dateKey = today,
                        messageType = "VOICE",
                        voiceDurationSec = safeDuration
                    )) {
                        is RepoResult.Success -> _uiState.update { it.copy(statusBanner = null) }
                        is RepoResult.Error -> _uiState.update { it.copy(errorBanner = res.message, statusBanner = null) }
                    }
                }
                is RepoResult.Error -> _uiState.update { it.copy(errorBanner = up.message, statusBanner = null) }
            }
            runCatching { audioFile.delete() }
        }
    }

    fun deleteChatThread(peerUid: String) {
        viewModelScope.launch {
            repository.deleteChatThread(peerUid)
            _uiState.update { it.copy(statusBanner = "Conversation deleted") }
        }
    }

    fun loadBlockedUsersFromServer() {
        viewModelScope.launch {
            when (val res = repository.getBlockedUsers()) {
                is RepoResult.Success -> _uiState.update { it.copy(blockedUsersRemote = res.data) }
                is RepoResult.Error -> Unit
            }
        }
    }

    fun toggleMuteThread(uid: String) {
        viewModelScope.launch {
            val res = repository.toggleMuteChatRemote(uid)
            val nowMuted = if (res is RepoResult.Success) {
                repository.toggleMuteThread(uid)
                res.data.isMuted
            } else {
                repository.toggleMuteThread(uid)
            }
            loadPublisherChats()
            _uiState.update {
                it.copy(statusBanner = if (nowMuted) "Notifications muted for UID $uid" else "Notifications unmuted for UID $uid")
            }
        }
    }

    fun setThreadCustomName(uid: String, customName: String) {
        viewModelScope.launch {
            repository.setThreadCustomName(uid, customName)
            val cleaned = customName.trim()
            _uiState.update {
                it.copy(statusBanner = if (cleaned.isEmpty()) "Custom name reset" else "Renamed to $cleaned")
            }
        }
    }

    fun blockUser(uid: String, name: String) {
        viewModelScope.launch {
            repository.blockUid(uid, name)
            repository.blockUserRemote(uid, name)
            loadBlockedUsersFromServer()
            loadPublisherChats()
            _uiState.update {
                it.copy(
                    activePeerLookup = if (it.activePeerLookup?.uid == uid) {
                        it.activePeerLookup.copy(isBlocked = true, canMessage = false, privacyMessage = "You have blocked this user. Unblock to message.")
                    } else it.activePeerLookup,
                    statusBanner = "Blocked $name ($uid)"
                )
            }
        }
    }

    fun unblockUser(uid: String) {
        viewModelScope.launch {
            repository.unblockUid(uid)
            repository.unblockUserRemote(uid)
            loadBlockedUsersFromServer()
            loadPublisherChats()
            _uiState.update {
                it.copy(
                    activePeerLookup = if (it.activePeerLookup?.uid == uid) {
                        it.activePeerLookup.copy(isBlocked = false, canMessage = !it.activePeerLookup.privacyBlocked)
                    } else it.activePeerLookup,
                    statusBanner = "Unblocked UID $uid"
                )
            }
        }
    }

    // --- Strictly Scoped Moderator Operations ---
    private suspend fun refreshModeratorDashboardNow() {
        when (val res = repository.fetchModeratorDashboard()) {
            is RepoResult.Success -> _uiState.update {
                it.copy(
                    moderatorDashboard = res.data,
                    isModeratorRefreshing = false
                )
            }
            is RepoResult.Error -> _uiState.update {
                it.copy(isModeratorRefreshing = false, errorBanner = res.message)
            }
        }
    }

    fun loadModeratorDashboard(silent: Boolean = false) {
        viewModelScope.launch {
            if (!silent) {
                _uiState.update { it.copy(isModeratorRefreshing = true) }
            }
            refreshModeratorDashboardNow()
        }
    }

    private fun runModeratorSectionAction(
        section: String,
        action: suspend () -> RepoResult<*>,
        onSuccessMessage: (Any?) -> String,
        alsoRefreshFeed: Boolean = false,
        alsoRefreshAudio: Boolean = false,
        alsoRefreshSession: Boolean = false
    ) {
        viewModelScope.launch {
            _uiState.update { it.copy(moderatorBusySection = section, errorBanner = null) }
            when (val res = action()) {
                is RepoResult.Success -> {
                    _uiState.update { it.copy(statusBanner = onSuccessMessage(res.data)) }
                    if (alsoRefreshSession) refreshSessionData()
                    if (alsoRefreshFeed) loadFeedPosts()
                    if (alsoRefreshAudio) loadAudioCatalog()
                    refreshModeratorDashboardNow()
                    _uiState.update { it.copy(moderatorBusySection = null) }
                }
                is RepoResult.Error -> _uiState.update {
                    it.copy(moderatorBusySection = null, errorBanner = res.message)
                }
            }
        }
    }

    fun modReviewJob(id: String, status: String) {
        runModeratorSectionAction(
            section = "OPERATIONS",
            action = { repository.reviewMicroJob(id, status) },
            onSuccessMessage = { "Micro job $status" }
        )
    }

    fun modReviewAd(id: String, status: String) {
        runModeratorSectionAction(
            section = "OPERATIONS",
            action = { repository.reviewAd(id, status) },
            onSuccessMessage = { "Ad $status" }
        )
    }

    fun modReviewProduct(id: String, status: String) {
        runModeratorSectionAction(
            section = "OPERATIONS",
            action = { repository.reviewProduct(id, status) },
            onSuccessMessage = { "Product $status" }
        )
    }

    fun modProcessRechargeOrTopUp(id: String, status: String) {
        runModeratorSectionAction(
            section = "OPERATIONS",
            action = { repository.processRechargeOrTopUp(id, status) },
            onSuccessMessage = { "Request marked $status" }
        )
    }

    fun modReplyTicket(id: String, status: String, reply: String) {
        runModeratorSectionAction(
            section = "TICKETS",
            action = { repository.replyTicketOrReport(id, status, reply) },
            onSuccessMessage = { "Ticket updated" }
        )
    }

    fun upsertMicroJob(req: ModeratorUpsertJobRequest) {
        runModeratorSectionAction(
            section = "JOBS",
            action = { repository.upsertMicroJob(req) },
            onSuccessMessage = { "Micro job saved." }
        )
    }

    fun deleteMicroJob(id: String) {
        runModeratorSectionAction(
            section = "JOBS",
            action = { repository.deleteMicroJob(id) },
            onSuccessMessage = { "Micro job deleted." }
        )
    }

    fun upsertAd(req: ModeratorUpsertAdRequest) {
        runModeratorSectionAction(
            section = "ADS",
            action = { repository.upsertAd(req) },
            onSuccessMessage = { "Ad saved." }
        )
    }

    fun deleteAd(id: String) {
        runModeratorSectionAction(
            section = "ADS",
            action = { repository.deleteAd(id) },
            onSuccessMessage = { "Ad deleted." }
        )
    }

    fun upsertBanner(req: ModeratorUpsertBannerRequest) {
        runModeratorSectionAction(
            section = "BANNERS",
            action = { repository.upsertBanner(req) },
            onSuccessMessage = { "Home banner saved." }
        )
    }

    fun deleteBanner(id: String) {
        runModeratorSectionAction(
            section = "BANNERS",
            action = { repository.deleteBanner(id) },
            onSuccessMessage = { "Home banner deleted." }
        )
    }

    fun upsertProduct(req: ModeratorUpsertProductRequest) {
        runModeratorSectionAction(
            section = "PRODUCTS",
            action = { repository.upsertProduct(req) },
            onSuccessMessage = { "Product saved." }
        )
    }

    fun deleteProduct(id: String) {
        runModeratorSectionAction(
            section = "PRODUCTS",
            action = { repository.deleteProduct(id) },
            onSuccessMessage = { "Product deleted." }
        )
    }

    fun upsertNotice(req: ModeratorUpsertNoticeRequest) {
        runModeratorSectionAction(
            section = "NOTICES",
            action = { repository.upsertNotice(req) },
            onSuccessMessage = { "Notice published." }
        )
    }

    fun deleteNotice(id: String) {
        runModeratorSectionAction(
            section = "NOTICES",
            action = { repository.deleteNotice(id) },
            onSuccessMessage = { "Notice deleted." }
        )
    }

    fun upsertDriveOffer(req: ModeratorUpsertDriveOfferRequest) {
        runModeratorSectionAction(
            section = "DRIVE_OFFERS",
            action = { repository.upsertDriveOffer(req) },
            onSuccessMessage = { "Drive offer saved." }
        )
    }

    fun deleteDriveOffer(id: String) {
        runModeratorSectionAction(
            section = "DRIVE_OFFERS",
            action = { repository.deleteDriveOffer(id) },
            onSuccessMessage = { "Drive offer deleted." }
        )
    }

    fun upsertTopUpPackage(req: ModeratorUpsertTopUpPackageRequest) {
        runModeratorSectionAction(
            section = "GAME_TOPUP",
            action = { repository.upsertTopUpPackage(req) },
            onSuccessMessage = { "TopUp package saved." }
        )
    }

    fun deleteTopUpPackage(id: String) {
        runModeratorSectionAction(
            section = "GAME_TOPUP",
            action = { repository.deleteTopUpPackage(id) },
            onSuccessMessage = { "TopUp package deleted." }
        )
    }

    fun upsertSmmPlatformWithVideo(
        id: String?,
        name: String,
        instructions: String,
        rewardPriceBdt: Double,
        videoUri: Uri?,
        existingVideoUrl: String?,
        credentialFields: List<String>,
        totalSlots: Int = 0,
        emails: List<String> = emptyList()
    ) {
        viewModelScope.launch {
            _uiState.update { it.copy(moderatorBusySection = "SMM", errorBanner = null) }
            var finalVideoUrl = existingVideoUrl?.trim()?.takeIf { it.isNotEmpty() }
            if (videoUri != null) {
                val up = repository.uploadUriToR2(videoUri, "smm_tutorials")
                if (up is RepoResult.Success) {
                    finalVideoUrl = up.data
                } else if (up is RepoResult.Error) {
                    _uiState.update { it.copy(moderatorBusySection = null, errorBanner = up.message) }
                    return@launch
                }
            }
            val req = ModeratorUpsertSmmPlatformRequest(
                id = id,
                name = name,
                instructions = instructions,
                rewardPriceBdt = rewardPriceBdt,
                tutorialVideoUrl = finalVideoUrl,
                credentialFields = credentialFields,
                totalSlots = totalSlots,
                emails = emails
            )
            when (val res = repository.upsertSmmPlatform(req)) {
                is RepoResult.Success -> {
                    _uiState.update { it.copy(statusBanner = "SMM saved.") }
                    refreshSessionData()
                    refreshModeratorDashboardNow()
                    _uiState.update { it.copy(moderatorBusySection = null) }
                }
                is RepoResult.Error -> _uiState.update { it.copy(moderatorBusySection = null, errorBanner = res.message) }
            }
        }
    }

    fun reviewSmmSubmission(id: String, status: String) {
        runModeratorSectionAction(
            section = "SMM",
            action = { repository.reviewSmmSubmission(id, status) },
            onSuccessMessage = { "SMM submission $status!" },
            alsoRefreshSession = true
        )
    }

    fun modReviewTypingSubmission(id: String, status: String) {
        runModeratorSectionAction(
            section = "OPERATIONS",
            action = { repository.reviewTypingSubmission(id, status) },
            onSuccessMessage = { "Typing submission $status!" }
        )
    }

    fun deleteSmmPlatform(id: String) {
        runModeratorSectionAction(
            section = "SMM",
            action = { repository.deleteSmmPlatform(id) },
            onSuccessMessage = { "SMM platform deleted." }
        )
    }

    fun updateSmmSubmissionCode(submissionId: String, code: String) {
        runModeratorSectionAction(
            section = "SMM",
            action = { repository.updateSmmSubmissionCode(submissionId, code) },
            onSuccessMessage = { "SMM submission code saved." }
        )
    }

    fun modUpsertFeedPostWithUpload(
        id: String?,
        title: String,
        body: String,
        mediaType: String,
        mediaUri: Uri?,
        existingMediaUrl: String?
    ) {
        viewModelScope.launch {
            _uiState.update { it.copy(moderatorBusySection = "FEED", errorBanner = null) }
            var finalUrl = existingMediaUrl?.trim()?.takeIf { it.isNotEmpty() }
            if (mediaUri != null && mediaType != "TEXT") {
                val up = repository.uploadUriToR2(mediaUri, "feed_media")
                if (up is RepoResult.Success) {
                    finalUrl = up.data
                } else if (up is RepoResult.Error) {
                    _uiState.update { it.copy(moderatorBusySection = null, errorBanner = up.message) }
                    return@launch
                }
            }
            val req = ModeratorUpsertFeedPostRequest(
                id = id,
                title = title.trim(),
                body = body.trim(),
                mediaType = mediaType,
                mediaUrl = if (mediaType == "TEXT") null else finalUrl
            )
            when (val res = repository.upsertFeedPost(req)) {
                is RepoResult.Success -> {
                    _uiState.update { it.copy(statusBanner = s().feedPostSavedBanner) }
                    loadFeedPosts()
                    refreshModeratorDashboardNow()
                    _uiState.update { it.copy(moderatorBusySection = null) }
                }
                is RepoResult.Error -> _uiState.update { it.copy(moderatorBusySection = null, errorBanner = res.message) }
            }
        }
    }

    fun modDeleteFeedPost(id: String) {
        runModeratorSectionAction(
            section = "FEED",
            action = { repository.deleteFeedPost(id) },
            onSuccessMessage = { s().feedPostDeletedBanner },
            alsoRefreshFeed = true
        )
    }

    fun modUpsertAudioTrackWithUpload(
        id: String?,
        title: String,
        category: String,
        audioUri: Uri?,
        existingAudioUrl: String?
    ) {
        viewModelScope.launch {
            _uiState.update { it.copy(moderatorBusySection = "AUDIO", errorBanner = null) }
            var finalUrl = existingAudioUrl?.trim()?.takeIf { it.isNotEmpty() }
            if (audioUri != null) {
                val up = repository.uploadUriToR2(audioUri, "audio_tracks")
                if (up is RepoResult.Success) {
                    finalUrl = up.data
                } else if (up is RepoResult.Error) {
                    _uiState.update { it.copy(moderatorBusySection = null, errorBanner = up.message) }
                    return@launch
                }
            }
            if (finalUrl.isNullOrBlank()) {
                _uiState.update { it.copy(moderatorBusySection = null, errorBanner = s().audioSelectFileError) }
                return@launch
            }
            val req = ModeratorUpsertAudioTrackRequest(
                id = id,
                title = title.trim(),
                category = category,
                audioUrl = finalUrl
            )
            when (val res = repository.upsertAudioTrack(req)) {
                is RepoResult.Success -> {
                    _uiState.update { it.copy(statusBanner = s().audioTrackSavedBanner) }
                    loadAudioCatalog()
                    refreshModeratorDashboardNow()
                    _uiState.update { it.copy(moderatorBusySection = null) }
                }
                is RepoResult.Error -> _uiState.update { it.copy(moderatorBusySection = null, errorBanner = res.message) }
            }
        }
    }

    fun modDeleteAudioTrack(id: String) {
        runModeratorSectionAction(
            section = "AUDIO",
            action = { repository.deleteAudioTrack(id) },
            onSuccessMessage = { s().audioTrackDeletedBanner },
            alsoRefreshAudio = true
        )
    }

    // --- Winterlands 2026 Actions ---

    fun dismissWinterlandsReceipt() {
        _uiState.update { it.copy(winterlandsReceiptInfo = null) }
    }

    fun loadLocalPaymentBanks() {
        viewModelScope.launch {
            when (val res = repository.getLocalPaymentBanks()) {
                is RepoResult.Success -> _uiState.update { it.copy(localPaymentBanks = res.data) }
                is RepoResult.Error -> Unit
            }
        }
    }

    fun verifyLocalPaymentDeposit(trxId: String, amountBdt: Double, purpose: String = "DEPOSIT") {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorBanner = null) }
            when (val res = repository.verifyLocalPayment(trxId, amountBdt, purpose)) {
                is RepoResult.Success -> {
                    val nowFmt = java.text.SimpleDateFormat("dd MMM yyyy, hh:mm a", java.util.Locale.ENGLISH).format(java.util.Date())
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            currentUser = res.data.profile,
                            statusBanner = res.message,
                            winterlandsReceiptInfo = VerifiedWelcomeInfo(
                                userName = res.data.profile.name,
                                uid = res.data.profile.uid,
                                planName = "$purpose (${res.data.provider})",
                                purchasedAtFormatted = nowFmt,
                                planPriceBdt = res.data.creditedBdt,
                                netPaidBdt = res.data.totalPaidBdt,
                                expiresAtFormatted = "TrxID: ${res.data.trxId}"
                            )
                        )
                    }
                }
                is RepoResult.Error -> _uiState.update { it.copy(isLoading = false, errorBanner = res.message) }
            }
        }
    }

    fun loadMyKyc() {
        viewModelScope.launch {
            when (val res = repository.getMyKyc()) {
                is RepoResult.Success -> _uiState.update { it.copy(myKycStatus = res.data.kycStatus, myKycRequest = res.data.request) }
                is RepoResult.Error -> Unit
            }
        }
    }

    fun uploadWinterlandsMedia(uri: Uri, folder: String, isVideo: Boolean = false, onUploaded: (String) -> Unit) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorBanner = null) }
            when (val res = repository.uploadUriToR2(uri, folder)) {
                is RepoResult.Success -> {
                    _uiState.update { it.copy(isLoading = false) }
                    onUploaded(res.data)
                }
                is RepoResult.Error -> _uiState.update { it.copy(isLoading = false, errorBanner = res.message) }
            }
        }
    }

    fun submitKyc(docType: String, frontUrl: String, backUrl: String, selfieUrl: String, otpPhone: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorBanner = null) }
            when (val res = repository.submitKyc(KycSubmitRequest(docType, frontUrl, backUrl, selfieUrl, otpPhone))) {
                is RepoResult.Success -> {
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            myKycStatus = "PENDING",
                            myKycRequest = res.data,
                            statusBanner = res.message ?: "KYC is waiting for approval, Once Approved you will notified. N:B - please Verify OTP for confirmation"
                        )
                    }
                    refreshSessionData()
                }
                is RepoResult.Error -> _uiState.update { it.copy(isLoading = false, errorBanner = res.message) }
            }
        }
    }

    fun verifyKycOtp(otpCode: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorBanner = null) }
            when (val res = repository.verifyKycOtp(otpCode)) {
                is RepoResult.Success -> _uiState.update {
                    it.copy(
                        isLoading = false,
                        currentUser = res.data,
                        myKycStatus = "VERIFIED",
                        statusBanner = "KYC verified successfully!"
                    )
                }
                is RepoResult.Error -> _uiState.update { it.copy(isLoading = false, errorBanner = res.message) }
            }
        }
    }

    fun checkUniqueUid(candidate: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorBanner = null) }
            when (val res = repository.checkUniqueUid(candidate)) {
                is RepoResult.Success -> _uiState.update { it.copy(isLoading = false, uniqueUidCheck = res.data) }
                is RepoResult.Error -> _uiState.update { it.copy(isLoading = false, errorBanner = res.message) }
            }
        }
    }

    fun purchaseUniqueUid(newUid: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorBanner = null) }
            when (val res = repository.purchaseUniqueUid(newUid)) {
                is RepoResult.Success -> _uiState.update {
                    it.copy(
                        isLoading = false,
                        currentUser = res.data,
                        uniqueUidCheck = null,
                        statusBanner = "Congratulations! Your new UID is ${res.data.uid}."
                    )
                }
                is RepoResult.Error -> _uiState.update { it.copy(isLoading = false, errorBanner = res.message) }
            }
        }
    }

    fun loadFreelanceHub(query: String? = null) {
        viewModelScope.launch {
            when (val r = repository.getFreelanceGigs(query)) {
                is RepoResult.Success -> _uiState.update { it.copy(freelanceGigs = r.data) }
                is RepoResult.Error -> Unit
            }
            when (val r = repository.getMyFreelanceGigs()) {
                is RepoResult.Success -> _uiState.update { it.copy(myFreelanceGigs = r.data) }
                is RepoResult.Error -> Unit
            }
            when (val r = repository.getMyFreelanceOrders()) {
                is RepoResult.Success -> _uiState.update { it.copy(myFreelanceOrders = r.data) }
                is RepoResult.Error -> Unit
            }
        }
    }

    fun createFreelanceGig(title: String, desc: String, category: String, priceBdt: Double, deliveryDays: Int, thumbUrl: String?) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorBanner = null) }
            when (val res = repository.createFreelanceGig(CreateFreelanceGigRequest(title, desc, category, priceBdt, deliveryDays, thumbUrl))) {
                is RepoResult.Success -> {
                    _uiState.update { it.copy(isLoading = false, statusBanner = "Gig published!") }
                    loadFreelanceHub()
                }
                is RepoResult.Error -> _uiState.update { it.copy(isLoading = false, errorBanner = res.message) }
            }
        }
    }

    fun deleteFreelanceGig(id: String) {
        viewModelScope.launch {
            when (val res = repository.deleteFreelanceGig(id)) {
                is RepoResult.Success -> loadFreelanceHub()
                is RepoResult.Error -> _uiState.update { it.copy(errorBanner = res.message) }
            }
        }
    }

    fun orderFreelanceGig(gigId: String, requirements: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorBanner = null) }
            when (val res = repository.createFreelanceOrder(gigId, requirements)) {
                is RepoResult.Success -> {
                    _uiState.update { it.copy(isLoading = false, statusBanner = "Order placed! Escrow balance safely locked.") }
                    loadFreelanceHub()
                    refreshSessionData()
                }
                is RepoResult.Error -> _uiState.update { it.copy(isLoading = false, errorBanner = res.message) }
            }
        }
    }

    fun deliverFreelanceOrder(orderId: String, note: String) {
        viewModelScope.launch {
            when (val res = repository.deliverFreelanceOrder(orderId, note)) {
                is RepoResult.Success -> {
                    _uiState.update { it.copy(statusBanner = "Order delivered!") }
                    loadFreelanceHub()
                }
                is RepoResult.Error -> _uiState.update { it.copy(errorBanner = res.message) }
            }
        }
    }

    fun receiveFreelanceOrder(orderId: String) {
        viewModelScope.launch {
            when (val res = repository.receiveFreelanceOrder(orderId)) {
                is RepoResult.Success -> {
                    _uiState.update { it.copy(currentUser = res.data, statusBanner = "Order received! Escrow released to freelancer.") }
                    loadFreelanceHub()
                }
                is RepoResult.Error -> _uiState.update { it.copy(errorBanner = res.message) }
            }
        }
    }

    fun loadCoursesHub(query: String? = null) {
        viewModelScope.launch {
            when (val r = repository.getCourses(query)) {
                is RepoResult.Success -> _uiState.update { it.copy(courses = r.data) }
                is RepoResult.Error -> Unit
            }
            when (val r = repository.getMyCourses()) {
                is RepoResult.Success -> _uiState.update { it.copy(myCourses = r.data) }
                is RepoResult.Error -> Unit
            }
        }
    }

    fun createCourse(title: String, desc: String, videoUrl: String, thumbUrl: String?, priceBdt: Double) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorBanner = null) }
            when (val res = repository.createCourse(CreateCourseRequest(title, desc, videoUrl, thumbUrl, priceBdt))) {
                is RepoResult.Success -> {
                    _uiState.update { it.copy(isLoading = false, statusBanner = "Course published!") }
                    loadCoursesHub()
                }
                is RepoResult.Error -> _uiState.update { it.copy(isLoading = false, errorBanner = res.message) }
            }
        }
    }

    fun purchaseCourse(courseId: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorBanner = null) }
            when (val res = repository.purchaseCourse(courseId)) {
                is RepoResult.Success -> {
                    _uiState.update { it.copy(isLoading = false, statusBanner = "Course unlocked!") }
                    loadCoursesHub()
                    refreshSessionData()
                }
                is RepoResult.Error -> _uiState.update { it.copy(isLoading = false, errorBanner = res.message) }
            }
        }
    }

    fun deleteCourse(id: String) {
        viewModelScope.launch {
            when (val res = repository.deleteCourse(id)) {
                is RepoResult.Success -> loadCoursesHub()
                is RepoResult.Error -> _uiState.update { it.copy(errorBanner = res.message) }
            }
        }
    }

    fun modReviewRoasting(id: String, status: String) {
        runModeratorSectionAction(
            section = "ROASTING",
            action = { repository.reviewRoasting(id, status) },
            onSuccessMessage = { "Roasting submission $status!" }
        )
    }

    // --- User Payment Requests (Local Checkout) ---
    fun loadMyAutoPayRequests() {
        viewModelScope.launch {
            when (val res = repository.getMyAutoPayRequests()) {
                is RepoResult.Success -> _uiState.update { it.copy(myAutoPayRequests = res.data) }
                is RepoResult.Error -> Unit
            }
        }
    }

    fun submitAutoPayPaymentRequest(
        method: String,
        amountBdt: Double,
        senderMobile: String,
        trxId: String,
        purpose: String = "DEPOSIT"
    ) {
        val cleanTrx = trxId.trim().uppercase()
        val cleanSender = senderMobile.trim()
        if (amountBdt <= 0.0) {
            showMessage("Please enter a valid positive amount.")
            return
        }
        if (cleanTrx.length < 6) {
            showMessage("Please enter a valid Transaction ID (at least 6 characters).")
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isAutoPayBusy = true, isLoading = true, errorBanner = null) }
            val req = AutoPaySubmitRequest(
                method = method.trim().uppercase(),
                amountBdt = amountBdt,
                senderMobile = cleanSender,
                trxId = cleanTrx,
                purpose = purpose
            )
            when (val res = repository.submitAutoPayRequest(req)) {
                is RepoResult.Success -> {
                    val payload = res.data
                    val nowFmt = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.ENGLISH).format(Date())
                    _uiState.update { st ->
                        val updatedList = listOf(payload.request) + st.myAutoPayRequests.filterNot { it.id == payload.request.id }
                        st.copy(
                            isAutoPayBusy = false,
                            isLoading = false,
                            currentUser = payload.profile ?: st.currentUser,
                            myAutoPayRequests = updatedList,
                            statusBanner = res.message ?: if (payload.verified) "Payment verified automatically!" else "Payment request submitted (PENDING).",
                            winterlandsReceiptInfo = if (payload.verified && payload.profile != null) {
                                VerifiedWelcomeInfo(
                                    userName = payload.profile.name,
                                    uid = payload.profile.uid,
                                    planName = "$purpose (${payload.request.method})",
                                    purchasedAtFormatted = nowFmt,
                                    planPriceBdt = payload.request.creditedBdt,
                                    netPaidBdt = payload.request.expectedTotalBdt,
                                    expiresAtFormatted = "TrxID: ${payload.request.trxId}"
                                )
                            } else st.winterlandsReceiptInfo
                        )
                    }
                    if (payload.verified) {
                        refreshSessionData()
                    }
                }
                is RepoResult.Error -> {
                    _uiState.update { it.copy(isAutoPayBusy = false, isLoading = false, errorBanner = res.message) }
                }
            }
        }
    }

    // --- 2-Hour Daily Activity Goal Tracker ---
    private var unsyncedActivitySeconds = 0

    fun recordForegroundActivityTick(deltaSeconds: Int = 15, forceSync: Boolean = false) {
        val user = _uiState.value.currentUser ?: return
        viewModelScope.launch {
            val today = todayDateKey()
            val totalLocal = repository.addDailyActivitySeconds(
                dateKey = today,
                deltaSeconds = deltaSeconds,
                serverSeconds = user.dailyActivitySeconds.takeIf { it > 0 }
            )
            val localPct = ((totalLocal * 100.0) / 7200.0).toInt().coerceIn(0, 100)
            _uiState.update { state ->
                val cur = state.currentUser ?: return@update state
                state.copy(
                    currentUser = cur.copy(
                        dailyActivitySeconds = maxOf(cur.dailyActivitySeconds, totalLocal),
                        dailyActivityPercent = maxOf(cur.dailyActivityPercent, localPct)
                    )
                )
            }
            unsyncedActivitySeconds += deltaSeconds
            if (forceSync || unsyncedActivitySeconds >= 45) {
                val toSend = unsyncedActivitySeconds.coerceIn(0, 300)
                unsyncedActivitySeconds = 0
                if (toSend > 0) {
                    when (val res = repository.sendActivityPing(toSend)) {
                        is RepoResult.Success -> {
                            repository.addDailyActivitySeconds(
                                dateKey = res.data.dateKey.ifBlank { today },
                                deltaSeconds = 0,
                                serverSeconds = res.data.dailyActivitySeconds
                            )
                            _uiState.update { state ->
                                val cur = state.currentUser ?: return@update state
                                state.copy(
                                    currentUser = cur.copy(
                                        dailyActivitySeconds = res.data.dailyActivitySeconds,
                                        dailyActivityPercent = res.data.dailyActivityPercent
                                    )
                                )
                            }
                        }
                        is RepoResult.Error -> Unit
                    }
                }
            }
        }
    }

    // --- P2P FSD Deposit Marketplace & Escrow Chat ---
    fun loadP2pAds() {
        viewModelScope.launch {
            when (val res = repository.getP2pAds()) {
                is RepoResult.Success -> _uiState.update { it.copy(p2pAds = res.data) }
                is RepoResult.Error -> Unit
            }
        }
    }

    fun loadP2pSellerSummary() {
        viewModelScope.launch {
            when (val res = repository.getP2pSellerSummary()) {
                is RepoResult.Success -> _uiState.update { it.copy(p2pSellerSummary = res.data) }
                is RepoResult.Error -> Unit
            }
        }
    }

    fun loadMyP2pOrders() {
        viewModelScope.launch {
            when (val res = repository.getMyP2pOrders()) {
                is RepoResult.Success -> _uiState.update { it.copy(myP2pOrders = res.data) }
                is RepoResult.Error -> Unit
            }
        }
    }

    fun createP2pAd(
        rateBdtPerFsd: Double,
        releaseMinutes: Int,
        instructions: String,
        banks: List<String>,
        activeDays: Int,
        onSuccess: () -> Unit = {}
    ) {
        viewModelScope.launch {
            _uiState.update { it.copy(isP2pBusy = true, isLoading = true, errorBanner = null) }
            val req = P2pCreateAdRequest(
                rateBdtPerFsd = rateBdtPerFsd,
                releaseMinutes = releaseMinutes,
                instructions = instructions.trim(),
                banks = banks,
                activeDays = activeDays
            )
            when (val res = repository.createP2pAd(req)) {
                is RepoResult.Success -> {
                    _uiState.update {
                        it.copy(
                            isP2pBusy = false,
                            isLoading = false,
                            statusBanner = "P2P Advertisement posted live!"
                        )
                    }
                    loadP2pSellerSummary()
                    loadP2pAds()
                    loadPublisherDashboard()
                    loadTransactions()
                    onSuccess()
                }
                is RepoResult.Error -> {
                    _uiState.update { it.copy(isP2pBusy = false, isLoading = false, errorBanner = res.message) }
                }
            }
        }
    }

    fun toggleP2pAd(adId: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isP2pBusy = true) }
            when (val res = repository.toggleP2pAd(adId)) {
                is RepoResult.Success -> {
                    _uiState.update { it.copy(isP2pBusy = false, statusBanner = "P2P Ad status updated.") }
                    loadP2pSellerSummary()
                    loadP2pAds()
                }
                is RepoResult.Error -> {
                    _uiState.update { it.copy(isP2pBusy = false, errorBanner = res.message) }
                }
            }
        }
    }

    fun placeP2pOrder(adId: String, amountFsd: Double, selectedBank: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isP2pBusy = true, isLoading = true, errorBanner = null) }
            when (val res = repository.placeP2pOrder(P2pPlaceOrderRequest(adId, amountFsd, selectedBank))) {
                is RepoResult.Success -> {
                    val order = res.data
                    _uiState.update {
                        it.copy(
                            isP2pBusy = false,
                            isLoading = false,
                            activeP2pOrder = order,
                            activeP2pMessages = emptyList(),
                            statusBanner = "Order ${order.orderRef} opened! Pay Seller and confirm in chat."
                        )
                    }
                    openP2pOrderChat(order.id)
                    loadMyP2pOrders()
                    loadTransactions()
                }
                is RepoResult.Error -> {
                    _uiState.update { it.copy(isP2pBusy = false, isLoading = false, errorBanner = res.message) }
                }
            }
        }
    }

    fun openP2pOrderChat(orderId: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isP2pBusy = true) }
            val orderRes = repository.getP2pOrder(orderId)
            val msgsRes = repository.getP2pOrderMessages(orderId)
            if (orderRes is RepoResult.Success) {
                _uiState.update {
                    it.copy(
                        isP2pBusy = false,
                        activeP2pOrder = orderRes.data,
                        activeP2pMessages = if (msgsRes is RepoResult.Success) msgsRes.data else it.activeP2pMessages
                    )
                }
            } else {
                _uiState.update {
                    it.copy(
                        isP2pBusy = false,
                        errorBanner = (orderRes as? RepoResult.Error)?.message ?: "Could not open P2P order."
                    )
                }
            }
        }
    }

    fun closeP2pOrderChat() {
        _uiState.update { it.copy(activeP2pOrder = null, activeP2pMessages = emptyList()) }
    }

    fun refreshActiveP2pOrder() {
        val current = _uiState.value.activeP2pOrder ?: return
        val myUid = _uiState.value.currentUser?.uid
        viewModelScope.launch {
            val orderRes = repository.getP2pOrder(current.id)
            val msgsRes = repository.getP2pOrderMessages(current.id)
            if (orderRes is RepoResult.Success) {
                val updatedOrder = orderRes.data
                val justReleasedForBuyer = current.status != "RELEASED" &&
                    updatedOrder.status == "RELEASED" &&
                    updatedOrder.buyerUid == myUid
                _uiState.update {
                    it.copy(
                        activeP2pOrder = updatedOrder,
                        activeP2pMessages = if (msgsRes is RepoResult.Success) msgsRes.data else it.activeP2pMessages,
                        p2pReleasedPopupOrder = if (justReleasedForBuyer) updatedOrder else it.p2pReleasedPopupOrder
                    )
                }
                if (justReleasedForBuyer) {
                    refreshSessionData()
                    loadTransactions()
                }
            }
        }
    }

    fun sendP2pOrderText(orderId: String, text: String) {
        if (text.isBlank()) return
        viewModelScope.launch {
            when (val res = repository.sendP2pOrderMessage(orderId, "TEXT", text.trim(), 0)) {
                is RepoResult.Success -> _uiState.update {
                    it.copy(activeP2pMessages = it.activeP2pMessages + res.data)
                }
                is RepoResult.Error -> _uiState.update { it.copy(errorBanner = res.message) }
            }
        }
    }

    fun sendP2pOrderVoice(orderId: String, audioFile: File, durationSec: Int) {
        viewModelScope.launch {
            _uiState.update { it.copy(statusBanner = "Sending voice note...") }
            when (val up = repository.uploadFileToR2(audioFile, "audio/mp4", "p2p_voice")) {
                is RepoResult.Success -> {
                    when (val res = repository.sendP2pOrderMessage(orderId, "VOICE", up.data, durationSec.coerceAtLeast(1))) {
                        is RepoResult.Success -> _uiState.update {
                            it.copy(activeP2pMessages = it.activeP2pMessages + res.data, statusBanner = null)
                        }
                        is RepoResult.Error -> _uiState.update { it.copy(errorBanner = res.message, statusBanner = null) }
                    }
                }
                is RepoResult.Error -> _uiState.update { it.copy(errorBanner = up.message, statusBanner = null) }
            }
            runCatching { audioFile.delete() }
        }
    }

    fun markP2pOrderPaid(orderId: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isP2pBusy = true, isLoading = true, errorBanner = null) }
            when (val res = repository.markP2pOrderPaid(orderId)) {
                is RepoResult.Success -> {
                    _uiState.update {
                        it.copy(
                            isP2pBusy = false,
                            isLoading = false,
                            activeP2pOrder = res.data,
                            statusBanner = "Seller notified of your payment!"
                        )
                    }
                    refreshActiveP2pOrder()
                    loadMyP2pOrders()
                }
                is RepoResult.Error -> {
                    _uiState.update { it.copy(isP2pBusy = false, isLoading = false, errorBanner = res.message) }
                }
            }
        }
    }

    fun markP2pOrderNotReceived(orderId: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isP2pBusy = true, isLoading = true, errorBanner = null) }
            when (val res = repository.markP2pOrderNotReceived(orderId)) {
                is RepoResult.Success -> {
                    _uiState.update {
                        it.copy(
                            isP2pBusy = false,
                            isLoading = false,
                            activeP2pOrder = res.data,
                            statusBanner = "Buyer notified that payment was not received yet."
                        )
                    }
                    refreshActiveP2pOrder()
                    loadP2pSellerSummary()
                }
                is RepoResult.Error -> {
                    _uiState.update { it.copy(isP2pBusy = false, isLoading = false, errorBanner = res.message) }
                }
            }
        }
    }

    fun releaseP2pOrder(orderId: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isP2pBusy = true, isLoading = true, errorBanner = null) }
            when (val res = repository.releaseP2pOrder(orderId)) {
                is RepoResult.Success -> {
                    _uiState.update {
                        it.copy(
                            isP2pBusy = false,
                            isLoading = false,
                            activeP2pOrder = res.data,
                            statusBanner = "FSD released to buyer successfully!"
                        )
                    }
                    refreshActiveP2pOrder()
                    loadP2pSellerSummary()
                    loadPublisherDashboard()
                    loadTransactions()
                }
                is RepoResult.Error -> {
                    _uiState.update { it.copy(isP2pBusy = false, isLoading = false, errorBanner = res.message) }
                }
            }
        }
    }

    fun cancelP2pOrder(orderId: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isP2pBusy = true, isLoading = true, errorBanner = null) }
            when (val res = repository.cancelP2pOrder(orderId)) {
                is RepoResult.Success -> {
                    _uiState.update {
                        it.copy(
                            isP2pBusy = false,
                            isLoading = false,
                            activeP2pOrder = res.data,
                            statusBanner = "Order cancelled."
                        )
                    }
                    refreshActiveP2pOrder()
                    loadMyP2pOrders()
                    loadP2pSellerSummary()
                    loadPublisherDashboard()
                    loadTransactions()
                }
                is RepoResult.Error -> {
                    _uiState.update { it.copy(isP2pBusy = false, isLoading = false, errorBanner = res.message) }
                }
            }
        }
    }

    fun dismissP2pReleasedPopup() {
        _uiState.update { it.copy(p2pReleasedPopupOrder = null) }
    }
}

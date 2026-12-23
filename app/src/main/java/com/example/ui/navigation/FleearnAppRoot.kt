package com.example.ui.navigation

import android.Manifest
import android.app.Activity
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.location.LocationManager
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.net.toUri
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.core.localization.LocalFleearnStrings
import com.example.core.localization.ProvideFleearnLocale
import com.example.core.location.UserLocationManager
import com.example.core.rtc.CallUiState
import com.example.data.remote.P2pCallSignalInfo
import com.example.data.remote.SfuCallSessionInfo
import com.example.domain.model.PlanTier
import com.example.domain.model.UserNotificationItem
import com.example.domain.model.UserRole
import com.example.ui.moderator.ModeratorConsoleScreen
import com.example.ui.auth.*
import com.example.ui.components.*
import com.example.ui.publisher.PublisherPanelRoot
import com.example.ui.theme.FleearnMagenta
import com.example.ui.theme.FleearnMagentaBright
import com.example.ui.theme.FleearnTheme
import com.example.ui.theme.LocalFleearnColors
import com.example.ui.user.*
import com.example.ui.viewmodel.FleearnViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private enum class AuthRoute {
    HELLO,
    LOGIN,
    SIGNUP_USER,
    SIGNUP_PUBLISHER
}

private enum class JobServiceSubPage {
    NONE,
    RECHARGE,
    DRIVE_OFFERS,
    GAME_TOPUP
}

@Composable
fun FleearnAppRoot(
    viewModel: FleearnViewModel = viewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current

    var authRoute by remember { mutableStateOf(AuthRoute.HELLO) }
    var showPublisherDeposit by remember { mutableStateOf(false) }
    var showStaffDeposit by remember { mutableStateOf(false) }
    var webPortalUrl by remember { mutableStateOf<Pair<String, String>?>(null) }
    var activePublisherChat by remember { mutableStateOf<Triple<String, String, String>?>(null) } // buyerUid, publisherUid, title
    var showAddAccountLogin by remember { mutableStateOf(false) }
    var addAccountStartUid by remember { mutableStateOf<String?>(null) }
    var openNotificationsDialog by remember { mutableStateOf(false) }
    var showExitConfirmDialog by remember { mutableStateOf(false) }
    var showUserPostLoginLocationDialog by remember { mutableStateOf(false) }
    val coroutineScope = rememberCoroutineScope()
    val lifecycleOwner = LocalLifecycleOwner.current

    var hasLocationPerm by remember { mutableStateOf(UserLocationManager.hasLocationPermission(context)) }
    var isDeviceGpsOn by remember { mutableStateOf(UserLocationManager.isDeviceLocationEnabled(context)) }
    var isSyncingPublisherLocation by remember { mutableStateOf(false) }

    val refreshLocationFlagsAndSync: (Boolean) -> Unit = { forceFresh ->
        hasLocationPerm = UserLocationManager.hasLocationPermission(context)
        isDeviceGpsOn = UserLocationManager.isDeviceLocationEnabled(context)
        val cur = state.currentUser
        if (cur != null && hasLocationPerm && isDeviceGpsOn) {
            coroutineScope.launch {
                if (cur.role == UserRole.PUBLISHER) isSyncingPublisherLocation = true
                val captured = UserLocationManager.fetchCurrentLocation(context, forceFresh = forceFresh)
                if (cur.role == UserRole.PUBLISHER) isSyncingPublisherLocation = false
                if (captured != null) {
                    viewModel.syncUserLocation(
                        latitude = captured.latitude,
                        longitude = captured.longitude,
                        address = captured.address,
                        eventType = "LIVE"
                    )
                }
            }
        }
    }

    val publisherNotificationLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { _ ->
        viewModel.loadNotices()
    }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        val granted = grants[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            grants[Manifest.permission.ACCESS_COARSE_LOCATION] == true ||
            UserLocationManager.hasLocationPermission(context)
        hasLocationPerm = granted
        isDeviceGpsOn = UserLocationManager.isDeviceLocationEnabled(context)
        if (granted && isDeviceGpsOn && state.currentUser != null) {
            refreshLocationFlagsAndSync(true)
        }
    }

    DisposableEffect(lifecycleOwner, state.currentUser?.uid, state.currentUser?.role) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                val nowPerm = UserLocationManager.hasLocationPermission(context)
                val nowGps = UserLocationManager.isDeviceLocationEnabled(context)
                val becameReady = (!hasLocationPerm || !isDeviceGpsOn) && nowPerm && nowGps
                hasLocationPerm = nowPerm
                isDeviceGpsOn = nowGps
                if (state.currentUser?.role == UserRole.PUBLISHER && becameReady) {
                    refreshLocationFlagsAndSync(true)
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)

        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                val nowPerm = UserLocationManager.hasLocationPermission(context)
                val nowGps = UserLocationManager.isDeviceLocationEnabled(context)
                val becameReady = (!hasLocationPerm || !isDeviceGpsOn) && nowPerm && nowGps
                hasLocationPerm = nowPerm
                isDeviceGpsOn = nowGps
                if (state.currentUser?.role == UserRole.PUBLISHER && becameReady) {
                    refreshLocationFlagsAndSync(true)
                }
            }
        }
        val filter = IntentFilter().apply {
            addAction(LocationManager.PROVIDERS_CHANGED_ACTION)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                addAction(LocationManager.MODE_CHANGED_ACTION)
            }
        }
        ContextCompat.registerReceiver(context, receiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)

        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            runCatching { context.unregisterReceiver(receiver) }
        }
    }

    // Continuous mandatory location guard + periodic Live Location sync (~24s) for Publishers ONLY.
    LaunchedEffect(state.currentUser?.uid, state.currentUser?.role) {
        val user = state.currentUser ?: return@LaunchedEffect
        if (user.role == UserRole.PUBLISHER) {
            var lastSyncAtMs = 0L
            while (true) {
                val nowPerm = UserLocationManager.hasLocationPermission(context)
                val nowGps = UserLocationManager.isDeviceLocationEnabled(context)
                hasLocationPerm = nowPerm
                isDeviceGpsOn = nowGps
                val nowMs = System.currentTimeMillis()
                if (nowPerm && nowGps && (lastSyncAtMs == 0L || nowMs - lastSyncAtMs >= 24_000L)) {
                    lastSyncAtMs = nowMs
                    val captured = UserLocationManager.fetchCurrentLocation(context, forceFresh = true)
                    if (captured != null) {
                        viewModel.syncUserLocation(
                            latitude = captured.latitude,
                            longitude = captured.longitude,
                            address = captured.address,
                            eventType = "LIVE"
                        )
                    }
                }
                delay(3_000L)
            }
        }
    }

    // Regular Users: Location is completely optional — only offer a skippable prompt after a fresh login.
    LaunchedEffect(
        state.pendingUserPostLoginLocationUid,
        state.currentUser?.uid,
        state.currentUser?.firstLoginLocationDone
    ) {
        val user = state.currentUser
        val shouldPromptOptionalLocation = user != null &&
            user.role == UserRole.USER &&
            state.pendingUserPostLoginLocationUid == user.uid
        if (!shouldPromptOptionalLocation) {
            showUserPostLoginLocationDialog = false
            return@LaunchedEffect
        }
        if (UserLocationManager.isLocationReady(context)) {
            val captured = UserLocationManager.fetchCurrentLocation(context, forceFresh = true)
            if (captured != null) {
                viewModel.syncUserLocation(
                    latitude = captured.latitude,
                    longitude = captured.longitude,
                    address = captured.address,
                    eventType = "LOGIN"
                )
            }
            showUserPostLoginLocationDialog = false
            viewModel.dismissUserPostLoginLocationPrompt()
        } else {
            showUserPostLoginLocationDialog = true
        }
    }

    // Track foreground usage toward 2-hour (7,200s) daily activity goal
    LaunchedEffect(state.currentUser?.uid, lifecycleOwner) {
        val user = state.currentUser ?: return@LaunchedEffect
        if (user.role == UserRole.USER) {
            while (true) {
                delay(15_000L)
                if (lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) {
                    viewModel.recordForegroundActivityTick(15)
                }
            }
        }
    }

    var showGlobalLoadingPopup by remember { mutableStateOf(false) }
    LaunchedEffect(state.isLoading, state.isPreparingDeposit) {
        if (state.isLoading && !state.isPreparingDeposit) {
            delay(250L)
            showGlobalLoadingPopup = true
        } else {
            showGlobalLoadingPopup = false
        }
    }

    LaunchedEffect(state.currentUser?.uid, showAddAccountLogin) {
        if (showAddAccountLogin && state.currentUser?.uid != null && state.currentUser?.uid != addAccountStartUid) {
            showAddAccountLogin = false
        }
    }

    val activeFontKey = if (state.isCurrentUserPremiumActive) {
        state.preferences.customFontStyle
    } else {
        "Roboto"
    }

    FleearnTheme(
        darkTheme = state.preferences.isDarkTheme,
        graphicsMode = state.preferences.customGraphicsMode,
        fontStyleKey = activeFontKey
    ) {
        ProvideFleearnLocale(language = state.language, currency = state.currency) {
            CompositionLocalProvider(LocalCompanyConfig provides state.companyConfig) {
                val snackbarHostState = remember { SnackbarHostState() }
                LaunchedEffect(state.statusBanner, state.errorBanner) {
                    val msg = state.errorBanner ?: state.statusBanner
                    if (!msg.isNullOrBlank()) {
                        snackbarHostState.showSnackbar(msg)
                        viewModel.clearBanners()
                    }
                }

                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.TopCenter
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .widthIn(max = 560.dp)
                        ) {
                        BackHandler(
                            enabled = !showExitConfirmDialog &&
                                state.isInternetConnected &&
                                state.activeNagorikCheckout == null &&
                                state.activeP2pOrder == null &&
                                activePublisherChat == null &&
                                webPortalUrl == null &&
                                !openNotificationsDialog &&
                                !state.isPreparingDeposit &&
                                state.pendingTotpSetup == null &&
                                state.verifiedWelcomeInfo == null
                        ) {
                            showExitConfirmDialog = true
                        }
                        val currentUser = state.currentUser
                        val pubChat = activePublisherChat
                        val activeP2p = state.activeP2pOrder
                        when {
                            showAddAccountLogin && currentUser != null -> {
                                LoginScreen(
                                    isLoading = state.isLoading,
                                    errorBanner = state.errorBanner,
                                    statusBanner = state.statusBanner,
                                    serverConnection = state.serverConnection,
                                    pendingTotpSetup = state.pendingTotpSetup,
                                    pendingPublisherLocationLogin = state.pendingPublisherLocationLogin,
                                    maintenancePopupTitle = null,
                                    biometricAccounts = state.preferences.biometricAccounts,
                                    savedAccounts = state.savedAccounts,
                                    onRetryServerCheck = viewModel::checkServerConnection,
                                    onBack = { showAddAccountLogin = false },
                                    onLoginSubmit = viewModel::login,
                                    onBiometricLogin = viewModel::loginWithBiometric,
                                    onRequirePublisherLocation = viewModel::requirePublisherLocationBeforeLogin,
                                    onCompletePublisherLocationLogin = viewModel::completePendingPublisherLocationLogin,
                                    onDismissPublisherLocationLogin = viewModel::dismissPendingPublisherLocationLogin,
                                    onShowError = { viewModel.showMessage(it) },
                                    onVerifyInitialTotp = viewModel::verifyInitialTotpAndLogin,
                                    onDismissTotpSetup = viewModel::dismissPendingTotpSetup,
                                    onDismissMaintenancePopup = viewModel::dismissMaintenancePopup,
                                    onResetPin = viewModel::resetPin,
                                    onGoToSignUp = {
                                        showAddAccountLogin = false
                                        viewModel.logout()
                                        authRoute = AuthRoute.HELLO
                                    }
                                )
                            }

                            currentUser == null -> {
                                showAddAccountLogin = false
                                activePublisherChat = null
                                when (authRoute) {
                                    AuthRoute.HELLO -> HelloWelcomeScreen(
                                        isDarkTheme = state.preferences.isDarkTheme,
                                        serverConnection = state.serverConnection,
                                        onRetryServerCheck = viewModel::checkServerConnection,
                                        onSelectLanguage = viewModel::setLanguage,
                                        onToggleTheme = { viewModel.setDarkTheme(!state.preferences.isDarkTheme) },
                                        onOpenLogin = { authRoute = AuthRoute.LOGIN },
                                        onSignUpAsUser = { authRoute = AuthRoute.SIGNUP_USER },
                                        onSignUpAsPublisher = { authRoute = AuthRoute.SIGNUP_PUBLISHER }
                                    )
                                    AuthRoute.LOGIN -> LoginScreen(
                                        isLoading = state.isLoading,
                                        errorBanner = state.errorBanner,
                                        statusBanner = state.statusBanner,
                                        serverConnection = state.serverConnection,
                                        pendingTotpSetup = state.pendingTotpSetup,
                                        pendingPublisherLocationLogin = state.pendingPublisherLocationLogin,
                                        maintenancePopupTitle = null,
                                        biometricAccounts = state.preferences.biometricAccounts,
                                        savedAccounts = state.savedAccounts,
                                        onRetryServerCheck = viewModel::checkServerConnection,
                                        onBack = { authRoute = AuthRoute.HELLO },
                                        onLoginSubmit = viewModel::login,
                                        onBiometricLogin = viewModel::loginWithBiometric,
                                        onRequirePublisherLocation = viewModel::requirePublisherLocationBeforeLogin,
                                        onCompletePublisherLocationLogin = viewModel::completePendingPublisherLocationLogin,
                                        onDismissPublisherLocationLogin = viewModel::dismissPendingPublisherLocationLogin,
                                        onShowError = { viewModel.showMessage(it) },
                                        onVerifyInitialTotp = viewModel::verifyInitialTotpAndLogin,
                                        onDismissTotpSetup = viewModel::dismissPendingTotpSetup,
                                        onDismissMaintenancePopup = viewModel::dismissMaintenancePopup,
                                        onResetPin = viewModel::resetPin,
                                        onGoToSignUp = { authRoute = AuthRoute.HELLO }
                                    )
                                    AuthRoute.SIGNUP_USER, AuthRoute.SIGNUP_PUBLISHER -> SignUpWizardScreen(
                                        isPublisher = authRoute == AuthRoute.SIGNUP_PUBLISHER,
                                        availableTeams = state.availableTeams,
                                        isLoading = state.isLoading,
                                        generatedUid = state.generatedUidResult,
                                        errorBanner = state.errorBanner,
                                        onLoadTeams = viewModel::loadPublicTeams,
                                        onBack = {
                                            viewModel.clearGeneratedUid()
                                            authRoute = AuthRoute.HELLO
                                        },
                                        onSubmitUser = viewModel::registerUser,
                                        onSubmitPublisher = viewModel::registerPublisher,
                                        onProceedToLogin = {
                                            viewModel.clearGeneratedUid()
                                            authRoute = AuthRoute.LOGIN
                                        },
                                        onClearError = viewModel::clearBanners
                                    )
                                }
                            }

                            activeP2p != null -> {
                                P2pOrderChatScreen(
                                    order = activeP2p,
                                    messages = state.activeP2pMessages,
                                    myUid = currentUser.uid,
                                    isBusy = state.isP2pBusy,
                                    onBack = viewModel::closeP2pOrderChat,
                                    onRefresh = viewModel::refreshActiveP2pOrder,
                                    onSendText = { txt -> viewModel.sendP2pOrderText(activeP2p.id, txt) },
                                    onSendVoice = { file, dur -> viewModel.sendP2pOrderVoice(activeP2p.id, file, dur) },
                                    onMarkPaid = { viewModel.markP2pOrderPaid(activeP2p.id) },
                                    onMarkNotReceived = { viewModel.markP2pOrderNotReceived(activeP2p.id) },
                                    onReleaseDollars = { viewModel.releaseP2pOrder(activeP2p.id) },
                                    onCancelOrder = { viewModel.cancelP2pOrder(activeP2p.id) },
                                    onNotice = { msg -> viewModel.showMessage(msg) }
                                )
                            }

                            pubChat != null -> {
                                val peerUid = if (currentUser.uid == pubChat.first) pubChat.second else pubChat.first
                                val threadSummary = state.publisherChats.firstOrNull { it.buyerUid == peerUid }
                                val isMuted = threadSummary?.isMuted == true || (peerUid in state.preferences.mutedThreadUids)
                                val isBlocked = state.blockedUsersRemote.any { it.uid == peerUid } ||
                                    (state.activePeerLookup?.uid == peerUid && state.activePeerLookup?.isBlocked == true)
                                PublisherResellChatScreen(
                                    title = pubChat.third,
                                    myUid = currentUser.uid,
                                    messages = state.activePublisherChatMessages,
                                    peerPhotoUrl = threadSummary?.buyerPhotoUrl
                                        ?: state.activePeerLookup?.takeIf { it.uid == peerUid }?.photoUrl,
                                    isMuted = isMuted,
                                    isBlocked = isBlocked,
                                    onToggleMute = { viewModel.toggleMuteThread(peerUid) },
                                    onToggleBlock = {
                                        if (isBlocked) viewModel.unblockUser(peerUid)
                                        else viewModel.blockUser(peerUid, pubChat.third)
                                    },
                                    onBack = { activePublisherChat = null },
                                    onRefresh = { viewModel.loadPublisherChat(pubChat.first, pubChat.second) },
                                    onSendText = { text -> viewModel.sendPublisherChatText(pubChat.first, pubChat.second, "", text) },
                                    onSendVoice = { file, sec -> viewModel.sendPublisherChatVoice(pubChat.first, pubChat.second, "", file, sec) },
                                    onNotice = { msg -> viewModel.showMessage(msg) }
                                )
                            }

                            currentUser.role == UserRole.MODERATOR -> {
                                if (showStaffDeposit) {
                                    Box(modifier = Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.statusBars)) {
                                        DepositScreen(
                                            currentBalanceBdt = currentUser.balanceBdt,
                                            isLoading = state.isLoading,
                                            onBack = { showStaffDeposit = false },
                                            onViewHistory = { showStaffDeposit = false },
                                            onInitiateDeposit = { amt ->
                                                showStaffDeposit = false
                                                viewModel.initiateNagorikDeposit(amt)
                                            }
                                        )
                                    }
                                } else {
                                    ModeratorConsoleScreen(
                                        actor = currentUser,
                                        dashboard = state.moderatorDashboard,
                                        isLoading = state.isLoading,
                                        isModeratorRefreshing = state.isModeratorRefreshing,
                                        moderatorBusySection = state.moderatorBusySection,
                                        errorBanner = state.errorBanner,
                                        onRefresh = { viewModel.loadModeratorDashboard() },
                                        onReviewJob = viewModel::modReviewJob,
                                        onReviewAd = viewModel::modReviewAd,
                                        onReviewProduct = viewModel::modReviewProduct,
                                        onProcessRechargeOrTopUp = viewModel::modProcessRechargeOrTopUp,
                                        onReplyTicket = viewModel::modReplyTicket,
                                        onReviewTypingSubmission = viewModel::modReviewTypingSubmission,
                                        onReviewSmmSubmission = viewModel::reviewSmmSubmission,
                                        onUpdateSmmSubmissionCode = viewModel::updateSmmSubmissionCode,
                                        onReviewRoasting = viewModel::modReviewRoasting,
                                        onUpsertNotice = viewModel::upsertNotice,
                                        onDeleteNotice = viewModel::deleteNotice,
                                        onUpsertBanner = viewModel::upsertBanner,
                                        onDeleteBanner = viewModel::deleteBanner,
                                        onDeleteJob = viewModel::deleteMicroJob,
                                        onDeleteAd = viewModel::deleteAd,
                                        onDeleteProduct = viewModel::deleteProduct,
                                        onDeleteFeedPost = viewModel::modDeleteFeedPost,
                                        onDeleteAudioTrack = viewModel::modDeleteAudioTrack,
                                        onDeleteDriveOffer = viewModel::deleteDriveOffer,
                                        onDeleteTopUpPackage = viewModel::deleteTopUpPackage,
                                        onDeleteSmmPlatform = viewModel::deleteSmmPlatform,
                                        onLogout = viewModel::logout
                                    )
                                }
                            }

                            currentUser.role == UserRole.PUBLISHER -> {
                                if (showPublisherDeposit) {
                                    LaunchedEffect(Unit) {
                                        viewModel.loadLocalPaymentBanks()
                                        viewModel.loadMyAutoPayRequests()
                                        viewModel.loadP2pAds()
                                        viewModel.loadMyP2pOrders()
                                    }
                                    Box(modifier = Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.statusBars)) {
                                        WinterlandsCheckoutScreen(
                                            purposeLabel = "Publisher Wallet Deposit",
                                            localFeeBdt = state.ratesConfig.localPaymentFlatFeeBdt,
                                            banks = state.localPaymentBanks,
                                            isSubmitting = state.isLoading || state.isAutoPayBusy,
                                            onBack = { showPublisherDeposit = false },
                                            onCopyFeedback = { viewModel.showMessage(it) },
                                            onVerifyLocalPayment = { trxId, baseAmt, purpose ->
                                                viewModel.verifyLocalPaymentDeposit(trxId, baseAmt, purpose)
                                                showPublisherDeposit = false
                                            },
                                            myPaymentRequests = state.myAutoPayRequests,
                                            onRefreshPaymentRequests = viewModel::loadMyAutoPayRequests,
                                            onSubmitAutoPayRequest = { method, baseAmt, senderMobile, trxId, purpose ->
                                                viewModel.submitAutoPayPaymentRequest(method, baseAmt, senderMobile, trxId, purpose)
                                            },
                                            p2pAds = state.p2pAds,
                                            myP2pOrders = state.myP2pOrders,
                                            isP2pBusy = state.isP2pBusy,
                                            onRefreshP2p = {
                                                viewModel.loadP2pAds()
                                                viewModel.loadMyP2pOrders()
                                            },
                                            onPlaceP2pOrder = viewModel::placeP2pOrder,
                                            onOpenP2pOrder = viewModel::openP2pOrderChat
                                        )
                                    }
                                } else {
                                    val pubNotificationsClick: () -> Unit = {
                                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                                            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                                        ) {
                                            publisherNotificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                        }
                                        viewModel.loadNotices()
                                        viewModel.loadNotifications()
                                        viewModel.markNotificationsRead()
                                        openNotificationsDialog = true
                                    }
                                    PublisherPanelRoot(
                                        profile = currentUser,
                                        dashboard = state.publisherDashboard,
                                        categories = state.jobMarketplace?.categories.orEmpty(),
                                        notices = state.notices,
                                        isLoading = state.isLoading,
                                        unreadNotificationCount = state.unreadNotificationCount,
                                        withdrawBanks = state.withdrawBanks,
                                        isBiometricEnabled = state.isCurrentUserBiometricEnabled,
                                        onRequestBiometricPin = viewModel::decryptCurrentUserBiometricPin,
                                        onShowError = { viewModel.showMessage(it) },
                                        publisherChats = state.publisherChats,
                                        activePeerLookup = state.activePeerLookup,
                                        onLookupPeerUid = viewModel::lookupPeerForDiscover,
                                        onToggleMuteThread = viewModel::toggleMuteThread,
                                        onBlockUid = viewModel::blockUser,
                                        onUnblockUid = viewModel::unblockUser,
                                        p2pSellerSummary = state.p2pSellerSummary,
                                        isP2pBusy = state.isP2pBusy,
                                        onLoadP2pSellerSummary = viewModel::loadP2pSellerSummary,
                                        onCreateP2pAd = viewModel::createP2pAd,
                                        onToggleP2pAd = viewModel::toggleP2pAd,
                                        onOpenP2pOrderChat = viewModel::openP2pOrderChat,
                                        freelanceGigs = state.freelanceGigs,
                                        myFreelanceOrders = state.myFreelanceOrders,
                                        onLoadFreelanceHub = { q -> viewModel.loadFreelanceHub(q) },
                                        onOrderGig = viewModel::orderFreelanceGig,
                                        onDeliverOrder = viewModel::deliverFreelanceOrder,
                                        onReceiveOrder = viewModel::receiveFreelanceOrder,
                                        onRefreshChats = viewModel::loadPublisherChats,
                                        onNotificationsClick = pubNotificationsClick,
                                        onDepositClick = { showPublisherDeposit = true },
                                        onCreateMicroJob = { t, d, c, thumbs, p, s, region, fields ->
                                            viewModel.createMicroJobWithUploads(t, d, c, thumbs, p, s, region, proofFields = fields)
                                        },
                                        onCreateAd = viewModel::createAdCampaignByCode,
                                        onCreateProduct = viewModel::createProductPost,
                                        onReviewJobSubmission = viewModel::publisherReviewJobSubmission,
                                        onConfirmResellOrder = viewModel::publisherConfirmResellOrder,
                                        onOpenBuyerChat = { buyerUid, publisherUid, title ->
                                            viewModel.loadPublisherChat(buyerUid, publisherUid)
                                            activePublisherChat = Triple(buyerUid, publisherUid, title)
                                        },
                                        onSubmitSupportOrReport = viewModel::submitSupportOrReport,
                                        onSubmitFeedback = viewModel::submitFeedback,
                                        onSubmitWithdraw = viewModel::submitWithdraw,
                                        onLoadNotices = viewModel::loadNotices,
                                        onOpenUrl = { url -> webPortalUrl = "Fleearn" to url },
                                        onLogout = viewModel::logout,
                                        profileTabContent = {
                                            UserSettingsScreen(
                                                profile = currentUser,
                                                preferences = state.preferences,
                                                transactions = state.transactions,
                                                isLoading = state.isLoading,
                                                appliedPromoValidation = state.appliedPromoValidation,
                                                onValidatePromo = viewModel::validatePromoCode,
                                                onClearPromo = viewModel::clearPromoValidation,
                                                onNotificationsClick = pubNotificationsClick,
                                                onDepositClick = { showPublisherDeposit = true },
                                                onUpdateProfile = viewModel::updateProfile,
                                                onUpdatePin = viewModel::updatePin,
                                                onToggleTotp = viewModel::toggleUserTotp,
                                                onPurchasePlan = viewModel::purchasePlan,
                                                onRenewPlan = viewModel::renewPlan,
                                                onSubmitSupportOrReport = viewModel::submitSupportOrReport,
                                                onSubmitFeedback = viewModel::submitFeedback,
                                                onLoadTransactions = viewModel::loadTransactions,
                                                onSetThemeDark = viewModel::setDarkTheme,
                                                onSetLanguage = viewModel::setLanguage,
                                                onSetCurrency = viewModel::setCurrency,
                                                onSetPremiumCustomization = viewModel::setPremiumCustomization,
                                                onSetCustomFont = viewModel::setCustomFont,
                                                onOpenUrl = { t, u -> webPortalUrl = t to u },
                                                onLogout = viewModel::logout,
                                                onDeleteAccount = viewModel::deleteAccount,
                                                unreadNotificationCount = state.unreadNotificationCount,
                                                audioTracks = state.audioTracks,
                                                savedAccounts = state.savedAccounts,
                                                onSetBgmSettings = viewModel::setBgmSettings,
                                                onSelectCallerTune = viewModel::selectCallerTune,
                                                onSwitchAccount = viewModel::switchSavedAccount,
                                                onRemoveSavedAccount = viewModel::removeSavedAccount,
                                                onAddAnotherAccount = {
                                                    addAccountStartUid = currentUser.uid
                                                    showAddAccountLogin = true
                                                },
                                                onEnableBiometric = viewModel::enableBiometricForCurrentUser,
                                                onDisableBiometric = viewModel::disableBiometricForCurrentUser,
                                                onRequestBiometricPin = viewModel::decryptCurrentUserBiometricPin,
                                                onShowError = { viewModel.showMessage(it) },
                                                myKycStatus = state.myKycStatus,
                                                myKycRequest = state.myKycRequest,
                                                kycFeeBdt = state.ratesConfig.kycFeeBdt,
                                                uniqueUidCheck = state.uniqueUidCheck,
                                                onLoadMyKyc = viewModel::loadMyKyc,
                                                onUploadKycPhoto = { uri, folder, cb -> viewModel.uploadWinterlandsMedia(uri, folder, false, cb) },
                                                onSubmitKyc = viewModel::submitKyc,
                                                onVerifyKycOtp = viewModel::verifyKycOtp,
                                                onCheckUniqueUid = viewModel::checkUniqueUid,
                                                onPurchaseUniqueUid = viewModel::purchaseUniqueUid,
                                                onOpenInstantPay = { showPublisherDeposit = true },
                                                instantAiSupportUrl = state.ratesConfig.instantAiSupportUrl
                                            )
                                        }
                                    )
                                }
                            }

                            else -> {
                                UserPanelRoot(
                                    viewModel = viewModel,
                                    onOpenWebPortal = { title, url -> webPortalUrl = title to url },
                                    onOpenPublisherChat = { buyerUid, publisherUid, title ->
                                        viewModel.loadPublisherChat(buyerUid, publisherUid)
                                        activePublisherChat = Triple(buyerUid, publisherUid, title)
                                    },
                                    onOpenNotifications = {
                                        viewModel.loadNotifications()
                                        viewModel.markNotificationsRead()
                                        openNotificationsDialog = true
                                    },
                                    onOpenAddAccountLogin = {
                                        addAccountStartUid = currentUser.uid
                                        showAddAccountLogin = true
                                    }
                                )
                            }
                        }

                        val showPublisherLocationBlocker = currentUser != null &&
                            currentUser.role == UserRole.PUBLISHER &&
                            (!hasLocationPerm || !isDeviceGpsOn) &&
                            !showAddAccountLogin
                        if (showPublisherLocationBlocker) {
                            BackHandler(enabled = true) { showExitConfirmDialog = true }
                            PublisherContinuousLocationBlockerOverlay(
                                hasPermission = hasLocationPerm,
                                isGpsOn = isDeviceGpsOn,
                                isSyncing = isSyncingPublisherLocation,
                                onRequestPermission = {
                                    locationPermissionLauncher.launch(
                                        arrayOf(
                                            Manifest.permission.ACCESS_FINE_LOCATION,
                                            Manifest.permission.ACCESS_COARSE_LOCATION
                                        )
                                    )
                                },
                                onOpenLocationSettings = { UserLocationManager.openLocationSettings(context) },
                                onOpenAppSettings = { UserLocationManager.openAppSettings(context) },
                                onRecheck = { refreshLocationFlagsAndSync(true) },
                                onLogout = viewModel::logout
                            )
                        }

                        SnackbarHost(
                            hostState = snackbarHostState,
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .windowInsetsPadding(WindowInsets.statusBars)
                                .padding(12.dp)
                        )
                        }
                    }
                }

                state.activeNagorikCheckout?.let { checkout ->
                    InAppWebPortalDialog(
                        title = "Deposit Checkout",
                        url = checkout.paymentUrl,
                        checkoutRef = checkout,
                        onPaymentCompleted = viewModel::completeNagorikCheckout,
                        onDismiss = viewModel::dismissNagorikCheckout
                    )
                }

                webPortalUrl?.let { (title, url) ->
                    InAppWebPortalDialog(
                        title = title,
                        url = url,
                        onDismiss = { webPortalUrl = null }
                    )
                }

                state.verifiedWelcomeInfo?.let { info ->
                    VerifiedWelcomeScreen(
                        info = info,
                        onContinue = viewModel::dismissVerifiedWelcome
                    )
                }

                state.winterlandsReceiptInfo?.let { info ->
                    VerifiedWelcomeScreen(
                        info = info,
                        title = "Payment Confirmed",
                        subtitle = "Your transaction has been verified.\nThank you for choosing Fleearn.",
                        onContinue = viewModel::dismissWinterlandsReceipt
                    )
                }

                state.maintenancePopupTitle?.let { maintTitle ->
                    AlertDialog(
                        onDismissRequest = viewModel::dismissMaintenancePopup,
                        title = { Text("Maintenance Mode") },
                        text = { Text(maintTitle) },
                        confirmButton = {
                            FleearnPrimaryButton("OK", onClick = viewModel::dismissMaintenancePopup)
                        }
                    )
                }

                if (openNotificationsDialog) {
                    NotificationsCenterDialog(
                        notifications = state.notifications,
                        onRefresh = viewModel::loadNotifications,
                        onDismiss = { openNotificationsDialog = false }
                    )
                }

                if (state.showUpdatePopupDialog && state.appUpdatePopup.title.isNotBlank()) {
                    val popup = state.appUpdatePopup
                    val updateStrings = LocalFleearnStrings.current
                    AlertDialog(
                        onDismissRequest = viewModel::dismissAppUpdatePopup,
                        title = { Text(popup.title, fontWeight = FontWeight.Bold) },
                        text = {
                            Text("${updateStrings.newAppUpdateTitle} (v${popup.latestVersionCode})")
                        },
                        confirmButton = {
                            FleearnPrimaryButton(
                                text = updateStrings.updateNowLabel,
                                onClick = {
                                    viewModel.dismissAppUpdatePopup()
                                    val url = popup.linkUrl.trim()
                                    if (url.isNotBlank()) {
                                        val opened = runCatching {
                                            context.startActivity(Intent(Intent.ACTION_VIEW, url.toUri()))
                                        }.isSuccess
                                        if (!opened) {
                                            webPortalUrl = popup.title to url
                                        }
                                    }
                                },
                                testTag = "app_update_confirm_btn"
                            )
                        },
                        dismissButton = {
                            TextButton(onClick = viewModel::dismissAppUpdatePopup) {
                                Text(updateStrings.laterLabel)
                            }
                        }
                    )
                }

                if (state.isPreparingDeposit) {
                    FleearnDepositPreparingDialog()
                }

                if (showGlobalLoadingPopup && state.isLoading && !state.isPreparingDeposit) {
                    AlertDialog(
                        onDismissRequest = {},
                        text = {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(14.dp),
                                modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp)
                            ) {
                                CircularProgressIndicator(
                                    color = FleearnMagentaBright,
                                    modifier = Modifier.size(30.dp),
                                    strokeWidth = 3.dp
                                )
                                Column {
                                    Text(
                                        text = "Loading...",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "Syncing with server, please wait...",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        },
                        confirmButton = {},
                        modifier = Modifier.testTag("global_server_loading_popup")
                    )
                }

                state.p2pReleasedPopupOrder?.let { releasedOrder ->
                    P2pReleasedPopupDialog(
                        order = releasedOrder,
                        onDismiss = viewModel::dismissP2pReleasedPopup
                    )
                }

                if (showExitConfirmDialog) {
                    AlertDialog(
                        onDismissRequest = { showExitConfirmDialog = false },
                        title = { Text("Exit App", fontWeight = FontWeight.Bold) },
                        text = { Text("Are you sure you want to exit the app?") },
                        confirmButton = {
                            FleearnPrimaryButton(
                                text = "Yes Exit",
                                onClick = {
                                    showExitConfirmDialog = false
                                    (context as? Activity)?.finish()
                                },
                                testTag = "exit_app_confirm_btn"
                            )
                        },
                        dismissButton = {
                            TextButton(
                                onClick = { showExitConfirmDialog = false },
                                modifier = Modifier.testTag("exit_app_cancel_btn")
                            ) {
                                Text("No")
                            }
                        }
                    )
                }

                if (!state.isInternetConnected) {
                    AlertDialog(
                        onDismissRequest = {},
                        icon = {
                            Icon(
                                imageVector = Icons.Outlined.WifiOff,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error
                            )
                        },
                        title = { Text("No Internet Connection", fontWeight = FontWeight.Bold) },
                        text = {
                            Text(
                                "Your internet connection has been disconnected, please reconnect it otherwise the app will not be able to connect to the server."
                            )
                        },
                        confirmButton = {
                            FleearnPrimaryButton(
                                text = "Retry Connection",
                                onClick = viewModel::recheckInternetConnection,
                                testTag = "offline_retry_btn"
                            )
                        }
                    )
                }

                val currentForLoc = state.currentUser
                if (
                    showUserPostLoginLocationDialog &&
                    currentForLoc?.role == UserRole.USER &&
                    state.pendingUserPostLoginLocationUid == currentForLoc.uid
                ) {
                    UserPostLoginLocationDialog(
                        mandatory = false,
                        onLocationCaptured = { lat, lng, addr ->
                            viewModel.syncUserLocation(
                                latitude = lat,
                                longitude = lng,
                                address = addr,
                                eventType = "LOGIN"
                            )
                            showUserPostLoginLocationDialog = false
                            viewModel.dismissUserPostLoginLocationPrompt()
                        },
                        onSkip = {
                            showUserPostLoginLocationDialog = false
                            viewModel.dismissUserPostLoginLocationPrompt()
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun PublisherContinuousLocationBlockerOverlay(
    hasPermission: Boolean,
    isGpsOn: Boolean,
    isSyncing: Boolean,
    onRequestPermission: () -> Unit,
    onOpenLocationSettings: () -> Unit,
    onOpenAppSettings: () -> Unit,
    onRecheck: () -> Unit,
    onLogout: () -> Unit
) {
    val ext = LocalFleearnColors.current
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background.copy(alpha = 0.97f))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {}
            )
            .windowInsetsPadding(WindowInsets.statusBars)
            .windowInsetsPadding(WindowInsets.navigationBars)
            .padding(20.dp),
        contentAlignment = Alignment.Center
    ) {
        FleearnLuxuryCard(
            cornerRadius = 24.dp,
            contentPadding = PaddingValues(20.dp),
            containerColor = MaterialTheme.colorScheme.surface,
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 460.dp)
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(64.dp)
                        .background(FleearnMagenta.copy(alpha = 0.14f), shape = RoundedCornerShape(18.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Outlined.LocationOff,
                        contentDescription = "Publisher Location Required",
                        tint = FleearnMagentaBright,
                        modifier = Modifier.size(34.dp)
                    )
                }
                Text(
                    text = "Publisher Location Must Be ON",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.ExtraBold,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = "To use the app as a Publisher, your phone's location permission and GPS must remain ON at all times for live security verification.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    border = BorderStroke(1.dp, ext.glassBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "Location Permission: ${if (hasPermission) "Granted" else "OFF (Required)"}",
                            style = MaterialTheme.typography.labelLarge,
                            color = if (hasPermission) ext.profitGreen else MaterialTheme.colorScheme.error
                        )
                        Text(
                            text = "Phone GPS Location: ${if (isGpsOn) "ON" else "OFF (Required)"}",
                            style = MaterialTheme.typography.labelLarge,
                            color = if (isGpsOn) ext.profitGreen else MaterialTheme.colorScheme.error
                        )
                    }
                }

                if (!hasPermission) {
                    FleearnPrimaryButton(
                        text = "Grant Location Permission",
                        onClick = onRequestPermission,
                        modifier = Modifier.fillMaxWidth(),
                        testTag = "pub_guard_grant_perm_btn"
                    )
                    OutlinedButton(
                        onClick = onOpenAppSettings,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("pub_guard_app_settings_btn")
                    ) {
                        Text("Open App Settings")
                    }
                } else if (!isGpsOn) {
                    FleearnPrimaryButton(
                        text = "Turn On Phone Location (GPS)",
                        onClick = onOpenLocationSettings,
                        modifier = Modifier.fillMaxWidth(),
                        testTag = "pub_guard_open_gps_btn"
                    )
                }

                OutlinedButton(
                    enabled = !isSyncing,
                    onClick = onRecheck,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("pub_guard_recheck_btn")
                ) {
                    Text(if (isSyncing) "Syncing Live Location..." else "Recheck & Resume")
                }

                TextButton(
                    onClick = onLogout,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("pub_guard_logout_btn")
                ) {
                    Text("Logout", color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

@Composable
private fun UserPostLoginLocationDialog(
    mandatory: Boolean = false,
    onLocationCaptured: (latitude: Double, longitude: Double, address: String) -> Unit,
    onSkip: () -> Unit
) {
    val context = LocalContext.current
    val ext = LocalFleearnColors.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val coroutineScope = rememberCoroutineScope()

    var hasPerm by remember { mutableStateOf(UserLocationManager.hasLocationPermission(context)) }
    var isGpsOn by remember { mutableStateOf(UserLocationManager.isDeviceLocationEnabled(context)) }
    var isCapturing by remember { mutableStateOf(false) }
    var permissionDeniedOnce by remember { mutableStateOf(false) }
    var statusNote by remember { mutableStateOf<String?>(null) }

    val attemptCaptureAndFinish: () -> Unit = {
        if (!isCapturing) {
            coroutineScope.launch {
                isCapturing = true
                statusNote = null
                val permNow = UserLocationManager.hasLocationPermission(context)
                val gpsNow = UserLocationManager.isDeviceLocationEnabled(context)
                hasPerm = permNow
                isGpsOn = gpsNow
                if (permNow && gpsNow) {
                    val captured = UserLocationManager.fetchCurrentLocation(context, forceFresh = true)
                    isCapturing = false
                    if (captured != null) {
                        onLocationCaptured(captured.latitude, captured.longitude, captured.address)
                    } else {
                        statusNote = "Unable to capture location. Keep GPS ON and try again."
                    }
                } else {
                    isCapturing = false
                }
            }
        }
    }

    val permLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        val granted = grants[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            grants[Manifest.permission.ACCESS_COARSE_LOCATION] == true ||
            UserLocationManager.hasLocationPermission(context)
        hasPerm = granted
        isGpsOn = UserLocationManager.isDeviceLocationEnabled(context)
        if (granted) {
            permissionDeniedOnce = false
            if (isGpsOn) {
                attemptCaptureAndFinish()
            } else {
                statusNote = "Permission granted. You can turn ON GPS to share location or tap Skip."
            }
        } else {
            permissionDeniedOnce = true
            statusNote = "Location access is optional. You can skip and continue using the app normally."
        }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                val nowPerm = UserLocationManager.hasLocationPermission(context)
                val nowGps = UserLocationManager.isDeviceLocationEnabled(context)
                val becameReady = (!hasPerm || !isGpsOn) && nowPerm && nowGps
                hasPerm = nowPerm
                isGpsOn = nowGps
                if (becameReady) {
                    attemptCaptureAndFinish()
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    AlertDialog(
        onDismissRequest = { if (!mandatory && !isCapturing) onSkip() },
        icon = {
            Icon(
                imageVector = Icons.Outlined.MyLocation,
                contentDescription = "Optional Location Sharing",
                tint = FleearnMagentaBright
            )
        },
        title = {
            Text(
                text = "Share Location (Optional)",
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Sharing your location is optional. You can allow it if you want, or tap Skip and use the app normally.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    border = BorderStroke(1.dp, ext.glassBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "Location Permission: ${if (hasPerm) "Allowed" else "Optional (Off)"}",
                            style = MaterialTheme.typography.labelMedium,
                            color = if (hasPerm) ext.profitGreen else MaterialTheme.colorScheme.onSurfaceVariant,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "Phone GPS: ${if (isGpsOn) "ON" else "OFF (Optional)"}",
                            style = MaterialTheme.typography.labelMedium,
                            color = if (isGpsOn) ext.profitGreen else MaterialTheme.colorScheme.onSurfaceVariant,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
                statusNote?.let {
                    Text(
                        text = it,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (!hasPerm && permissionDeniedOnce) {
                    TextButton(
                        onClick = { UserLocationManager.openAppSettings(context) },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("user_post_login_loc_settings_btn")
                    ) {
                        Text("Open App Settings")
                    }
                }
            }
        },
        confirmButton = {
            when {
                isCapturing -> {
                    Button(
                        enabled = false,
                        onClick = {},
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Capturing...")
                    }
                }
                !hasPerm -> {
                    FleearnPrimaryButton(
                        text = "Allow Location",
                        onClick = {
                            permLauncher.launch(
                                arrayOf(
                                    Manifest.permission.ACCESS_FINE_LOCATION,
                                    Manifest.permission.ACCESS_COARSE_LOCATION
                                )
                            )
                        },
                        testTag = "user_post_login_loc_allow_btn"
                    )
                }
                !isGpsOn -> {
                    FleearnPrimaryButton(
                        text = "Turn On GPS",
                        onClick = { UserLocationManager.openLocationSettings(context) },
                        testTag = "user_post_login_loc_gps_btn"
                    )
                }
                else -> {
                    FleearnPrimaryButton(
                        text = "Share Location",
                        onClick = attemptCaptureAndFinish,
                        testTag = "user_post_login_loc_capture_btn"
                    )
                }
            }
        },
        dismissButton = {
            if (!mandatory) {
                TextButton(
                    enabled = !isCapturing,
                    onClick = onSkip,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("user_post_login_loc_skip_btn")
                ) {
                    Text("Skip")
                }
            }
        }
    )
}

@Composable
private fun NotificationsCenterDialog(
    notifications: List<UserNotificationItem>,
    onRefresh: () -> Unit,
    onDismiss: () -> Unit
) {
    val ext = LocalFleearnColors.current
    LaunchedEffect(Unit) { onRefresh() }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Notifications", fontWeight = FontWeight.Bold) },
        text = {
            if (notifications.isEmpty()) {
                Text(
                    "No notifications yet.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                LazyColumn(
                    modifier = Modifier.heightIn(max = 380.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(notifications, key = { it.id }) { item ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (!item.isRead) ext.softAccentBg else MaterialTheme.colorScheme.surfaceVariant,
                            border = BorderStroke(1.dp, ext.glassBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Text(item.title, fontWeight = FontWeight.Bold, color = FleearnMagentaBright)
                                Text(item.body, style = MaterialTheme.typography.bodySmall)
                                if (item.createdAtIso.isNotBlank()) {
                                    Text(
                                        item.createdAtIso.take(19).replace("T", " "),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            FleearnPrimaryButton("Close", onClick = onDismiss)
        }
    )
}

@Composable
private fun UserPanelRoot(
    viewModel: FleearnViewModel,
    onOpenWebPortal: (title: String, url: String) -> Unit,
    onOpenPublisherChat: (buyerUid: String, publisherUid: String, title: String) -> Unit,
    onOpenNotifications: () -> Unit,
    onOpenAddAccountLogin: () -> Unit
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val recentThreads by viewModel.recentThreads.collectAsStateWithLifecycle()
    val callLogs by viewModel.callLogs.collectAsStateWithLifecycle()
    val blockedUids by viewModel.blockedUids.collectAsStateWithLifecycle()
    val favorites by viewModel.favorites.collectAsStateWithLifecycle()
    val callState by viewModel.sfuManager.callState.collectAsStateWithLifecycle()
    val strings = LocalFleearnStrings.current

    var selectedTab by remember { mutableStateOf("home") }
    var activeHomeAction by remember { mutableStateOf<HomeQuickAction?>(null) }
    var jobServiceSubPage by remember { mutableStateOf(JobServiceSubPage.NONE) }
    var showDepositScreen by remember { mutableStateOf(false) }
    var showSendMoneyScreen by remember { mutableStateOf(false) }
    var settingsSubPage by remember { mutableStateOf(SettingsSubPage.MAIN) }
    var isDiscoverChatOpen by remember { mutableStateOf(false) }
    LaunchedEffect(selectedTab) {
        if (selectedTab != "discover") {
            isDiscoverChatOpen = false
        }
        if (selectedTab != "job") {
            jobServiceSubPage = JobServiceSubPage.NONE
        }
    }

    val navTabs = remember(strings) {
        listOf(
            NavTabSpec("discover", strings.navDiscover, Icons.Outlined.Explore),
            NavTabSpec("job", strings.navJob, Icons.Outlined.WorkOutline),
            NavTabSpec("home", strings.navHome, Icons.Outlined.Home, isBoldCenter = true),
            NavTabSpec("reselling", strings.navReselling, Icons.Outlined.Sync),
            NavTabSpec("setting", strings.navSetting, Icons.Outlined.PersonOutline)
        )
    }

    val context = LocalContext.current
    val notificationPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { _ ->
        showDepositScreen = false
        showSendMoneyScreen = false
        jobServiceSubPage = JobServiceSubPage.NONE
        activeHomeAction = HomeQuickAction.NOTICE
    }

    val openDeposit: () -> Unit = {
        activeHomeAction = null
        showSendMoneyScreen = false
        jobServiceSubPage = JobServiceSubPage.NONE
        viewModel.loadLocalPaymentBanks()
        showDepositScreen = true
    }

    val openNotificationsCenter: () -> Unit = {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            notificationPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
        onOpenNotifications()
    }

    var pendingAcceptSfuCall by remember { mutableStateOf<SfuCallSessionInfo?>(null) }
    var pendingAcceptP2pCall by remember { mutableStateOf<P2pCallSignalInfo?>(null) }
    val incomingCallPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        val pendingSfu = pendingAcceptSfuCall
        pendingAcceptSfuCall = null
        if (pendingSfu != null) {
            val audioOk = grants[Manifest.permission.RECORD_AUDIO] == true ||
                ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
            val camOk = !pendingSfu.isVideo ||
                grants[Manifest.permission.CAMERA] == true ||
                ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
            if (audioOk && camOk) {
                viewModel.acceptIncomingCall(pendingSfu)
            } else {
                viewModel.showMessage("Microphone/Camera permission is required to answer calls.")
                viewModel.declineIncomingCall(pendingSfu)
            }
        }

        val pendingP2p = pendingAcceptP2pCall
        pendingAcceptP2pCall = null
        if (pendingP2p != null) {
            val audioOk = grants[Manifest.permission.RECORD_AUDIO] == true ||
                ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
            val camOk = !pendingP2p.isVideo ||
                grants[Manifest.permission.CAMERA] == true ||
                ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
            if (audioOk && camOk) {
                viewModel.acceptIncomingP2pCall(pendingP2p)
            } else {
                viewModel.showMessage("Microphone/Camera permission is required to answer calls.")
                viewModel.declineIncomingP2pCall(pendingP2p)
            }
        }
    }

    if (callState !is CallUiState.Idle) {
        ActiveSfuCallOverlay(
            callState = callState,
            eglBase = viewModel.sfuManager.eglBase,
            onAttachRenderers = viewModel.sfuManager::attachRenderers,
            onDetachRenderers = viewModel.sfuManager::detachRenderers,
            onToggleMute = viewModel.sfuManager::toggleMute,
            onToggleCamera = viewModel.sfuManager::toggleCamera,
            onToggleSpeaker = viewModel.sfuManager::toggleSpeaker,
            onSwitchCamera = viewModel.sfuManager::switchCamera,
            onEndCall = viewModel.sfuManager::endCall
        )
        return
    }

    if (jobServiceSubPage != JobServiceSubPage.NONE) {
        BackHandler { jobServiceSubPage = JobServiceSubPage.NONE }
    }

    var lastInteractionTick by remember { mutableLongStateOf(System.currentTimeMillis()) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.statusBars)
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        awaitPointerEvent(PointerEventPass.Initial)
                        lastInteractionTick = System.currentTimeMillis()
                    }
                }
            }
    ) {
        when {
            showDepositScreen -> {
                LaunchedEffect(Unit) {
                    viewModel.loadMyAutoPayRequests()
                    viewModel.loadP2pAds()
                    viewModel.loadMyP2pOrders()
                }
                WinterlandsCheckoutScreen(
                    purposeLabel = "Wallet Deposit",
                    localFeeBdt = state.ratesConfig.localPaymentFlatFeeBdt,
                    banks = state.localPaymentBanks,
                    isSubmitting = state.isLoading || state.isAutoPayBusy,
                    onBack = { showDepositScreen = false },
                    onCopyFeedback = { viewModel.showMessage(it) },
                    onVerifyLocalPayment = { trxId, baseAmt, purpose ->
                        viewModel.verifyLocalPaymentDeposit(trxId, baseAmt, purpose)
                        showDepositScreen = false
                    },
                    myPaymentRequests = state.myAutoPayRequests,
                    onRefreshPaymentRequests = viewModel::loadMyAutoPayRequests,
                    onSubmitAutoPayRequest = { method, baseAmt, senderMobile, trxId, purpose ->
                        viewModel.submitAutoPayPaymentRequest(method, baseAmt, senderMobile, trxId, purpose)
                    },
                    p2pAds = state.p2pAds,
                    myP2pOrders = state.myP2pOrders,
                    isP2pBusy = state.isP2pBusy,
                    onRefreshP2p = {
                        viewModel.loadP2pAds()
                        viewModel.loadMyP2pOrders()
                    },
                    onPlaceP2pOrder = viewModel::placeP2pOrder,
                    onOpenP2pOrder = viewModel::openP2pOrderChat
                )
            }

            showSendMoneyScreen -> {
                SendMoneyScreen(
                    profile = state.currentUser,
                    isLoading = state.isLoading,
                    isBiometricEnabled = state.isCurrentUserBiometricEnabled,
                    onRequestBiometricPin = viewModel::decryptCurrentUserBiometricPin,
                    onShowError = { viewModel.showMessage(it) },
                    onBack = { showSendMoneyScreen = false },
                    onSubmitSendMoney = { uid, amt, pin ->
                        viewModel.sendMoney(uid, amt, pin)
                        showSendMoneyScreen = false
                    }
                )
            }

            jobServiceSubPage == JobServiceSubPage.RECHARGE -> {
                MobileRechargeScreen(
                    profile = state.currentUser,
                    isLoading = state.isLoading,
                    onBack = { jobServiceSubPage = JobServiceSubPage.NONE },
                    onSubmitRecharge = { op, num, amt ->
                        viewModel.submitMobileRecharge(op, num, amt, null)
                        jobServiceSubPage = JobServiceSubPage.NONE
                    }
                )
            }

            jobServiceSubPage == JobServiceSubPage.DRIVE_OFFERS -> {
                DriveOffersScreen(
                    profile = state.currentUser,
                    driveOffers = state.jobMarketplace?.driveOffers.orEmpty(),
                    isLoading = state.isLoading,
                    onBack = { jobServiceSubPage = JobServiceSubPage.NONE },
                    onBuyDriveOffer = { op, num, price, offerId ->
                        viewModel.submitMobileRecharge(op, num, price, offerId)
                        jobServiceSubPage = JobServiceSubPage.NONE
                    }
                )
            }

            jobServiceSubPage == JobServiceSubPage.GAME_TOPUP -> {
                GameTopUpScreen(
                    profile = state.currentUser,
                    packages = state.jobMarketplace?.topUpPackages.orEmpty(),
                    isLoading = state.isLoading,
                    onBack = { jobServiceSubPage = JobServiceSubPage.NONE },
                    onSubmitTopUp = { game, pkgId, playerUid ->
                        viewModel.submitGameTopUp(game, pkgId, playerUid)
                        jobServiceSubPage = JobServiceSubPage.NONE
                    }
                )
            }

            activeHomeAction == HomeQuickAction.WITHDRAW -> {
                WithdrawScreen(
                    profile = state.currentUser,
                    isLoading = state.isLoading,
                    withdrawBanks = state.withdrawBanks,
                    isBiometricEnabled = state.isCurrentUserBiometricEnabled,
                    onRequestBiometricPin = viewModel::decryptCurrentUserBiometricPin,
                    onShowError = { viewModel.showMessage(it) },
                    onBack = { activeHomeAction = null },
                    onSubmitWithdraw = viewModel::submitWithdraw
                )
            }

            activeHomeAction == HomeQuickAction.TARGET_BONUS -> {
                TargetAndBonusScreen(
                    progress = state.targetProgress,
                    streakCount = state.currentUser?.streakCount ?: 0,
                    onBack = { activeHomeAction = null },
                    onClaim = viewModel::claimTargetOrBonus,
                    onClaimStreak = viewModel::claimDailyStreak
                )
            }

            activeHomeAction == HomeQuickAction.REFERRAL -> {
                ReferralScreen(
                    myUid = state.currentUser?.uid.orEmpty(),
                    referralData = state.referrals,
                    onRefresh = viewModel::loadReferrals,
                    onBack = { activeHomeAction = null }
                )
            }

            activeHomeAction == HomeQuickAction.COURSE -> {
                FeedScreen(
                    feedPosts = state.feedPosts,
                    onOpenUrl = onOpenWebPortal,
                    onRefresh = viewModel::loadFeedPosts,
                    onBack = { activeHomeAction = null }
                )
            }

            activeHomeAction == HomeQuickAction.POST_GIGS -> {
                LaunchedEffect(Unit) { viewModel.loadFreelanceHub(); viewModel.loadMyKyc() }
                PostGigsScreen(
                    kycVerified = state.myKycStatus.equals("VERIFIED", ignoreCase = true) || state.currentUser?.kycStatus.equals("VERIFIED", ignoreCase = true),
                    myGigs = state.myFreelanceGigs,
                    myOrders = state.myFreelanceOrders,
                    myUid = state.currentUser?.uid.orEmpty(),
                    isBusy = state.isLoading,
                    onBack = { activeHomeAction = null },
                    onOpenKyc = {
                        activeHomeAction = null
                        settingsSubPage = SettingsSubPage.MAIN
                        selectedTab = "setting"
                    },
                    onUploadThumb = { uri, cb -> viewModel.uploadWinterlandsMedia(uri, "gigs", false, cb) },
                    onCreateGig = viewModel::createFreelanceGig,
                    onDeleteGig = viewModel::deleteFreelanceGig,
                    onDeliverOrder = viewModel::deliverFreelanceOrder,
                    onReceiveOrder = viewModel::receiveFreelanceOrder
                )
            }

            activeHomeAction == HomeQuickAction.FREELANCE_COURSE -> {
                LaunchedEffect(Unit) { viewModel.loadCoursesHub(); viewModel.loadMyKyc() }
                CoursesHubScreen(
                    activePlan = state.currentUser?.activePlan ?: PlanTier.NONE,
                    kycVerified = state.myKycStatus.equals("VERIFIED", ignoreCase = true) || state.currentUser?.kycStatus.equals("VERIFIED", ignoreCase = true),
                    allCourses = state.courses,
                    myCourses = state.myCourses,
                    isBusy = state.isLoading,
                    onBack = { activeHomeAction = null },
                    onOpenKyc = {
                        activeHomeAction = null
                        settingsSubPage = SettingsSubPage.MAIN
                        selectedTab = "setting"
                    },
                    onSearch = { viewModel.loadCoursesHub(it) },
                    onUploadMedia = { uri, folder, isVid, cb -> viewModel.uploadWinterlandsMedia(uri, folder, isVid, cb) },
                    onCreateCourse = viewModel::createCourse,
                    onBuyCourse = viewModel::purchaseCourse,
                    onDeleteCourse = viewModel::deleteCourse
                )
            }

            activeHomeAction == HomeQuickAction.VIEW_MARKETPLACE -> {
                LaunchedEffect(Unit) { viewModel.loadFreelanceHub() }
                FreelanceMarketplaceScreen(
                    gigs = state.freelanceGigs,
                    myOrders = state.myFreelanceOrders,
                    myUid = state.currentUser?.uid.orEmpty(),
                    isBusy = state.isLoading,
                    onBack = { activeHomeAction = null },
                    onSearch = { viewModel.loadFreelanceHub(it) },
                    onOrderGig = viewModel::orderFreelanceGig,
                    onMessageSeller = { sellerUid, _ ->
                        viewModel.lookupPeerForDiscover(sellerUid)
                        activeHomeAction = null
                        selectedTab = "discover"
                    },
                    onDeliverOrder = viewModel::deliverFreelanceOrder,
                    onReceiveOrder = viewModel::receiveFreelanceOrder
                )
            }

            activeHomeAction == HomeQuickAction.POST_JOB -> {
                PostJobHubScreen(
                    profile = state.currentUser,
                    categories = state.jobMarketplace?.categories.orEmpty(),
                    postedJobs = state.userPostedJobs,
                    isLoading = state.isLoading,
                    onLoadPostedJobs = viewModel::loadUserPostedJobs,
                    onCreateMicroJob = { t, d, c, thumbs, p, s, region, fields ->
                        viewModel.createMicroJobWithUploads(t, d, c, thumbs, p, s, region, proofFields = fields)
                    },
                    onReviewSubmission = viewModel::reviewUserPostedJobSubmission,
                    onOpenUrl = { url -> onOpenWebPortal("Job Proof", url) },
                    onBack = { activeHomeAction = null }
                )
            }

            activeHomeAction == HomeQuickAction.NOTICE -> {
                NoticeScreen(
                    notices = state.notices,
                    onRefresh = viewModel::loadNotices,
                    onOpenUrl = { url -> onOpenWebPortal("Notice Attachment", url) },
                    onBack = { activeHomeAction = null }
                )
            }

            activeHomeAction == HomeQuickAction.LEADERBOARD -> {
                LeaderboardScreen(
                    entries = state.leaderboard,
                    teams = state.availableTeams,
                    onLoad = viewModel::loadLeaderboard,
                    onBack = { activeHomeAction = null }
                )
            }

            activeHomeAction == HomeQuickAction.TEAM -> {
                TeamScreen(
                    profile = state.currentUser,
                    members = state.myTeamMembers,
                    allTeams = state.availableTeams,
                    isLoading = state.isLoading,
                    onLoadMyTeam = viewModel::loadMyTeamMembers,
                    onLoadAllTeams = viewModel::loadPublicTeams,
                    onCreateTeam = viewModel::createTeam,
                    onSwitchTeam = viewModel::switchTeam,
                    onBack = { activeHomeAction = null }
                )
            }

            activeHomeAction == HomeQuickAction.TYPING_JOB -> {
                TypingJobScreen(
                    profile = state.currentUser,
                    isLoading = state.isLoading,
                    topicTitle = state.ratesConfig.typingJobTitle,
                    onBack = { activeHomeAction = null },
                    onSubmitArticle = viewModel::submitTypingJob
                )
            }

            activeHomeAction == HomeQuickAction.ADS_VIEW -> {
                AdsViewScreen(
                    profile = state.currentUser,
                    adLinks = state.ratesConfig.adViewLinks,
                    adViewState = state.dailyAdViewState,
                    onBack = { activeHomeAction = null },
                    onCompleteSlot = viewModel::completeAdViewSlot,
                    onLockSlotEarly = viewModel::lockAdViewSlot
                )
            }

            activeHomeAction == HomeQuickAction.SMM -> {
                SmmScreen(
                    profile = state.currentUser,
                    platforms = state.smmPlatforms,
                    claimedEmails = state.claimedSmmEmails,
                    isLoading = state.isLoading,
                    onRefresh = viewModel::loadSmmPlatforms,
                    onBack = { activeHomeAction = null },
                    onOpenUrl = onOpenWebPortal,
                    onClaimEmail = viewModel::claimSmmEmail,
                    onSubmitSmm = viewModel::submitDynamicSmmOrder
                )
            }

            activeHomeAction == HomeQuickAction.QUIZ_JOB -> {
                QuizJobScreen(
                    profile = state.currentUser,
                    questions = state.dailyQuizQuestions,
                    quizState = state.dailyQuizState,
                    isLoading = state.isLoading,
                    onBack = { activeHomeAction = null },
                    onSelectAnswer = viewModel::submitQuizAnswer,
                    onTimeout = viewModel::handleQuizTimeout,
                    todayQuiz = state.todayQuiz,
                    ratesConfig = state.ratesConfig,
                    onRefresh = viewModel::loadTodayQuiz
                )
            }

            activeHomeAction == HomeQuickAction.ROASTING_CAMPAIGN -> {
                RoastingCampaignScreen(
                    profile = state.currentUser,
                    roastingCurrent = state.roastingCurrent,
                    isLoading = state.isLoading,
                    onRefresh = viewModel::loadRoastingCampaign,
                    onSubmitComment = viewModel::submitRoastingComment,
                    onBack = { activeHomeAction = null }
                )
            }

            else -> {
                when (selectedTab) {
                    "setting" -> UserSettingsScreen(
                        profile = state.currentUser,
                        preferences = state.preferences,
                        transactions = state.transactions,
                        isLoading = state.isLoading,
                        initialSubPage = settingsSubPage,
                        appliedPromoValidation = state.appliedPromoValidation,
                        onValidatePromo = viewModel::validatePromoCode,
                        onClearPromo = viewModel::clearPromoValidation,
                        onNotificationsClick = openNotificationsCenter,
                        onDepositClick = openDeposit,
                        onUpdateProfile = viewModel::updateProfile,
                        onUpdatePin = viewModel::updatePin,
                        onToggleTotp = viewModel::toggleUserTotp,
                        onPurchasePlan = viewModel::purchasePlan,
                        onRenewPlan = viewModel::renewPlan,
                        onSubmitSupportOrReport = viewModel::submitSupportOrReport,
                        onSubmitFeedback = viewModel::submitFeedback,
                        onLoadTransactions = viewModel::loadTransactions,
                        onSetThemeDark = viewModel::setDarkTheme,
                        onSetLanguage = viewModel::setLanguage,
                        onSetCurrency = viewModel::setCurrency,
                        onSetPremiumCustomization = viewModel::setPremiumCustomization,
                        onSetCustomFont = viewModel::setCustomFont,
                        onUpgradeToPremiumClick = {
                            settingsSubPage = SettingsSubPage.PLANS
                            selectedTab = "setting"
                        },
                        onOpenUrl = onOpenWebPortal,
                        onLogout = viewModel::logout,
                        onDeleteAccount = viewModel::deleteAccount,
                        unreadNotificationCount = state.unreadNotificationCount,
                        audioTracks = state.audioTracks,
                        savedAccounts = state.savedAccounts,
                        onSetBgmSettings = viewModel::setBgmSettings,
                        onSelectCallerTune = viewModel::selectCallerTune,
                        onSwitchAccount = viewModel::switchSavedAccount,
                        onRemoveSavedAccount = viewModel::removeSavedAccount,
                        onAddAnotherAccount = onOpenAddAccountLogin,
                        onEnableBiometric = viewModel::enableBiometricForCurrentUser,
                        onDisableBiometric = viewModel::disableBiometricForCurrentUser,
                        onRequestBiometricPin = viewModel::decryptCurrentUserBiometricPin,
                        onShowError = { viewModel.showMessage(it) },
                        myKycStatus = state.myKycStatus,
                        myKycRequest = state.myKycRequest,
                        kycFeeBdt = state.ratesConfig.kycFeeBdt,
                        uniqueUidCheck = state.uniqueUidCheck,
                        onLoadMyKyc = viewModel::loadMyKyc,
                        onUploadKycPhoto = { uri, folder, cb -> viewModel.uploadWinterlandsMedia(uri, folder, false, cb) },
                        onSubmitKyc = viewModel::submitKyc,
                        onVerifyKycOtp = viewModel::verifyKycOtp,
                        onCheckUniqueUid = viewModel::checkUniqueUid,
                        onPurchaseUniqueUid = viewModel::purchaseUniqueUid,
                        onOpenInstantPay = { openDeposit() },
                        instantAiSupportUrl = state.ratesConfig.instantAiSupportUrl
                    )

                    "job" -> UserJobScreen(
                        profile = state.currentUser,
                        marketplace = state.jobMarketplace,
                        isLoading = state.isLoading,
                        unreadNotificationCount = state.unreadNotificationCount,
                        jobRegionFilter = state.jobRegionFilter,
                        jobRateSort = state.jobRateSort,
                        onNotificationsClick = openNotificationsCenter,
                        onDepositClick = openDeposit,
                        onOpenSendMoney = { showSendMoneyScreen = true },
                        onOpenMobileRecharge = { jobServiceSubPage = JobServiceSubPage.RECHARGE },
                        onOpenDriveOffers = { jobServiceSubPage = JobServiceSubPage.DRIVE_OFFERS },
                        onOpenGameTopUp = { jobServiceSubPage = JobServiceSubPage.GAME_TOPUP },
                        onSetRegionFilter = viewModel::setJobRegionFilter,
                        onSetRateSort = viewModel::setJobRateSort,
                        onRefreshCategory = { viewModel.loadUserFeeds() },
                        onAdClick = { ad ->
                            viewModel.recordAdImpression(ad.id)
                            ad.targetUrl?.takeIf { it.isNotBlank() }?.let { url ->
                                onOpenWebPortal(ad.title, url)
                            }
                        },
                        onCreateMicroJob = { t, d, c, thumbs, p, s, region, fields ->
                            viewModel.createMicroJobWithUploads(t, d, c, thumbs, p, s, region, proofFields = fields)
                        },
                        onSubmitJobProof = viewModel::submitMicroJobProof,
                        onReportProblem = { title, desc, tg ->
                            viewModel.submitSupportOrReport("REPORT", title, desc, tg)
                        }
                    )

                    "home" -> UserHomeScreen(
                        profile = state.currentUser,
                        banners = state.homeBanners,
                        unreadNotificationCount = state.unreadNotificationCount,
                        onNotificationsClick = openNotificationsCenter,
                        onDepositClick = openDeposit,
                        onActivatePlanClick = {
                            settingsSubPage = SettingsSubPage.PLANS
                            selectedTab = "setting"
                        },
                        onQuickAction = { action ->
                            activeHomeAction = action
                        },
                        onBannerClick = { banner ->
                            banner.targetUrl?.takeIf { it.isNotBlank() }?.let { url ->
                                onOpenWebPortal(banner.title, url)
                            }
                        }
                    )

                    "reselling" -> UserResellingScreen(
                        profile = state.currentUser,
                        feed = state.resellingFeed,
                        favorites = favorites,
                        myOrders = state.myResellOrders,
                        isLoading = state.isLoading,
                        unreadNotificationCount = state.unreadNotificationCount,
                        resellRegionFilter = state.resellRegionFilter,
                        onSetRegionFilter = viewModel::setResellRegionFilter,
                        onNotificationsClick = openNotificationsCenter,
                        onDepositClick = openDeposit,
                        onSearch = viewModel::searchReselling,
                        onLoadOrders = viewModel::loadResellOrders,
                        onToggleFavorite = viewModel::toggleFavoriteProduct,
                        onPlaceOrder = viewModel::placeResellOrder,
                        onBannerClick = { banner ->
                            banner.targetUrl?.takeIf { it.isNotBlank() }?.let { url ->
                                onOpenWebPortal(banner.title, url)
                            }
                        },
                        onAdClick = { ad ->
                            viewModel.recordAdImpression(ad.id)
                            ad.targetUrl?.takeIf { it.isNotBlank() }?.let { url ->
                                onOpenWebPortal(ad.title, url)
                            }
                        },
                        onOpenPublisherChat = onOpenPublisherChat,
                        onReportProblem = { title, desc, tg ->
                            viewModel.submitSupportOrReport("REPORT", title, desc, tg)
                        }
                    )

                    "discover" -> UserDiscoverScreen(
                        me = state.currentUser,
                        preferences = state.preferences,
                        unreadNotificationCount = state.unreadNotificationCount,
                        publisherChats = state.publisherChats,
                        onOpenPublisherChat = onOpenPublisherChat,
                        recentThreads = recentThreads,
                        callLogs = callLogs,
                        blockedUids = blockedUids,
                        blockedUsersRemote = state.blockedUsersRemote,
                        onLoadBlockedUsers = viewModel::loadBlockedUsersFromServer,
                        activePeerLookup = state.activePeerLookup,
                        discoverAdmins = emptyList(),
                        discoverGroups = state.discoverGroups,
                        activeGroupMessages = state.activeGroupMessages,
                        activeGroupInfo = state.activeGroupInfo,
                        callState = callState,
                        eglBase = viewModel.sfuManager.eglBase,
                        onAttachRenderers = viewModel.sfuManager::attachRenderers,
                        onDetachRenderers = viewModel.sfuManager::detachRenderers,
                        observeMessagesForPeer = viewModel::observeChatMessages,
                        onNotificationsClick = openNotificationsCenter,
                        onDepositClick = openDeposit,
                        onUpgradeToPremiumClick = {
                            settingsSubPage = SettingsSubPage.PLANS
                            selectedTab = "setting"
                        },
                        onLookupUid = viewModel::lookupPeerForDiscover,
                        onLoadAdmins = {},
                        onLoadGroups = viewModel::loadDiscoverGroups,
                        onLoadGroupMessages = viewModel::loadDiscoverGroupMessages,
                        onLoadGroupInfo = viewModel::loadDiscoverGroupInfo,
                        onDismissGroupInfo = viewModel::clearDiscoverGroupInfo,
                        onSendGroupMessage = viewModel::sendDiscoverGroupMessage,
                        onSendGroupAttachment = viewModel::sendDiscoverGroupAttachment,
                        onSendGroupVoiceNote = viewModel::sendDiscoverGroupVoiceNote,
                        onStartGroupCall = viewModel::startDiscoverGroupCall,
                        onSendMessage = viewModel::sendDiscoverMessage,
                        onSendAttachment = viewModel::sendDiscoverAttachment,
                        onSendVoiceNote = viewModel::sendDiscoverVoiceNote,
                        onStartCall = viewModel::startDiscoverCall,
                        onPermissionDenied = { msg -> viewModel.showMessage(msg) },
                        onToggleMute = viewModel.sfuManager::toggleMute,
                        onToggleCamera = viewModel.sfuManager::toggleCamera,
                        onToggleSpeaker = viewModel.sfuManager::toggleSpeaker,
                        onSwitchCamera = viewModel.sfuManager::switchCamera,
                        onEndCall = viewModel.sfuManager::endCall,
                        onUpdatePrivacy = viewModel::updateDiscoverPrivacy,
                        onBlockUid = viewModel::blockUser,
                        onUnblockUid = viewModel::unblockUser,
                        onDeleteThread = viewModel::deleteChatThread,
                        onToggleMuteThread = viewModel::toggleMuteThread,
                        onRenameThread = viewModel::setThreadCustomName,
                        onJoinGroupInbox = viewModel::joinDiscoverGroupInbox,
                        onLeaveGroupInbox = viewModel::leaveDiscoverGroupInbox,
                        onChatActiveChanged = { isDiscoverChatOpen = it }
                    )
                }
            }
        }

        val showBottomNav = !showDepositScreen &&
            !showSendMoneyScreen &&
            jobServiceSubPage == JobServiceSubPage.NONE &&
            activeHomeAction == null &&
            !(selectedTab == "discover" && isDiscoverChatOpen)

        if (showBottomNav) {
            FloatingGlassBottomNavBar(
                tabs = navTabs,
                selectedRoute = selectedTab,
                onSelect = {
                    lastInteractionTick = System.currentTimeMillis()
                    showDepositScreen = false
                    showSendMoneyScreen = false
                    jobServiceSubPage = JobServiceSubPage.NONE
                    activeHomeAction = null
                    settingsSubPage = SettingsSubPage.MAIN
                    selectedTab = it
                },
                lastInteractionTick = lastInteractionTick,
                modifier = Modifier.align(Alignment.BottomCenter)
            )
        }
    }

    state.incomingP2pCall?.let { incoming ->
        AlertDialog(
            onDismissRequest = { viewModel.declineIncomingP2pCall(incoming) },
            title = {
                Text(if (incoming.isVideo) "Incoming Video Call" else "Incoming Voice Call")
            },
            text = {
                Text("${incoming.callerName} (UID: ${incoming.callerUid}) is calling you (Direct WebRTC).")
            },
            confirmButton = {
                FleearnPrimaryButton(
                    text = "Accept",
                    onClick = {
                        val needed = buildList {
                            add(Manifest.permission.RECORD_AUDIO)
                            if (incoming.isVideo) add(Manifest.permission.CAMERA)
                        }
                        val missing = needed.filter {
                            ContextCompat.checkSelfPermission(context, it) != PackageManager.PERMISSION_GRANTED
                        }
                        if (missing.isEmpty()) {
                            viewModel.acceptIncomingP2pCall(incoming)
                        } else {
                            pendingAcceptP2pCall = incoming
                            incomingCallPermLauncher.launch(missing.toTypedArray())
                        }
                    },
                    testTag = "accept_incoming_p2p_call_btn"
                )
            },
            dismissButton = {
                TextButton(
                    onClick = { viewModel.declineIncomingP2pCall(incoming) },
                    modifier = Modifier.testTag("decline_incoming_p2p_call_btn")
                ) {
                    Text("Decline", color = MaterialTheme.colorScheme.error)
                }
            }
        )
    }

    state.incomingSfuCall?.let { incoming ->
        AlertDialog(
            onDismissRequest = { viewModel.declineIncomingCall(incoming) },
            title = {
                Text(if (incoming.isVideo) "Incoming Video Call" else "Incoming Voice Call")
            },
            text = {
                Text("${incoming.callerName} (UID: ${incoming.callerUid}) is calling you.")
            },
            confirmButton = {
                FleearnPrimaryButton(
                    text = "Accept",
                    onClick = {
                        val needed = buildList {
                            add(Manifest.permission.RECORD_AUDIO)
                            if (incoming.isVideo) add(Manifest.permission.CAMERA)
                        }
                        val missing = needed.filter {
                            ContextCompat.checkSelfPermission(context, it) != PackageManager.PERMISSION_GRANTED
                        }
                        if (missing.isEmpty()) {
                            viewModel.acceptIncomingCall(incoming)
                        } else {
                            pendingAcceptSfuCall = incoming
                            incomingCallPermLauncher.launch(missing.toTypedArray())
                        }
                    },
                    testTag = "accept_incoming_call_btn"
                )
            },
            dismissButton = {
                TextButton(
                    onClick = { viewModel.declineIncomingCall(incoming) },
                    modifier = Modifier.testTag("decline_incoming_call_btn")
                ) {
                    Text("Decline", color = MaterialTheme.colorScheme.error)
                }
            }
        )
    }
}

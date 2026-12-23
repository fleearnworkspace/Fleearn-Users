package com.example.ui.publisher

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.core.localization.LocalAppCurrency
import com.example.core.localization.LocalFleearnStrings
import com.example.core.localization.formatMoney
import com.example.data.remote.PeerKeyLookupResponse
import com.example.data.remote.PublisherDashboardResponse
import com.example.domain.logic.FleearnDomainEngine
import com.example.domain.model.*
import com.example.ui.components.*
import com.example.ui.theme.FleearnMagenta
import com.example.ui.theme.FleearnMagentaBright
import com.example.ui.theme.FleearnMagentaDark
import com.example.ui.theme.LocalFleearnColors
import com.example.ui.theme.LocalFleearnFontFamily
import com.example.ui.user.CreateMicroJobDialog
import com.example.ui.user.FreelanceMarketplaceScreen
import com.example.ui.user.NoticeScreen
import com.example.ui.user.PublisherP2pHubScreen
import com.example.ui.user.WithdrawScreen

@Composable
fun PublisherPanelRoot(
    profile: UserProfile?,
    dashboard: PublisherDashboardResponse?,
    categories: List<JobCategory>,
    notices: List<NoticeItem>,
    isLoading: Boolean,
    unreadNotificationCount: Int = 0,
    withdrawBanks: WithdrawBankSettings = WithdrawBankSettings(),
    isBiometricEnabled: Boolean = false,
    onRequestBiometricPin: () -> String? = { null },
    onShowError: (String) -> Unit = {},
    publisherChats: List<PublisherChatThreadSummary> = emptyList(),
    activePeerLookup: PeerKeyLookupResponse? = null,
    onLookupPeerUid: (String) -> Unit = {},
    onToggleMuteThread: (String) -> Unit = {},
    onBlockUid: (uid: String, name: String) -> Unit = { _, _ -> },
    onUnblockUid: (uid: String) -> Unit = {},
    p2pSellerSummary: P2pSellerSummary = P2pSellerSummary(),
    isP2pBusy: Boolean = false,
    onLoadP2pSellerSummary: () -> Unit = {},
    onCreateP2pAd: (rateBdtPerFsd: Double, releaseMinutes: Int, instructions: String, banks: List<String>, activeDays: Int, onSuccess: () -> Unit) -> Unit = { _, _, _, _, _, _ -> },
    onToggleP2pAd: (String) -> Unit = {},
    onOpenP2pOrderChat: (String) -> Unit = {},
    freelanceGigs: List<FreelanceGig> = emptyList(),
    myFreelanceOrders: List<FreelanceOrder> = emptyList(),
    onLoadFreelanceHub: (String?) -> Unit = {},
    onOrderGig: (String, String) -> Unit = { _, _ -> },
    onDeliverOrder: (String, String) -> Unit = { _, _ -> },
    onReceiveOrder: (String) -> Unit = {},
    onRefreshChats: () -> Unit = {},
    onNotificationsClick: () -> Unit,
    onDepositClick: () -> Unit,
    onCreateMicroJob: (String, String, String, List<Uri>, Double, Int, String, List<MicroJobProofField>) -> Unit,
    onCreateAd: (String, Uri?, Boolean, String, String?) -> Unit,
    onCreateProduct: (String, String, String, List<Uri>, Int, Double, Double, List<ProductVariantBox>, String) -> Unit,
    onReviewJobSubmission: (submissionId: String, status: String) -> Unit = { _, _ -> },
    onConfirmResellOrder: (orderId: String, status: String) -> Unit = { _, _ -> },
    onOpenBuyerChat: (buyerUid: String, publisherUid: String, title: String) -> Unit = { _, _, _ -> },
    onSubmitSupportOrReport: (type: String, title: String, desc: String, telegram: String) -> Unit = { _, _, _, _ -> },
    onSubmitFeedback: (stars: Int, comment: String) -> Unit = { _, _ -> },
    onSubmitWithdraw: (String, String, Double, String, BankDetailsPayload?) -> Unit,
    onLoadNotices: () -> Unit,
    onOpenUrl: (String) -> Unit,
    onLogout: () -> Unit,
    profileTabContent: @Composable () -> Unit = {}
) {
    val strings = LocalFleearnStrings.current
    var selectedTab by remember { mutableStateOf("dashboard") }
    var subView by remember { mutableStateOf<String?>(null) }

    val dynamicJobCategories = remember(dashboard?.jobCategories, categories) {
        val dyn = dashboard?.jobCategories.orEmpty()
        if (dyn.isNotEmpty()) dyn.map { JobCategory(it.id, it.name) } else categories
    }
    val productCategories = remember(dashboard?.productCategories) {
        dashboard?.productCategories.orEmpty()
    }

    if (subView != null) {
        BackHandler { subView = null }
    }

    when (subView) {
        "withdraw" -> {
            Box(modifier = Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.statusBars)) {
                WithdrawScreen(
                    profile = profile,
                    isLoading = isLoading,
                    withdrawBanks = withdrawBanks,
                    isBiometricEnabled = isBiometricEnabled,
                    onRequestBiometricPin = onRequestBiometricPin,
                    onShowError = onShowError,
                    onBack = { subView = null },
                    onSubmitWithdraw = onSubmitWithdraw
                )
            }
            return
        }
        "notice" -> {
            Box(modifier = Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.statusBars)) {
                NoticeScreen(
                    notices = notices,
                    onRefresh = onLoadNotices,
                    onOpenUrl = onOpenUrl,
                    onBack = { subView = null }
                )
            }
            return
        }
        "p2p" -> {
            Box(modifier = Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.statusBars)) {
                PublisherP2pHubScreen(
                    profile = profile,
                    summary = p2pSellerSummary,
                    isBusy = isP2pBusy || isLoading,
                    onBack = { subView = null },
                    onRefresh = onLoadP2pSellerSummary,
                    onCreateAd = onCreateP2pAd,
                    onToggleAd = onToggleP2pAd,
                    onOpenOrderChat = onOpenP2pOrderChat
                )
            }
            return
        }
    }

    val tabs = remember(strings) {
        listOf(
            NavTabSpec("create", strings.navCreate, Icons.Filled.AddCircleOutline),
            NavTabSpec("dashboard", "Panel", Icons.Filled.Dashboard, isBoldCenter = true),
            NavTabSpec("chat", "Chat", Icons.Filled.Chat),
            NavTabSpec("gigs", "Gigs", Icons.Filled.WorkOutline),
            NavTabSpec("explore", strings.navExplore, Icons.Filled.Explore),
            NavTabSpec("profile", "Profile", Icons.Filled.Person)
        )
    }

    Box(modifier = Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.statusBars)) {
        when (selectedTab) {
            "create" -> PublisherCreateTab(
                profile = profile,
                categories = dynamicJobCategories,
                productCategories = productCategories,
                isLoading = isLoading,
                onOpenP2p = { subView = "p2p" },
                onCreateMicroJob = onCreateMicroJob,
                onCreateAd = onCreateAd,
                onCreateProduct = onCreateProduct
            )
            "dashboard" -> PublisherDashboardTab(
                profile = profile,
                dashboard = dashboard,
                unreadNotificationCount = unreadNotificationCount,
                publisherChats = publisherChats,
                freelanceOrdersCount = myFreelanceOrders.size,
                p2pActiveOrdersCount = p2pSellerSummary.activeOrders.size,
                onBrowseGigs = { selectedTab = "gigs" },
                onOpenChatTab = {
                    onRefreshChats()
                    selectedTab = "chat"
                },
                onRefreshChats = onRefreshChats,
                onNotificationsClick = onNotificationsClick,
                onDepositClick = onDepositClick,
                onQuickOption = { opt -> subView = opt },
                onReviewJobSubmission = onReviewJobSubmission,
                onConfirmResellOrder = onConfirmResellOrder,
                onOpenBuyerChat = onOpenBuyerChat,
                onSubmitSupportOrReport = onSubmitSupportOrReport,
                onSubmitFeedback = onSubmitFeedback,
                onOpenUrl = onOpenUrl,
                onLogout = onLogout
            )
            "chat" -> {
                LaunchedEffect(Unit) {
                    onRefreshChats()
                    onLoadP2pSellerSummary()
                }
                PublisherChatHubTab(
                    profile = profile,
                    chats = publisherChats,
                    p2pOrders = p2pSellerSummary.activeOrders,
                    activePeerLookup = activePeerLookup,
                    onLookupUid = onLookupPeerUid,
                    onRefresh = {
                        onRefreshChats()
                        onLoadP2pSellerSummary()
                    },
                    onOpenChat = { peerUid, peerName ->
                        onOpenBuyerChat(peerUid, profile?.uid.orEmpty(), peerName)
                    },
                    onOpenP2pOrderChat = onOpenP2pOrderChat,
                    onToggleMute = onToggleMuteThread,
                    onBlockUid = onBlockUid,
                    onUnblockUid = onUnblockUid
                )
            }
            "gigs" -> {
                LaunchedEffect(Unit) { onLoadFreelanceHub(null) }
                FreelanceMarketplaceScreen(
                    gigs = freelanceGigs,
                    myOrders = myFreelanceOrders,
                    myUid = profile?.uid.orEmpty(),
                    isBusy = isLoading,
                    onBack = { selectedTab = "dashboard" },
                    onSearch = { q -> onLoadFreelanceHub(q.ifBlank { null }) },
                    onOrderGig = onOrderGig,
                    onMessageSeller = { sellerUid, sellerName ->
                        onOpenBuyerChat(profile?.uid.orEmpty(), sellerUid, sellerName)
                    },
                    onDeliverOrder = onDeliverOrder,
                    onReceiveOrder = onReceiveOrder
                )
            }
            "explore" -> PublisherExploreTab(dashboard = dashboard)
            "profile" -> profileTabContent()
        }

        FloatingGlassBottomNavBar(
            tabs = tabs,
            selectedRoute = selectedTab,
            onSelect = { selectedTab = it },
            modifier = Modifier.align(Alignment.BottomCenter)
        )
    }
}

@Composable
private fun PublisherCreateTab(
    profile: UserProfile?,
    categories: List<JobCategory>,
    productCategories: List<MarketplaceCategory>,
    isLoading: Boolean,
    onOpenP2p: () -> Unit,
    onCreateMicroJob: (String, String, String, List<Uri>, Double, Int, String, List<MicroJobProofField>) -> Unit,
    onCreateAd: (String, Uri?, Boolean, String, String?) -> Unit,
    onCreateProduct: (String, String, String, List<Uri>, Int, Double, Double, List<ProductVariantBox>, String) -> Unit
) {
    var showCreateJob by remember { mutableStateOf(false) }
    var showCreateAd by remember { mutableStateOf(false) }
    var showCreateProduct by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 110.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text("Publisher Creation Suite", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
        }
        item {
            PublisherCreateCard(
                title = "Create Micro Job",
                subtitle = "Post tasks for Fleearn workers (+10% platform service fee)",
                icon = Icons.Filled.Work,
                onClick = { showCreateJob = true }
            )
        }
        item {
            PublisherCreateCard(
                title = "Create Ads Campaign",
                subtitle = "Upload banner image/video • Free to 36 Months packages",
                icon = Icons.Filled.Campaign,
                onClick = { showCreateAd = true }
            )
        }
        item {
            PublisherCreateCard(
                title = "Product Post (Reselling)",
                subtitle = "Upload up to 7 images • 10% placement fee of Admin Price",
                icon = Icons.Filled.ShoppingBag,
                onClick = { showCreateProduct = true }
            )
        }
        item {
            PublisherCreateCard(
                title = "P2P FSD Marketplace & Escrow",
                subtitle = "Sell FSD • Create Ads (10 BDT + 0.10/day) • Manage Orders & History",
                icon = Icons.Filled.SwapHoriz,
                onClick = onOpenP2p
            )
        }
    }

    if (showCreateJob) {
        CreateMicroJobDialog(
            categories = categories,
            balanceBdt = profile?.balanceBdt ?: 0.0,
            isLoading = isLoading,
            onDismiss = { showCreateJob = false },
            onConfirm = { t, d, c, thumbs, p, s, region, proofFields ->
                showCreateJob = false
                onCreateMicroJob(t, d, c, thumbs, p, s, region, proofFields)
            }
        )
    }

    if (showCreateAd) {
        CreateAdCampaignDialog(
            isLoading = isLoading,
            onDismiss = { showCreateAd = false },
            onConfirm = { title, uri, isVid, packageCode, targetUrl ->
                showCreateAd = false
                onCreateAd(title, uri, isVid, packageCode, targetUrl)
            }
        )
    }

    if (showCreateProduct) {
        CreateProductPostDialog(
            productCategories = productCategories,
            isLoading = isLoading,
            onDismiss = { showCreateProduct = false },
            onConfirm = { t, d, c, imgs, slots, adminP, resellP, variants, regionType ->
                showCreateProduct = false
                onCreateProduct(t, d, c, imgs, slots, adminP, resellP, variants, regionType)
            }
        )
    }
}

@Composable
private fun PublisherCreateCard(title: String, subtitle: String, icon: ImageVector, onClick: () -> Unit) {
    FleearnLuxuryCard(onClick = onClick, modifier = Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            Icon(icon, contentDescription = title, tint = FleearnMagenta, modifier = Modifier.size(34.dp))
            Spacer(Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Icon(Icons.Filled.ChevronRight, contentDescription = null)
        }
    }
}

@Composable
private fun PublisherKpiPill(label: String, value: String, modifier: Modifier = Modifier) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = Color.Black.copy(alpha = 0.22f),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f)),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = value,
                color = Color.White,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.ExtraBold,
                maxLines = 1
            )
            Text(
                text = label,
                color = Color.White.copy(alpha = 0.78f),
                style = MaterialTheme.typography.labelSmall,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun PublisherDashboardTab(
    profile: UserProfile?,
    dashboard: PublisherDashboardResponse?,
    unreadNotificationCount: Int,
    publisherChats: List<PublisherChatThreadSummary>,
    freelanceOrdersCount: Int,
    p2pActiveOrdersCount: Int,
    onBrowseGigs: () -> Unit,
    onOpenChatTab: () -> Unit,
    onRefreshChats: () -> Unit,
    onNotificationsClick: () -> Unit,
    onDepositClick: () -> Unit,
    onQuickOption: (String) -> Unit,
    onReviewJobSubmission: (submissionId: String, status: String) -> Unit,
    onConfirmResellOrder: (orderId: String, status: String) -> Unit,
    onOpenBuyerChat: (buyerUid: String, publisherUid: String, title: String) -> Unit,
    onSubmitSupportOrReport: (type: String, title: String, desc: String, telegram: String) -> Unit,
    onSubmitFeedback: (stars: Int, comment: String) -> Unit,
    onOpenUrl: (String) -> Unit,
    onLogout: () -> Unit
) {
    val currency = LocalAppCurrency.current
    val ext = LocalFleearnColors.current
    var activeListModal by remember { mutableStateOf<String?>(null) }
    var selectedJobForSubmissions by remember { mutableStateOf<MicroJob?>(null) }
    var supportOrReportType by remember { mutableStateOf<String?>(null) }
    var showFeedbackDialog by remember { mutableStateOf(false) }

    val pendingOrders = remember(dashboard?.myOrders) {
        dashboard?.myOrders.orEmpty().filter { it.status.equals("PENDING", ignoreCase = true) }
    }

    val quickOptions = listOf(
        Triple("submissions", "Jobs (${dashboard?.myJobs?.size ?: 0})", Icons.Filled.AssignmentTurnedIn),
        Triple("campaigns", "Campaigns (${dashboard?.myAds?.size ?: 0})", Icons.Filled.Campaign),
        Triple("orders", "Orders (${dashboard?.myOrders?.size ?: 0})", Icons.Filled.Inventory),
        Triple("messages", "Messages (${publisherChats.size})", Icons.Filled.Chat),
        Triple("p2p", "P2P ($p2pActiveOrdersCount)", Icons.Filled.SwapHorizontalCircle),
        Triple("notice", "Notice", Icons.Filled.Notifications),
        Triple("withdraw", "Withdraw", Icons.Filled.AccountBalanceWallet),
        Triple("support", "Support", Icons.Filled.SupportAgent),
        Triple("report", "Report", Icons.Filled.Flag),
        Triple("feedback", "Feedback", Icons.Filled.RateReview)
    )

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 110.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            FleearnTopUserHeader(
                profile = profile,
                onNotificationsClick = onNotificationsClick,
                onDepositClick = onDepositClick,
                unreadNotificationCount = unreadNotificationCount
            )
        }
        item {
            Surface(
                shape = RoundedCornerShape(24.dp),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.16f)),
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)
            ) {
                Box(
                    modifier = Modifier
                        .background(Brush.linearGradient(listOf(FleearnMagentaDark, FleearnMagenta, Color(0xFFFF4D94))))
                        .padding(18.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text("Publisher & Client Wallet", color = Color.White.copy(alpha = 0.85f), style = MaterialTheme.typography.labelMedium)
                                Text(
                                    formatMoney(profile?.balanceBdt ?: 0.0, currency),
                                    color = Color.White,
                                    fontFamily = LocalFleearnFontFamily.current,
                                    fontSize = 27.sp,
                                    fontWeight = FontWeight.ExtraBold
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(50.dp),
                                color = Color.Black.copy(alpha = 0.25f)
                            ) {
                                Text(
                                    text = "CLIENT HUB",
                                    color = Color.White,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                )
                            }
                        }
                        if (!profile?.organizationName.isNullOrBlank()) {
                            Text(
                                "Org: ${profile?.organizationName}",
                                color = ext.goldAccent,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            PublisherKpiPill("Jobs", "${dashboard?.myJobs?.size ?: 0}", Modifier.weight(1f))
                            PublisherKpiPill("Ads", "${dashboard?.myAds?.size ?: 0}", Modifier.weight(1f))
                            PublisherKpiPill("Resell", "${dashboard?.myOrders?.size ?: 0}", Modifier.weight(1f))
                            PublisherKpiPill("Gigs", "$freelanceOrdersCount", Modifier.weight(1f))
                        }
                    }
                }
            }
        }
        item {
            FleearnLuxuryCard(
                onClick = onBrowseGigs,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .testTag("pub_hire_freelancer_card")
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = FleearnMagenta.copy(alpha = 0.16f),
                        modifier = Modifier.size(48.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Filled.WorkOutline, contentDescription = "Hire Freelancers", tint = FleearnMagentaBright)
                        }
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            "Browse Posted Gigs & Hire",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            "Order with escrow protection, message sellers & track deliveries",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Icon(Icons.Filled.ChevronRight, contentDescription = null, tint = FleearnMagentaBright)
                }
            }
        }
        if (pendingOrders.isNotEmpty()) {
            item {
                Column(modifier = Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Pending Delivery Confirmations (${pendingOrders.size})",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = FleearnMagentaBright
                    )
                    pendingOrders.forEach { order ->
                        PublisherOrderCard(
                            order = order,
                            publisherUid = profile?.uid.orEmpty(),
                            onConfirmResellOrder = onConfirmResellOrder,
                            onOpenBuyerChat = { bUid, pUid, title -> onOpenBuyerChat(bUid, pUid, title) }
                        )
                    }
                }
            }
        }
        item {
            Column(modifier = Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                quickOptions.chunked(3).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        row.forEach { (key, label, icon) ->
                            FleearnLuxuryCard(
                                onClick = {
                                    when (key) {
                                        "notice", "withdraw", "p2p" -> onQuickOption(key)
                                        "support" -> supportOrReportType = "SUPPORT"
                                        "report" -> supportOrReportType = "REPORT"
                                        "feedback" -> showFeedbackDialog = true
                                        "messages" -> {
                                            onRefreshChats()
                                            onOpenChatTab()
                                        }
                                        else -> {
                                            selectedJobForSubmissions = null
                                            activeListModal = key
                                        }
                                    }
                                },
                                modifier = Modifier.weight(1f).heightIn(min = 86.dp).testTag("pub_quick_$key")
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                                    Icon(icon, contentDescription = label, tint = ext.goldAccent)
                                    Spacer(Modifier.height(6.dp))
                                    Text(label, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }
                        repeat(3 - row.size) {
                            Spacer(Modifier.weight(1f))
                        }
                    }
                }
            }
        }
        item {
            Box(modifier = Modifier.padding(horizontal = 16.dp)) {
                FleearnPrimaryButton("Logout Publisher Session", icon = Icons.Filled.Logout, onClick = onLogout, modifier = Modifier.fillMaxWidth())
            }
        }
    }

    activeListModal?.let { modal ->
        AlertDialog(
            onDismissRequest = {
                selectedJobForSubmissions = null
                activeListModal = null
            },
            title = {
                val focusedJobTitle = selectedJobForSubmissions?.title
                val heading = when {
                    modal == "submissions" && focusedJobTitle != null -> focusedJobTitle
                    modal == "submissions" -> "MY JOBS & SUBMISSIONS"
                    else -> modal.uppercase()
                }
                Text(heading, fontWeight = FontWeight.Bold)
            },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    when (modal) {
                        "submissions" -> {
                            val jobs = dashboard?.myJobs.orEmpty()
                            val allSubs = dashboard?.myJobSubmissions.orEmpty()
                            val focusedJob = selectedJobForSubmissions
                            if (focusedJob == null) {
                                if (jobs.isEmpty()) Text("No job posts created yet.")
                                jobs.forEach { job ->
                                    val subsCount = allSubs.count { it.jobId == job.id }
                                    val pendingCount = allSubs.count { it.jobId == job.id && it.status == "PENDING" }
                                    FleearnLuxuryCard(
                                        onClick = { selectedJobForSubmissions = job },
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(job.title, fontWeight = FontWeight.Bold)
                                        Text(
                                            "${job.remainingSlots}/${job.totalSlots} slots left • ${job.pricePerSlotBdt} BDT/slot",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Text(
                                            "Submissions: $subsCount ($pendingCount pending) • Tap to review",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = FleearnMagenta,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            } else {
                                TextButton(onClick = { selectedJobForSubmissions = null }) {
                                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Back to Jobs")
                                }
                                val matchingSubs = allSubs.filter { it.jobId == focusedJob.id }
                                if (matchingSubs.isEmpty()) {
                                    Text("No worker submissions for this job yet.")
                                } else {
                                    matchingSubs.forEach { sub ->
                                        FleearnLuxuryCard(modifier = Modifier.fillMaxWidth()) {
                                            Text(
                                                "${sub.workerName.ifBlank { "Worker" }} (UID: ${sub.workerUid})",
                                                fontWeight = FontWeight.Bold
                                            )
                                            Text("Status: ${sub.status} • Reward: ${sub.rewardBdt} BDT", style = MaterialTheme.typography.labelSmall)
                                            Spacer(Modifier.height(4.dp))
                                            Text(sub.proofText, style = MaterialTheme.typography.bodySmall)
                                            if (!sub.proofMediaUrl.isNullOrBlank()) {
                                                TextButton(onClick = { onOpenUrl(sub.proofMediaUrl) }) {
                                                    Text("View Proof Screenshot")
                                                }
                                            }
                                            if (sub.status == "PENDING") {
                                                Spacer(Modifier.height(6.dp))
                                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                    FleearnPrimaryButton(
                                                        "Approve",
                                                        onClick = { onReviewJobSubmission(sub.id, "APPROVED") },
                                                        modifier = Modifier.weight(1f)
                                                    )
                                                    OutlinedButton(
                                                        onClick = { onReviewJobSubmission(sub.id, "REJECTED") },
                                                        modifier = Modifier.weight(1f).height(48.dp)
                                                    ) {
                                                        Text("Reject", color = MaterialTheme.colorScheme.error)
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        "campaigns" -> {
                            val ads = dashboard?.myAds.orEmpty()
                            if (ads.isEmpty()) Text("No active ad campaigns yet.")
                            ads.forEach { ad ->
                                FleearnLuxuryCard(modifier = Modifier.fillMaxWidth()) {
                                    Text(ad.title, fontWeight = FontWeight.Bold)
                                    Text(
                                        "${ad.durationDays}d • Status: ${ad.status} • Views: ${ad.viewCount}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    if (!ad.targetUrl.isNullOrBlank()) {
                                        Text(
                                            "Link: ${ad.targetUrl}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = FleearnMagenta
                                        )
                                    }
                                }
                            }
                        }

                        "orders" -> {
                            val orders = dashboard?.myOrders.orEmpty()
                            if (orders.isEmpty()) Text("No reselling orders yet.")
                            orders.forEach { order ->
                                PublisherOrderCard(
                                    order = order,
                                    publisherUid = profile?.uid.orEmpty(),
                                    onConfirmResellOrder = onConfirmResellOrder,
                                    onOpenBuyerChat = { bUid, pUid, title ->
                                        activeListModal = null
                                        onOpenBuyerChat(bUid, pUid, title)
                                    }
                                )
                            }
                        }

                        "messages" -> {
                            if (publisherChats.isEmpty()) {
                                Text("No buyer messages yet.")
                            } else {
                                publisherChats.forEach { thread ->
                                    FleearnLuxuryCard(
                                        onClick = {
                                            activeListModal = null
                                            onOpenBuyerChat(
                                                thread.buyerUid,
                                                profile?.uid.orEmpty(),
                                                thread.buyerName.ifBlank { thread.buyerUid }
                                            )
                                        },
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            if (!thread.buyerPhotoUrl.isNullOrBlank()) {
                                                AsyncImage(
                                                    model = thread.buyerPhotoUrl,
                                                    contentDescription = thread.buyerName,
                                                    contentScale = ContentScale.Crop,
                                                    modifier = Modifier.size(40.dp).clip(CircleShape)
                                                )
                                            } else {
                                                Box(
                                                    modifier = Modifier
                                                        .size(40.dp)
                                                        .clip(CircleShape)
                                                        .background(ext.softAccentBg),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    Icon(Icons.Filled.Person, contentDescription = null, tint = FleearnMagentaBright)
                                                }
                                            }
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(thread.buyerName.ifBlank { thread.buyerUid }, fontWeight = FontWeight.Bold)
                                                Text(
                                                    text = thread.lastMessage.ifBlank { "Tap to chat" },
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                            Icon(Icons.Filled.ChevronRight, contentDescription = null)
                                        }
                                    }
                                }
                            }
                        }

                        "p2p_orders" -> Text("P2P Orders are temporarily unavailable.")
                    }
                }
            },
            confirmButton = {
                FleearnPrimaryButton("Close", onClick = {
                    selectedJobForSubmissions = null
                    activeListModal = null
                })
            }
        )
    }

    supportOrReportType?.let { type ->
        PublisherSupportOrReportDialog(
            type = type,
            onDismiss = { supportOrReportType = null },
            onSubmit = { title, desc, tg ->
                supportOrReportType = null
                onSubmitSupportOrReport(type, title, desc, tg)
            }
        )
    }

    if (showFeedbackDialog) {
        PublisherFeedbackDialog(
            onDismiss = { showFeedbackDialog = false },
            onSubmit = { stars, comment ->
                showFeedbackDialog = false
                onSubmitFeedback(stars, comment)
            }
        )
    }
}

@Composable
private fun PublisherSupportOrReportDialog(
    type: String,
    onDismiss: () -> Unit,
    onSubmit: (title: String, desc: String, telegram: String) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var desc by remember { mutableStateOf("") }
    var telegram by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (type == "SUPPORT") "Publisher Support" else "Report an Issue", fontWeight = FontWeight.Bold) },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState()).imePadding(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Subject / Title") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = desc, onValueChange = { desc = it }, label = { Text("Details") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = telegram, onValueChange = { telegram = it }, label = { Text("Telegram Username (Optional)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = {
            FleearnPrimaryButton(
                "Submit",
                enabled = title.isNotBlank() && desc.isNotBlank(),
                onClick = { onSubmit(title.trim(), desc.trim(), telegram.trim()) }
            )
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun PublisherFeedbackDialog(
    onDismiss: () -> Unit,
    onSubmit: (stars: Int, comment: String) -> Unit
) {
    var stars by remember { mutableIntStateOf(5) }
    var comment by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Rate Fleearn Platform", fontWeight = FontWeight.Bold) },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState()).imePadding(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                    (1..5).forEach { s ->
                        IconButton(onClick = { stars = s }) {
                            Icon(
                                imageVector = if (s <= stars) Icons.Filled.Star else Icons.Filled.StarBorder,
                                contentDescription = "$s stars",
                                tint = LocalFleearnColors.current.goldAccent
                            )
                        }
                    }
                }
                OutlinedTextField(
                    value = comment,
                    onValueChange = { comment = it },
                    label = { Text("Your Feedback") },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            FleearnPrimaryButton("Send Feedback", enabled = comment.isNotBlank(), onClick = { onSubmit(stars, comment.trim()) })
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun PublisherOrderCard(
    order: ResellOrder,
    publisherUid: String,
    onConfirmResellOrder: (orderId: String, status: String) -> Unit,
    onOpenBuyerChat: (buyerUid: String, publisherUid: String, title: String) -> Unit
) {
    val ext = LocalFleearnColors.current
    FleearnLuxuryCard(modifier = Modifier.fillMaxWidth()) {
        Text("#${order.productCode} ${order.productTitle}", fontWeight = FontWeight.Bold)
        Text("Customer: ${order.customerName} (${order.customerMobile})", style = MaterialTheme.typography.bodySmall)
        if (!order.customerEmail.isNullOrBlank()) {
            Text("Email: ${order.customerEmail}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        val regionParts = listOfNotNull(
            order.customerVillage.takeIf { it.isNotBlank() }?.let { "Village: $it" },
            order.customerUpazila.takeIf { it.isNotBlank() }?.let { "Upazila: $it" },
            order.customerDistrict.takeIf { it.isNotBlank() }?.let { "District: $it" },
            order.customerDivision.takeIf { it.isNotBlank() }?.let { "Division: $it" },
            order.customerCountry.takeIf { it.isNotBlank() }?.let { "Country: $it" },
            order.customerGender.takeIf { it.isNotBlank() }?.let { "Gender: $it" }
        )
        if (regionParts.isNotEmpty()) {
            Text(regionParts.joinToString(" · "), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (order.customerAddress.isNotBlank()) {
            Text("Address: ${order.customerAddress}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (order.selectedVariants.isNotEmpty()) {
            Text(
                "Variants: ${order.selectedVariants.joinToString(" · ") { "${it.label}: ${it.value}" }}",
                style = MaterialTheme.typography.labelSmall,
                color = FleearnMagentaBright
            )
        }
        Text(
            "Admin Escrow: ${order.adminPriceBdt} BDT • Cashback: ${order.cashbackCreditedBdt} BDT • ${order.status}",
            style = MaterialTheme.typography.labelSmall,
            color = ext.goldAccent
        )
        Spacer(Modifier.height(6.dp))
        if (order.status == "PENDING") {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FleearnPrimaryButton(
                    "Confirm Delivery",
                    onClick = { onConfirmResellOrder(order.id, "CONFIRMED") },
                    modifier = Modifier.weight(1f)
                )
                OutlinedButton(
                    onClick = { onConfirmResellOrder(order.id, "REJECTED") },
                    modifier = Modifier.weight(1f).height(48.dp)
                ) {
                    Text("Reject", color = MaterialTheme.colorScheme.error)
                }
            }
            Spacer(Modifier.height(6.dp))
        }
        OutlinedButton(
            onClick = {
                onOpenBuyerChat(
                    order.buyerUid,
                    publisherUid,
                    "#${order.productCode} ${order.productTitle}"
                )
            },
            modifier = Modifier.fillMaxWidth()
        ) {
            Icon(Icons.Filled.Chat, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text("Chat with Buyer")
        }
    }
}

@Composable
private fun PublisherExploreTab(dashboard: PublisherDashboardResponse?) {
    val jobs = dashboard?.myJobs.orEmpty()
    val products = dashboard?.myProducts.orEmpty()
    val ads = dashboard?.myAds.orEmpty()

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 110.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text("Explore Marketplace Performance", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
        }
        if (jobs.isNotEmpty()) {
            item {
                Text("My Micro Jobs (${jobs.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = FleearnMagentaBright)
            }
            items(jobs.chunked(3)) { rowJobs ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    rowJobs.forEach { job ->
                        FleearnLuxuryCard(
                            contentPadding = PaddingValues(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            val thumb = job.thumbnails.firstOrNull()
                            if (!thumb.isNullOrBlank()) {
                                AsyncImage(
                                    model = thumb,
                                    contentDescription = job.title,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxWidth().height(64.dp).clip(RoundedCornerShape(10.dp))
                                )
                                Spacer(Modifier.height(6.dp))
                            }
                            Text(job.title, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            Text("${job.pricePerSlotBdt.toInt()} BDT", style = MaterialTheme.typography.labelSmall, color = FleearnMagentaBright)
                            Text("${job.remainingSlots}/${job.totalSlots}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(job.status, style = MaterialTheme.typography.labelSmall, fontSize = 10.sp)
                        }
                    }
                    repeat(3 - rowJobs.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
        if (products.isNotEmpty()) {
            item {
                Text("My Resell Products (${products.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = FleearnMagentaBright)
            }
            items(products.chunked(3)) { rowProds ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    rowProds.forEach { prod ->
                        FleearnLuxuryCard(
                            contentPadding = PaddingValues(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            val thumb = prod.images.firstOrNull()
                            if (!thumb.isNullOrBlank()) {
                                AsyncImage(
                                    model = thumb,
                                    contentDescription = prod.title,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxWidth().height(64.dp).clip(RoundedCornerShape(10.dp))
                                )
                                Spacer(Modifier.height(6.dp))
                            }
                            Text(prod.title, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            Text("Resell ${prod.resellPriceBdt.toInt()}৳", style = MaterialTheme.typography.labelSmall, color = FleearnMagentaBright)
                            Text("Stock: ${prod.stockSlots}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text("#${prod.productCode}", style = MaterialTheme.typography.labelSmall, fontSize = 10.sp)
                        }
                    }
                    repeat(3 - rowProds.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
        if (ads.isNotEmpty()) {
            item {
                Text("My Ad Campaigns (${ads.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = FleearnMagentaBright)
            }
            items(ads) { ad ->
                FleearnLuxuryCard(modifier = Modifier.fillMaxWidth()) {
                    Text("Ad: ${ad.title} (${ad.durationHours}h)", fontWeight = FontWeight.Bold)
                    Text("Status: ${ad.status} • Impressions: ${ad.viewCount} views")
                }
            }
        }
        if (products.isEmpty() && ads.isEmpty() && jobs.isEmpty()) {
            item {
                FleearnLuxuryCard(modifier = Modifier.fillMaxWidth()) {
                    Text("Your published jobs, products, and ad impressions appear here.")
                }
            }
        }
    }
}

@Composable
private fun CreateAdCampaignDialog(
    isLoading: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (String, Uri?, Boolean, String, String?) -> Unit
) {
    val allPackages = remember { resolveAdPackages() }
    var title by remember { mutableStateOf("") }
    var targetUrl by remember { mutableStateOf("") }
    var isVideo by remember { mutableStateOf(false) }
    var mediaUri by remember { mutableStateOf<Uri?>(null) }
    var selectedPkg by remember { mutableStateOf(allPackages.getOrElse(2) { allPackages.first() }) }
    var showAllPackages by remember { mutableStateOf(false) }

    val visiblePackages = remember(allPackages, showAllPackages) {
        if (showAllPackages) allPackages else allPackages.take(7)
    }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { mediaUri = it }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Create Banner Ad Campaign") },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState()).imePadding(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Ad Headline") }, singleLine = true)
                OutlinedTextField(value = targetUrl, onValueChange = { targetUrl = it }, label = { Text("Target Link URL (Optional)") }, singleLine = true)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = !isVideo, onClick = { isVideo = false }, label = { Text("Image Banner") })
                    FilterChip(selected = isVideo, onClick = { isVideo = true }, label = { Text("Video Banner") })
                }
                OutlinedButton(onClick = {
                    val mediaType = if (isVideo) ActivityResultContracts.PickVisualMedia.VideoOnly else ActivityResultContracts.PickVisualMedia.ImageOnly
                    picker.launch(PickVisualMediaRequest(mediaType))
                }) {
                    Text(if (mediaUri == null) "Upload Banner Media" else "Media Selected ✓")
                }
                Text("Select Duration Package:", fontWeight = FontWeight.Bold)
                visiblePackages.forEach { pkg ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { selectedPkg = pkg }
                    ) {
                        RadioButton(selected = selectedPkg.code == pkg.code, onClick = { selectedPkg = pkg })
                        Text("${pkg.label} — ${pkg.priceBdt.toInt()} BDT")
                    }
                }
                if (!showAllPackages && allPackages.size > 7) {
                    TextButton(
                        onClick = { showAllPackages = true },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Show More · up to 36 Months", color = FleearnMagentaBright, fontWeight = FontWeight.Bold)
                    }
                }
            }
        },
        confirmButton = {
            FleearnPrimaryButton(
                "Launch (${selectedPkg.priceBdt.toInt()} BDT)",
                enabled = !isLoading && title.isNotBlank() && mediaUri != null,
                onClick = { onConfirm(title.trim(), mediaUri, isVideo, selectedPkg.code, targetUrl.trim().takeIf { it.isNotEmpty() }) }
            )
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun CreateProductPostDialog(
    productCategories: List<MarketplaceCategory>,
    isLoading: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (String, String, String, List<Uri>, Int, Double, Double, List<ProductVariantBox>, String) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var desc by remember { mutableStateOf("") }
    var category by remember { mutableStateOf(productCategories.firstOrNull()?.name ?: "General") }
    var regionType by remember { mutableStateOf("LOCAL") }
    var stockText by remember { mutableStateOf("") }
    var adminPrice by remember { mutableStateOf("") }
    var resellPrice by remember { mutableStateOf("") }
    var uris by remember { mutableStateOf<List<Uri>>(emptyList()) }
    val variantInputs = remember { mutableStateListOf<Pair<String, String>>() }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(7)) { uris = it.take(7) }
    val adminVal = adminPrice.toDoubleOrNull() ?: 0.0
    val resellVal = resellPrice.toDoubleOrNull() ?: 0.0
    val fee = FleearnDomainEngine.calculateProductPlacementFee(adminVal)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Post Reselling Product") },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState()).imePadding(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Product Title") }, singleLine = true)
                OutlinedTextField(value = desc, onValueChange = { desc = it }, label = { Text("Product Description") })
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(selected = regionType == "LOCAL", onClick = { regionType = "LOCAL" }, label = { Text("Local") })
                    FilterChip(selected = regionType == "INTERNATIONAL", onClick = { regionType = "INTERNATIONAL" }, label = { Text("International") })
                }
                if (productCategories.isNotEmpty()) {
                    Text("Select Category:", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        productCategories.forEach { cat ->
                            FilterChip(
                                selected = category.equals(cat.name, ignoreCase = true),
                                onClick = { category = cat.name },
                                label = { Text(cat.name) }
                            )
                        }
                    }
                }
                OutlinedTextField(value = category, onValueChange = { category = it }, label = { Text("Category") }, singleLine = true)
                OutlinedTextField(value = stockText, onValueChange = { stockText = it.filter(Char::isDigit) }, label = { Text("Stock / Slots") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true)
                OutlinedTextField(value = adminPrice, onValueChange = { adminPrice = it.filter { c -> c.isDigit() || c == '.' } }, label = { Text("Admin Price (BDT)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true)
                OutlinedTextField(value = resellPrice, onValueChange = { resellPrice = it.filter { c -> c.isDigit() || c == '.' } }, label = { Text("Reselling Price (BDT)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true)
                Text("Product Variants (Optional)", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                variantInputs.forEachIndexed { idx, pair ->
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            OutlinedTextField(
                                value = pair.first,
                                onValueChange = { variantInputs[idx] = it to pair.second },
                                label = { Text("Variant Box (e.g. Size)") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(onClick = { variantInputs.removeAt(idx) }) {
                                Icon(Icons.Outlined.Delete, contentDescription = "Remove Variant")
                            }
                        }
                        OutlinedTextField(
                            value = pair.second,
                            onValueChange = { variantInputs[idx] = pair.first to it },
                            label = { Text("Options (comma-separated, e.g. M, L, XL)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
                if (variantInputs.size < 4) {
                    TextButton(onClick = { variantInputs.add("" to "") }) {
                        Text("+ Add Variant Box")
                    }
                }
                OutlinedButton(onClick = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }) {
                    Text("Pick Product Photos (${uris.size}/7 max)")
                }
                Text(
                    "Placement Fee: ${String.format("%.2f", fee)} BDT (10% of Admin Price)",
                    color = LocalFleearnColors.current.warningAmber,
                    style = MaterialTheme.typography.labelSmall
                )
            }
        },
        confirmButton = {
            val valid = !isLoading && title.isNotBlank() && desc.isNotBlank() && (stockText.toIntOrNull() ?: 0) > 0 &&
                adminVal > 0 && resellVal >= adminVal
            val builtVariants = variantInputs.mapNotNull { (boxName, rawOpts) ->
                val cleanName = boxName.trim()
                val opts = rawOpts.split(",").map { it.trim() }.filter { it.isNotEmpty() }
                if (cleanName.isNotEmpty() && opts.isNotEmpty()) ProductVariantBox(cleanName, opts) else null
            }
            FleearnPrimaryButton(
                "Post Product (${String.format("%.2f", fee)} BDT Fee)",
                enabled = valid,
                onClick = {
                    onConfirm(
                        title.trim(),
                        desc.trim(),
                        category.trim(),
                        uris,
                        stockText.toInt(),
                        adminVal,
                        resellVal,
                        builtVariants,
                        regionType
                    )
                }
            )
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun PublisherChatHubTab(
    profile: UserProfile?,
    chats: List<PublisherChatThreadSummary>,
    p2pOrders: List<P2pOrderItem>,
    activePeerLookup: PeerKeyLookupResponse?,
    onLookupUid: (String) -> Unit,
    onRefresh: () -> Unit,
    onOpenChat: (peerUid: String, peerName: String) -> Unit,
    onOpenP2pOrderChat: (String) -> Unit,
    onToggleMute: (String) -> Unit,
    onBlockUid: (uid: String, name: String) -> Unit,
    onUnblockUid: (String) -> Unit
) {
    val ext = LocalFleearnColors.current
    var uidQuery by remember { mutableStateOf("") }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 112.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Messages & Escrow Chat", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                    Text(
                        "Message any user by UID or continue conversations with voice notes",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = onRefresh, modifier = Modifier.minimumInteractiveComponentSize()) {
                    Icon(Icons.Filled.Refresh, contentDescription = "Refresh Chats")
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FleearnCompactSearchField(
                    value = uidQuery,
                    onValueChange = {
                        val clean = it.filter { ch -> ch.isLetterOrDigit() || ch == '_' }.take(16)
                        uidQuery = clean
                        if (clean.length >= 6) onLookupUid(clean) else if (clean.isEmpty()) onLookupUid("")
                    },
                    placeholder = "Search User UID to start direct chat...",
                    modifier = Modifier.weight(1f),
                    testTag = "pub_chat_uid_search"
                )
                if (uidQuery.length >= 6) {
                    FleearnPrimaryButton(
                        text = "Find",
                        onClick = { onLookupUid(uidQuery.trim()) }
                    )
                }
            }
        }

        if (uidQuery.length >= 6 && activePeerLookup != null && activePeerLookup.uid != profile?.uid) {
            item {
                FleearnLuxuryCard(
                    borderColor = if (activePeerLookup.canMessage) FleearnMagenta.copy(alpha = 0.6f) else MaterialTheme.colorScheme.error.copy(alpha = 0.6f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(ext.softAccentBg)
                        ) {
                            Text(
                                text = activePeerLookup.name.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "U",
                                color = FleearnMagentaBright,
                                fontWeight = FontWeight.Bold
                            )
                            if (!activePeerLookup.photoUrl.isNullOrBlank()) {
                                AsyncImage(
                                    model = activePeerLookup.photoUrl,
                                    contentDescription = activePeerLookup.name,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize().clip(CircleShape)
                                )
                            }
                        }
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(activePeerLookup.name.ifBlank { activePeerLookup.uid }, fontWeight = FontWeight.Bold)
                            Text(
                                "UID: ${activePeerLookup.uid} • ${activePeerLookup.role}" + if (activePeerLookup.isOnline) " • Online" else "",
                                style = MaterialTheme.typography.labelSmall,
                                color = FleearnMagentaBright
                            )
                        }
                        if (activePeerLookup.canMessage) {
                            FleearnPrimaryButton(
                                text = "Message",
                                icon = Icons.Filled.Chat,
                                onClick = {
                                    onOpenChat(activePeerLookup.uid, activePeerLookup.name.ifBlank { activePeerLookup.uid })
                                }
                            )
                        } else if (activePeerLookup.isBlocked) {
                            OutlinedButton(
                                onClick = { onUnblockUid(activePeerLookup.uid) },
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) {
                                Text("Unblock")
                            }
                        }
                    }
                    if (!activePeerLookup.canMessage) {
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = activePeerLookup.privacyMessage.ifBlank { "Due to this user's privacy settings, you cannot message them." },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }
        }

        if (p2pOrders.isNotEmpty()) {
            item {
                Text(
                    "Active P2P Escrow Chats (${p2pOrders.size})",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = FleearnMagentaBright
                )
            }
            items(p2pOrders, key = { "p2p_${it.id}" }) { order ->
                FleearnLuxuryCard(
                    onClick = { onOpenP2pOrderChat(order.id) },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Filled.SwapHorizontalCircle, contentDescription = null, tint = FleearnMagentaBright, modifier = Modifier.size(34.dp))
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("${order.orderRef} • ${order.buyerName}", fontWeight = FontWeight.Bold)
                            Text(
                                "${String.format(java.util.Locale.US, "%.2f", order.amountFsd)} FSD (৳${String.format(java.util.Locale.US, "%.2f", order.payableBdt)}) • ${order.status}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Icon(Icons.Filled.ChevronRight, contentDescription = "Open Order Chat")
                    }
                }
            }
        }

        item {
            Text(
                "Direct & Order Conversations (${chats.size})",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = FleearnMagentaBright
            )
        }

        if (chats.isEmpty()) {
            item {
                DashedEmptyStateCard(
                    icon = Icons.Filled.Chat,
                    title = "No conversations yet",
                    subtitle = "Search a user's UID above to start chatting, or reply to buyers directly."
                )
            }
        } else {
            items(chats, key = { it.buyerUid }) { thread ->
                var showThreadMenu by remember { mutableStateOf(false) }
                FleearnLuxuryCard(
                    onClick = { onOpenChat(thread.buyerUid, thread.buyerName.ifBlank { thread.buyerUid }) },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(ext.softAccentBg)
                        ) {
                            Text(
                                text = thread.buyerName.ifBlank { thread.buyerUid }.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "U",
                                color = FleearnMagentaBright,
                                fontWeight = FontWeight.Bold
                            )
                            if (!thread.buyerPhotoUrl.isNullOrBlank()) {
                                AsyncImage(
                                    model = thread.buyerPhotoUrl,
                                    contentDescription = thread.buyerName,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize().clip(CircleShape)
                                )
                            }
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(thread.buyerName.ifBlank { thread.buyerUid }, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                if (thread.isMuted) {
                                    Icon(Icons.Filled.NotificationsOff, contentDescription = "Muted", modifier = Modifier.size(14.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                            Text(
                                text = thread.lastMessage.ifBlank { "Tap to chat or send a voice note" },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Box {
                            IconButton(
                                onClick = { showThreadMenu = true },
                                modifier = Modifier.minimumInteractiveComponentSize()
                            ) {
                                Icon(Icons.Filled.MoreVert, contentDescription = "Thread Options")
                            }
                            DropdownMenu(expanded = showThreadMenu, onDismissRequest = { showThreadMenu = false }) {
                                DropdownMenuItem(
                                    text = { Text(if (thread.isMuted) "Unmute Notifications" else "Mute Notifications") },
                                    onClick = {
                                        showThreadMenu = false
                                        onToggleMute(thread.buyerUid)
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Block User", color = MaterialTheme.colorScheme.error) },
                                    onClick = {
                                        showThreadMenu = false
                                        onBlockUid(thread.buyerUid, thread.buyerName.ifBlank { thread.buyerUid })
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

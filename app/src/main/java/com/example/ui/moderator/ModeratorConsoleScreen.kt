package com.example.ui.moderator

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.localization.LocalFleearnStrings
import com.example.data.remote.*
import com.example.domain.logic.FleearnDomainEngine
import com.example.domain.logic.ModeratorPermission
import com.example.domain.model.*
import com.example.ui.components.FleearnLuxuryCard
import com.example.ui.components.FleearnPrimaryButton
import com.example.ui.theme.FleearnMagentaBright
import com.example.ui.theme.LocalFleearnColors
import com.example.ui.theme.ProfitGreen
import com.example.ui.theme.WarningAmber

private enum class ModeratorTab(val label: String) {
    OVERVIEW("Overview"),
    OPERATIONS("Operations"),
    USERS("Users"),
    TICKETS("Tickets"),
    CONTENT("Content"),
    AUDIT("Audit")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ModeratorConsoleScreen(
    actor: UserProfile,
    dashboard: ModeratorDashboardResponse?,
    isLoading: Boolean,
    isModeratorRefreshing: Boolean,
    moderatorBusySection: String?,
    errorBanner: String?,
    onRefresh: () -> Unit,
    onReviewJob: (id: String, status: String) -> Unit,
    onReviewAd: (id: String, status: String) -> Unit,
    onReviewProduct: (id: String, status: String) -> Unit,
    onProcessRechargeOrTopUp: (id: String, status: String) -> Unit,
    onReplyTicket: (id: String, status: String, reply: String) -> Unit,
    onReviewTypingSubmission: (id: String, status: String) -> Unit,
    onReviewSmmSubmission: (id: String, status: String) -> Unit,
    onUpdateSmmSubmissionCode: (submissionId: String, code: String) -> Unit,
    onReviewRoasting: (id: String, status: String) -> Unit,
    onUpsertNotice: (ModeratorUpsertNoticeRequest) -> Unit,
    onDeleteNotice: (String) -> Unit,
    onUpsertBanner: (ModeratorUpsertBannerRequest) -> Unit,
    onDeleteBanner: (String) -> Unit,
    onDeleteJob: (String) -> Unit,
    onDeleteAd: (String) -> Unit,
    onDeleteProduct: (String) -> Unit,
    onDeleteFeedPost: (String) -> Unit,
    onDeleteAudioTrack: (String) -> Unit,
    onDeleteDriveOffer: (String) -> Unit,
    onDeleteTopUpPackage: (String) -> Unit,
    onDeleteSmmPlatform: (String) -> Unit,
    onLogout: () -> Unit
) {
    val strings = LocalFleearnStrings.current
    val ext = LocalFleearnColors.current

    if (actor.role != UserRole.MODERATOR) {
        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .padding(24.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(
                    imageVector = Icons.Outlined.Block,
                    contentDescription = "Access denied",
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(48.dp)
                )
                Spacer(Modifier.height(12.dp))
                Text(
                    text = "Access Denied",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "Only authorized Moderator accounts can open this console.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(20.dp))
                FleearnPrimaryButton(
                    text = "Sign Out",
                    onClick = onLogout,
                    testTag = "mod_denied_logout_btn"
                )
            }
        }
        return
    }

    fun can(perm: ModeratorPermission): Boolean =
        FleearnDomainEngine.hasPermission(actor.role, perm, actor.grantedPermissions)

    val hasOperationsAccess = listOf(
        ModeratorPermission.APPROVE_MICRO_JOBS,
        ModeratorPermission.REJECT_MICRO_JOBS,
        ModeratorPermission.MANAGE_ADVERTISEMENTS,
        ModeratorPermission.APPROVE_PRODUCTS,
        ModeratorPermission.PROCESS_RECHARGE,
        ModeratorPermission.PROCESS_GAME_TOPUPS,
        ModeratorPermission.APPROVE_JOB_SUBMISSIONS,
        ModeratorPermission.CREATE_SMM
    ).any(::can)

    val hasContentAccess = listOf(
        ModeratorPermission.EDIT_CONTENT_MARKETPLACE,
        ModeratorPermission.MANAGE_ADVERTISEMENTS,
        ModeratorPermission.MANAGE_NOTICES,
        ModeratorPermission.MANAGE_FEED,
        ModeratorPermission.MANAGE_AUDIO,
        ModeratorPermission.CREATE_SMM,
        ModeratorPermission.EDIT_SERVICES_AND_RATES
    ).any(::can)

    val availableTabs = remember(actor.grantedPermissions) {
        buildList {
            add(ModeratorTab.OVERVIEW)
            if (hasOperationsAccess) add(ModeratorTab.OPERATIONS)
            if (can(ModeratorPermission.VIEW_USERS)) add(ModeratorTab.USERS)
            if (can(ModeratorPermission.VIEW_SUPPORT_TICKETS) || can(ModeratorPermission.VIEW_REPORTS)) {
                add(ModeratorTab.TICKETS)
            }
            if (hasContentAccess) add(ModeratorTab.CONTENT)
            if (can(ModeratorPermission.VIEW_LIMITED_AUDIT_LOGS)) add(ModeratorTab.AUDIT)
        }
    }

    var selectedTab by remember(availableTabs) {
        mutableStateOf(availableTabs.firstOrNull() ?: ModeratorTab.OVERVIEW)
    }
    var replyTarget by remember { mutableStateOf<SupportTicketItem?>(null) }
    var smmCodeTarget by remember { mutableStateOf<SmmSubmission?>(null) }
    var showAddNoticeDialog by remember { mutableStateOf(false) }
    var showAddBannerDialog by remember { mutableStateOf(false) }

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = strings.moderatorPanelTitle,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "UID ${actor.uid} · ${actor.grantedPermissions.size} permissions",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                actions = {
                    IconButton(
                        onClick = onRefresh,
                        enabled = !isModeratorRefreshing,
                        modifier = Modifier.testTag("mod_refresh_btn")
                    ) {
                        if (isModeratorRefreshing) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Outlined.Refresh,
                                contentDescription = "Refresh dashboard"
                            )
                        }
                    }
                    IconButton(
                        onClick = onLogout,
                        modifier = Modifier.testTag("mod_logout_btn")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.Logout,
                            contentDescription = "Sign out"
                        )
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            if (isLoading || moderatorBusySection != null) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }

            errorBanner?.let { msg ->
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = msg,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }

            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(availableTabs, key = { it.name }) { tab ->
                    FilterChip(
                        selected = selectedTab == tab,
                        onClick = { selectedTab = tab },
                        label = { Text(tab.label, fontWeight = FontWeight.SemiBold) },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("mod_tab_${tab.name.lowercase()}")
                    )
                }
            }

            when (selectedTab) {
                ModeratorTab.OVERVIEW -> OverviewTab(
                    actor = actor,
                    dashboard = dashboard,
                    accent = FleearnMagentaBright,
                    profitGreen = ProfitGreen,
                    warningAmber = WarningAmber,
                    onOpenOperations = if (hasOperationsAccess) {
                        { selectedTab = ModeratorTab.OPERATIONS }
                    } else null
                )

                ModeratorTab.OPERATIONS -> OperationsTab(
                    dashboard = dashboard,
                    canApproveJobs = can(ModeratorPermission.APPROVE_MICRO_JOBS),
                    canRejectJobs = can(ModeratorPermission.REJECT_MICRO_JOBS),
                    canManageAds = can(ModeratorPermission.MANAGE_ADVERTISEMENTS),
                    canApproveProducts = can(ModeratorPermission.APPROVE_PRODUCTS),
                    canProcessRecharge = can(ModeratorPermission.PROCESS_RECHARGE) || can(ModeratorPermission.PROCESS_GAME_TOPUPS),
                    canReviewSubmissions = can(ModeratorPermission.APPROVE_JOB_SUBMISSIONS),
                    canManageSmm = can(ModeratorPermission.CREATE_SMM),
                    onReviewJob = onReviewJob,
                    onReviewAd = onReviewAd,
                    onReviewProduct = onReviewProduct,
                    onProcessRechargeOrTopUp = onProcessRechargeOrTopUp,
                    onReviewTypingSubmission = onReviewTypingSubmission,
                    onReviewSmmSubmission = onReviewSmmSubmission,
                    onEditSmmCode = { smmCodeTarget = it },
                    onReviewRoasting = onReviewRoasting
                )

                ModeratorTab.USERS -> UsersReadOnlyTab(users = dashboard?.users.orEmpty())

                ModeratorTab.TICKETS -> TicketsTab(
                    tickets = dashboard?.ticketsAndReports.orEmpty(),
                    canReply = can(ModeratorPermission.REPLY_SUPPORT_TICKETS) || can(ModeratorPermission.RESOLVE_REPORTS),
                    onReplyClick = { replyTarget = it }
                )

                ModeratorTab.CONTENT -> ContentTab(
                    dashboard = dashboard,
                    canNotices = can(ModeratorPermission.MANAGE_NOTICES),
                    canMarketplace = can(ModeratorPermission.EDIT_CONTENT_MARKETPLACE),
                    canAds = can(ModeratorPermission.MANAGE_ADVERTISEMENTS),
                    canFeed = can(ModeratorPermission.MANAGE_FEED),
                    canAudio = can(ModeratorPermission.MANAGE_AUDIO),
                    canServices = can(ModeratorPermission.EDIT_SERVICES_AND_RATES),
                    canSmm = can(ModeratorPermission.CREATE_SMM),
                    onAddNoticeClick = { showAddNoticeDialog = true },
                    onDeleteNotice = onDeleteNotice,
                    onAddBannerClick = { showAddBannerDialog = true },
                    onDeleteBanner = onDeleteBanner,
                    onDeleteJob = onDeleteJob,
                    onDeleteAd = onDeleteAd,
                    onDeleteProduct = onDeleteProduct,
                    onDeleteFeedPost = onDeleteFeedPost,
                    onDeleteAudioTrack = onDeleteAudioTrack,
                    onDeleteDriveOffer = onDeleteDriveOffer,
                    onDeleteTopUpPackage = onDeleteTopUpPackage,
                    onDeleteSmmPlatform = onDeleteSmmPlatform
                )

                ModeratorTab.AUDIT -> AuditLogsTab(
                    logs = dashboard?.auditLogs.orEmpty(),
                    borderColor = ext.glassBorder
                )
            }
        }
    }

    replyTarget?.let { ticket ->
        TicketReplyDialog(
            ticket = ticket,
            onDismiss = { replyTarget = null },
            onSubmit = { status, reply ->
                replyTarget = null
                onReplyTicket(ticket.id, status, reply)
            }
        )
    }

    smmCodeTarget?.let { sub ->
        SmmCodeDialog(
            submission = sub,
            onDismiss = { smmCodeTarget = null },
            onSave = { code ->
                smmCodeTarget = null
                onUpdateSmmSubmissionCode(sub.id, code)
            }
        )
    }

    if (showAddNoticeDialog) {
        AddNoticeDialog(
            onDismiss = { showAddNoticeDialog = false },
            onSave = { title, body ->
                showAddNoticeDialog = false
                onUpsertNotice(ModeratorUpsertNoticeRequest(title = title, bodyText = body))
            }
        )
    }

    if (showAddBannerDialog) {
        AddBannerDialog(
            onDismiss = { showAddBannerDialog = false },
            onSave = { title, imageUrl, targetUrl ->
                showAddBannerDialog = false
                onUpsertBanner(
                    ModeratorUpsertBannerRequest(
                        title = title,
                        imageUrl = imageUrl,
                        targetUrl = targetUrl.takeIf { it.isNotBlank() }
                    )
                )
            }
        )
    }
}

@Composable
private fun OverviewTab(
    actor: UserProfile,
    dashboard: ModeratorDashboardResponse?,
    accent: Color,
    profitGreen: Color,
    warningAmber: Color,
    onOpenOperations: (() -> Unit)?
) {
    val pendingJobs = dashboard?.pendingJobs?.size ?: 0
    val pendingAds = dashboard?.pendingAds?.size ?: 0
    val pendingProducts = dashboard?.pendingProducts?.size ?: 0
    val pendingRecharges = dashboard?.pendingRechargesAndTopUps?.size ?: 0
    val openTickets = dashboard?.ticketsAndReports?.count { it.status.equals("OPEN", true) || it.status.equals("PENDING", true) } ?: 0
    val pendingTyping = dashboard?.typingSubmissions?.count { it.status.equals("PENDING", true) } ?: 0
    val pendingSmm = dashboard?.smmSubmissions?.count { it.status.equals("PENDING", true) } ?: 0
    val pendingRoasting = dashboard?.roastingSubmissions?.count { it.status.equals("PENDING", true) } ?: 0

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            FleearnLuxuryCard(
                cornerRadius = 20.dp,
                contentPadding = PaddingValues(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Outlined.VerifiedUser,
                        contentDescription = "Moderator account",
                        tint = accent,
                        modifier = Modifier.size(36.dp)
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = actor.name,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Role: MODERATOR · UID: ${actor.uid}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                Text(
                    text = "Only moderation permissions explicitly granted by the server are active in this console.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                MetricMiniCard("Pending Jobs", pendingJobs, warningAmber, Modifier.weight(1f))
                MetricMiniCard("Pending Ads", pendingAds, accent, Modifier.weight(1f))
            }
        }
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                MetricMiniCard("Pending Products", pendingProducts, warningAmber, Modifier.weight(1f))
                MetricMiniCard("Recharges/TopUps", pendingRecharges, accent, Modifier.weight(1f))
            }
        }
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                MetricMiniCard("Open Tickets", openTickets, warningAmber, Modifier.weight(1f))
                MetricMiniCard("Typing Queue", pendingTyping, profitGreen, Modifier.weight(1f))
            }
        }
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                MetricMiniCard("SMM Queue", pendingSmm, accent, Modifier.weight(1f))
                MetricMiniCard("Roasting Queue", pendingRoasting, profitGreen, Modifier.weight(1f))
            }
        }

        if (onOpenOperations != null) {
            item {
                FleearnPrimaryButton(
                    text = "Open Review Queue",
                    onClick = onOpenOperations,
                    modifier = Modifier.fillMaxWidth(),
                    testTag = "mod_open_ops_btn"
                )
            }
        }

        if (actor.grantedPermissions.isNotEmpty()) {
            item {
                FleearnLuxuryCard(
                    cornerRadius = 18.dp,
                    contentPadding = PaddingValues(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Granted Permissions (${actor.grantedPermissions.size})",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = actor.grantedPermissions.joinToString(", ") {
                            it.name.replace('_', ' ').lowercase().replaceFirstChar(Char::uppercase)
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun MetricMiniCard(
    label: String,
    count: Int,
    color: Color,
    modifier: Modifier = Modifier
) {
    FleearnLuxuryCard(
        cornerRadius = 16.dp,
        contentPadding = PaddingValues(14.dp),
        modifier = modifier
    ) {
        Text(
            text = count.toString(),
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.ExtraBold,
            color = color
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun OperationsTab(
    dashboard: ModeratorDashboardResponse?,
    canApproveJobs: Boolean,
    canRejectJobs: Boolean,
    canManageAds: Boolean,
    canApproveProducts: Boolean,
    canProcessRecharge: Boolean,
    canReviewSubmissions: Boolean,
    canManageSmm: Boolean,
    onReviewJob: (String, String) -> Unit,
    onReviewAd: (String, String) -> Unit,
    onReviewProduct: (String, String) -> Unit,
    onProcessRechargeOrTopUp: (String, String) -> Unit,
    onReviewTypingSubmission: (String, String) -> Unit,
    onReviewSmmSubmission: (String, String) -> Unit,
    onEditSmmCode: (SmmSubmission) -> Unit,
    onReviewRoasting: (String, String) -> Unit
) {
    val jobs = if (canApproveJobs || canRejectJobs) dashboard?.pendingJobs.orEmpty() else emptyList()
    val ads = if (canManageAds) dashboard?.pendingAds.orEmpty() else emptyList()
    val products = if (canApproveProducts) dashboard?.pendingProducts.orEmpty() else emptyList()
    val recharges = if (canProcessRecharge) dashboard?.pendingRechargesAndTopUps.orEmpty() else emptyList()
    val typing = if (canReviewSubmissions) {
        dashboard?.typingSubmissions.orEmpty().filter { it.status.equals("PENDING", true) }
    } else emptyList()
    val smm = if (canManageSmm) {
        dashboard?.smmSubmissions.orEmpty().filter { it.status.equals("PENDING", true) }
    } else emptyList()
    val roasting = if (canReviewSubmissions) {
        dashboard?.roastingSubmissions.orEmpty().filter { it.status.equals("PENDING", true) }
    } else emptyList()

    val isEmpty = jobs.isEmpty() && ads.isEmpty() && products.isEmpty() &&
        recharges.isEmpty() && typing.isEmpty() && smm.isEmpty() && roasting.isEmpty()

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (isEmpty) {
            item {
                EmptyStateCard("No pending items require review right now.")
            }
        }

        if (jobs.isNotEmpty()) {
            item { SectionHeader("Pending Micro Jobs (${jobs.size})") }
            items(jobs, key = { "job_${it.id}" }) { job ->
                ReviewActionCard(
                    title = job.title,
                    subtitle = "Publisher: ${job.publisherUid} · ৳${job.pricePerSlotBdt}/slot · ${job.totalSlots} slots",
                    body = job.description,
                    approveLabel = if (canApproveJobs) "Approve" else null,
                    rejectLabel = if (canRejectJobs) "Reject" else null,
                    onApprove = { onReviewJob(job.id, "APPROVED") },
                    onReject = { onReviewJob(job.id, "REJECTED") }
                )
            }
        }

        if (ads.isNotEmpty()) {
            item { SectionHeader("Pending Ads (${ads.size})") }
            items(ads, key = { "ad_${it.id}" }) { ad ->
                ReviewActionCard(
                    title = ad.title,
                    subtitle = "Publisher: ${ad.publisherUid} · ${ad.durationHours}h",
                    body = ad.targetUrl ?: ad.mediaUrl,
                    approveLabel = "Approve",
                    rejectLabel = "Reject",
                    onApprove = { onReviewAd(ad.id, "ACTIVE") },
                    onReject = { onReviewAd(ad.id, "REJECTED") }
                )
            }
        }

        if (products.isNotEmpty()) {
            item { SectionHeader("Pending Products (${products.size})") }
            items(products, key = { "prod_${it.id}" }) { prod ->
                ReviewActionCard(
                    title = prod.title,
                    subtitle = "Code: ${prod.productCode} · ৳${prod.resellPriceBdt} · Stock ${prod.stockSlots}",
                    body = prod.description,
                    approveLabel = "Approve",
                    rejectLabel = "Reject",
                    onApprove = { onReviewProduct(prod.id, "APPROVED") },
                    onReject = { onReviewProduct(prod.id, "REJECTED") }
                )
            }
        }

        if (recharges.isNotEmpty()) {
            item { SectionHeader("Pending Recharges & Top-Ups (${recharges.size})") }
            items(recharges, key = { "rch_${it.id}" }) { req ->
                ReviewActionCard(
                    title = "${req.requestType} · ${req.operatorOrGame}",
                    subtitle = "UID: ${req.uid} · Target: ${req.targetNumberOrGameUid}",
                    body = "Amount: ৳${req.amountBdt} · Cashback: ৳${req.cashbackBdt}",
                    approveLabel = "Mark Success",
                    rejectLabel = "Mark Failed",
                    onApprove = { onProcessRechargeOrTopUp(req.id, "SUCCESS") },
                    onReject = { onProcessRechargeOrTopUp(req.id, "FAILED") }
                )
            }
        }

        if (typing.isNotEmpty()) {
            item { SectionHeader("Typing Submissions (${typing.size})") }
            items(typing, key = { "typ_${it.id}" }) { item ->
                ReviewActionCard(
                    title = "${item.userName.ifBlank { item.uid }} (${item.planTier})",
                    subtitle = "UID: ${item.uid} · Reward: ৳${item.rewardBdt}",
                    body = item.articleText,
                    approveLabel = "Approve",
                    rejectLabel = "Reject",
                    onApprove = { onReviewTypingSubmission(item.id, "APPROVED") },
                    onReject = { onReviewTypingSubmission(item.id, "REJECTED") }
                )
            }
        }

        if (smm.isNotEmpty()) {
            item { SectionHeader("SMM Submissions (${smm.size})") }
            items(smm, key = { "smm_${it.id}" }) { sub ->
                FleearnLuxuryCard(
                    cornerRadius = 16.dp,
                    contentPadding = PaddingValues(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(sub.platformName, fontWeight = FontWeight.Bold)
                    Text(
                        text = "${sub.userName} (${sub.userUid}) · ৳${sub.rewardPriceBdt}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (sub.entries.isNotEmpty()) {
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = sub.entries.joinToString("\n") { "${it.label}: ${it.value}" },
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                    if (sub.moderatorCode.isNotBlank()) {
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "Code: ${sub.moderatorCode}",
                            style = MaterialTheme.typography.labelMedium,
                            color = FleearnMagentaBright
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = { onReviewSmmSubmission(sub.id, "APPROVED") },
                            modifier = Modifier.minimumInteractiveComponentSize()
                        ) { Text("Approve") }
                        OutlinedButton(
                            onClick = { onReviewSmmSubmission(sub.id, "REJECTED") },
                            modifier = Modifier.minimumInteractiveComponentSize()
                        ) { Text("Reject") }
                        TextButton(
                            onClick = { onEditSmmCode(sub) },
                            modifier = Modifier.minimumInteractiveComponentSize()
                        ) { Text("Code") }
                    }
                }
            }
        }

        if (roasting.isNotEmpty()) {
            item { SectionHeader("Roasting Submissions (${roasting.size})") }
            items(roasting, key = { "rst_${it.id}" }) { sub ->
                ReviewActionCard(
                    title = sub.userName.ifBlank { sub.uid },
                    subtitle = "UID: ${sub.uid} · Reward: ৳${sub.rewardBdt}",
                    body = sub.commentText,
                    approveLabel = "Approve",
                    rejectLabel = "Reject",
                    onApprove = { onReviewRoasting(sub.id, "APPROVED") },
                    onReject = { onReviewRoasting(sub.id, "REJECTED") }
                )
            }
        }
    }
}

@Composable
private fun UsersReadOnlyTab(users: List<UserProfile>) {
    var query by remember { mutableStateOf("") }
    val filtered = remember(users, query) {
        val q = query.trim()
        if (q.isEmpty()) users
        else users.filter {
            it.uid.contains(q, true) || it.name.contains(q, true) || it.role.name.contains(q, true)
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            label = { Text("Search users by UID or name") },
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp)
                .testTag("mod_users_search_input")
        )
        LazyColumn(
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (filtered.isEmpty()) {
                item { EmptyStateCard("No users found.") }
            }
            items(filtered, key = { it.uid }) { user ->
                FleearnLuxuryCard(
                    cornerRadius = 16.dp,
                    contentPadding = PaddingValues(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(user.name, fontWeight = FontWeight.Bold)
                                if (user.hasBlueVerifyBadge) {
                                    Icon(
                                        imageVector = Icons.Outlined.Verified,
                                        contentDescription = "Verified",
                                        tint = FleearnMagentaBright,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                            Text(
                                text = "UID: ${user.uid} · ${user.role.name}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "Plan: ${user.activePlan.displayName} · Status: ${user.accountStatus.name}",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (user.accountStatus == AccountStatus.ACTIVE) ProfitGreen else WarningAmber
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TicketsTab(
    tickets: List<SupportTicketItem>,
    canReply: Boolean,
    onReplyClick: (SupportTicketItem) -> Unit
) {
    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (tickets.isEmpty()) {
            item { EmptyStateCard("No support tickets or reports.") }
        }
        items(tickets, key = { it.id }) { ticket ->
            FleearnLuxuryCard(
                cornerRadius = 16.dp,
                contentPadding = PaddingValues(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("${ticket.type} · ${ticket.title}", fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                    Text(
                        text = ticket.status,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (ticket.status.equals("RESOLVED", true)) ProfitGreen else WarningAmber
                    )
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "UID: ${ticket.uid} · Telegram: ${ticket.telegramUsername.ifBlank { "N/A" }}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(6.dp))
                Text(ticket.description, style = MaterialTheme.typography.bodySmall)
                if (!ticket.reply.isNullOrBlank()) {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "Reply: ${ticket.reply}",
                        style = MaterialTheme.typography.bodySmall,
                        color = ProfitGreen
                    )
                }
                if (canReply) {
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = { onReplyClick(ticket) },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("mod_reply_ticket_${ticket.id}")
                    ) {
                        Text("Reply / Resolve")
                    }
                }
            }
        }
    }
}

@Composable
private fun ContentTab(
    dashboard: ModeratorDashboardResponse?,
    canNotices: Boolean,
    canMarketplace: Boolean,
    canAds: Boolean,
    canFeed: Boolean,
    canAudio: Boolean,
    canServices: Boolean,
    canSmm: Boolean,
    onAddNoticeClick: () -> Unit,
    onDeleteNotice: (String) -> Unit,
    onAddBannerClick: () -> Unit,
    onDeleteBanner: (String) -> Unit,
    onDeleteJob: (String) -> Unit,
    onDeleteAd: (String) -> Unit,
    onDeleteProduct: (String) -> Unit,
    onDeleteFeedPost: (String) -> Unit,
    onDeleteAudioTrack: (String) -> Unit,
    onDeleteDriveOffer: (String) -> Unit,
    onDeleteTopUpPackage: (String) -> Unit,
    onDeleteSmmPlatform: (String) -> Unit
) {
    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (canNotices) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SectionHeader("Notices (${dashboard?.notices?.size ?: 0})")
                    TextButton(onClick = onAddNoticeClick, modifier = Modifier.minimumInteractiveComponentSize()) {
                        Text("+ Add Notice")
                    }
                }
            }
            items(dashboard?.notices.orEmpty(), key = { "ntc_${it.id}" }) { n ->
                DeletableRowCard(n.title, n.bodyText, { onDeleteNotice(n.id) })
            }
        }

        if (canMarketplace) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SectionHeader("Banners (${dashboard?.homeBanners?.size ?: 0})")
                    TextButton(onClick = onAddBannerClick, modifier = Modifier.minimumInteractiveComponentSize()) {
                        Text("+ Add Banner")
                    }
                }
            }
            items(dashboard?.homeBanners.orEmpty(), key = { "bnr_${it.id}" }) { b ->
                DeletableRowCard(b.title, b.imageUrl, { onDeleteBanner(b.id) })
            }
            item { SectionHeader("All Jobs (${dashboard?.allJobs?.size ?: 0})") }
            items(dashboard?.allJobs.orEmpty(), key = { "aj_${it.id}" }) { j ->
                DeletableRowCard(j.title, "${j.status} · ৳${j.pricePerSlotBdt}/slot", { onDeleteJob(j.id) })
            }
            item { SectionHeader("All Products (${dashboard?.allProducts?.size ?: 0})") }
            items(dashboard?.allProducts.orEmpty(), key = { "ap_${it.id}" }) { p ->
                DeletableRowCard(p.title, "${p.productCode} · ${p.status}", { onDeleteProduct(p.id) })
            }
        }

        if (canAds) {
            item { SectionHeader("All Ads (${dashboard?.allAds?.size ?: 0})") }
            items(dashboard?.allAds.orEmpty(), key = { "aa_${it.id}" }) { a ->
                DeletableRowCard(a.title, "${a.status} · ${a.viewCount} views", { onDeleteAd(a.id) })
            }
        }

        if (canFeed) {
            item { SectionHeader("Feed Posts (${dashboard?.feedPosts?.size ?: 0})") }
            items(dashboard?.feedPosts.orEmpty(), key = { "fp_${it.id}" }) { f ->
                DeletableRowCard(f.title, "${f.mediaType} · ${f.createdAtIso}", { onDeleteFeedPost(f.id) })
            }
        }

        if (canAudio) {
            item { SectionHeader("Audio Tracks (${dashboard?.audioTracks?.size ?: 0})") }
            items(dashboard?.audioTracks.orEmpty(), key = { "au_${it.id}" }) { a ->
                DeletableRowCard(a.title, a.category, { onDeleteAudioTrack(a.id) })
            }
        }

        if (canServices) {
            item { SectionHeader("Drive Offers (${dashboard?.driveOffers?.size ?: 0})") }
            items(dashboard?.driveOffers.orEmpty(), key = { "do_${it.id}" }) { d ->
                DeletableRowCard("${d.operatorName} · ${d.title}", "৳${d.priceBdt} · ${d.validityDays}d", { onDeleteDriveOffer(d.id) })
            }
            item { SectionHeader("Top-Up Packages (${dashboard?.topUpPackages?.size ?: 0})") }
            items(dashboard?.topUpPackages.orEmpty(), key = { "tu_${it.id}" }) { t ->
                DeletableRowCard("${t.gameName} · ${t.diamondsLabel}", "৳${t.priceBdt}", { onDeleteTopUpPackage(t.id) })
            }
        }

        if (canSmm) {
            item { SectionHeader("SMM Platforms (${dashboard?.smmPlatforms?.size ?: 0})") }
            items(dashboard?.smmPlatforms.orEmpty(), key = { "sp_${it.id}" }) { s ->
                DeletableRowCard(s.name, "৳${s.rewardPriceBdt} · Slots: ${s.remainingSlots}/${s.totalSlots}", { onDeleteSmmPlatform(s.id) })
            }
        }
    }
}

@Composable
private fun AuditLogsTab(logs: List<AuditLogEntry>, borderColor: Color) {
    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (logs.isEmpty()) {
            item { EmptyStateCard("No audit log entries available.") }
        }
        items(logs, key = { it.id }) { entry ->
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                border = BorderStroke(1.dp, borderColor),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text(entry.action, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    Text(
                        text = "Actor: ${entry.actorUid} (${entry.actorRole.name}) · Target: ${entry.targetUid ?: "N/A"}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (entry.reason.isNotBlank()) {
                        Text(entry.reason, style = MaterialTheme.typography.bodySmall)
                    }
                    Text(
                        text = entry.createdAtIso,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun SectionHeader(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.Bold,
        color = FleearnMagentaBright,
        modifier = Modifier.padding(top = 6.dp)
    )
}

@Composable
private fun EmptyStateCard(message: String) {
    FleearnLuxuryCard(
        cornerRadius = 16.dp,
        contentPadding = PaddingValues(20.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun ReviewActionCard(
    title: String,
    subtitle: String,
    body: String,
    approveLabel: String?,
    rejectLabel: String?,
    onApprove: () -> Unit,
    onReject: () -> Unit
) {
    FleearnLuxuryCard(
        cornerRadius = 16.dp,
        contentPadding = PaddingValues(14.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(title, fontWeight = FontWeight.Bold)
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        if (body.isNotBlank()) {
            Spacer(Modifier.height(6.dp))
            Text(
                text = body,
                style = MaterialTheme.typography.bodySmall,
                maxLines = 4,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (approveLabel != null) {
                Button(
                    onClick = onApprove,
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) { Text(approveLabel) }
            }
            if (rejectLabel != null) {
                OutlinedButton(
                    onClick = onReject,
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) { Text(rejectLabel) }
            }
        }
    }
}

@Composable
private fun DeletableRowCard(
    title: String,
    subtitle: String,
    onDelete: () -> Unit
) {
    FleearnLuxuryCard(
        cornerRadius = 14.dp,
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(title, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            IconButton(
                onClick = onDelete,
                modifier = Modifier.minimumInteractiveComponentSize()
            ) {
                Icon(
                    imageVector = Icons.Outlined.Delete,
                    contentDescription = "Delete $title",
                    tint = MaterialTheme.colorScheme.error
                )
            }
        }
    }
}

@Composable
private fun TicketReplyDialog(
    ticket: SupportTicketItem,
    onDismiss: () -> Unit,
    onSubmit: (status: String, reply: String) -> Unit
) {
    var reply by remember { mutableStateOf(ticket.reply.orEmpty()) }
    var status by remember { mutableStateOf("RESOLVED") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Reply to Ticket", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(ticket.title, style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = status == "RESOLVED",
                        onClick = { status = "RESOLVED" },
                        label = { Text("RESOLVED") }
                    )
                    FilterChip(
                        selected = status == "OPEN",
                        onClick = { status = "OPEN" },
                        label = { Text("OPEN") }
                    )
                }
                OutlinedTextField(
                    value = reply,
                    onValueChange = { reply = it },
                    label = { Text("Reply message") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                enabled = reply.isNotBlank(),
                onClick = { onSubmit(status, reply.trim()) }
            ) { Text("Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun SmmCodeDialog(
    submission: SmmSubmission,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit
) {
    var code by remember { mutableStateOf(submission.moderatorCode) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Update SMM Code", fontWeight = FontWeight.Bold) },
        text = {
            OutlinedTextField(
                value = code,
                onValueChange = { code = it },
                label = { Text("Moderator code") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = {
            Button(onClick = { onSave(code.trim()) }) { Text("Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun AddNoticeDialog(
    onDismiss: () -> Unit,
    onSave: (title: String, body: String) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var body by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Publish Notice", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Title") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = body,
                    onValueChange = { body = it },
                    label = { Text("Message") },
                    minLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                enabled = title.isNotBlank() && body.isNotBlank(),
                onClick = { onSave(title.trim(), body.trim()) }
            ) { Text("Publish") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun AddBannerDialog(
    onDismiss: () -> Unit,
    onSave: (title: String, imageUrl: String, targetUrl: String) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var imageUrl by remember { mutableStateOf("") }
    var targetUrl by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add Banner", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Title") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = imageUrl,
                    onValueChange = { imageUrl = it },
                    label = { Text("Image URL") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = targetUrl,
                    onValueChange = { targetUrl = it },
                    label = { Text("Target URL (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                enabled = title.isNotBlank() && imageUrl.isNotBlank(),
                onClick = { onSave(title.trim(), imageUrl.trim(), targetUrl.trim()) }
            ) { Text("Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

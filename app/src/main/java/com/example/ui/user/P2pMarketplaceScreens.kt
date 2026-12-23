package com.example.ui.user

import android.Manifest
import android.content.pm.PackageManager
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import coil.compose.AsyncImage
import com.example.domain.model.P2pAdItem
import com.example.domain.model.P2pOrderItem
import com.example.domain.model.P2pOrderMessage
import com.example.domain.model.P2pSellerSummary
import com.example.domain.model.UserProfile
import com.example.ui.components.DashedEmptyStateCard
import com.example.ui.components.FleearnBackHeader
import com.example.ui.components.FleearnLuxuryCard
import com.example.ui.components.FleearnPrimaryButton
import com.example.ui.components.brandGradientBackground
import com.example.ui.theme.FleearnMagenta
import com.example.ui.theme.FleearnMagentaBright
import com.example.ui.theme.LocalFleearnColors
import com.example.ui.theme.LocalFleearnFontFamily
import kotlinx.coroutines.delay
import java.io.File
import java.util.Locale

private val P2P_ACCEPTED_BANKS = listOf(
    "Bkash", "Nagad", "Upay", "Cellfin", "Rocket",
    "Bangla QR", "BINANCE", "REDOTPAY", "BANK"
)

@Composable
private fun P2pAvatarCircle(
    photoUrl: String?,
    displayName: String,
    size: Dp = 42.dp,
    showOnlineDot: Boolean? = null
) {
    val ext = LocalFleearnColors.current
    val initial = displayName.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "P"
    Box(modifier = Modifier.size(size)) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxSize()
                .clip(CircleShape)
                .background(ext.softAccentBg)
                .border(1.dp, ext.glassBorder, CircleShape)
        ) {
            Text(
                text = initial,
                color = FleearnMagentaBright,
                fontWeight = FontWeight.Bold,
                fontSize = (size.value * 0.4f).sp
            )
            if (!photoUrl.isNullOrBlank()) {
                AsyncImage(
                    model = photoUrl,
                    contentDescription = displayName,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize().clip(CircleShape)
                )
            }
        }
        if (showOnlineDot != null) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .size(12.dp)
                    .clip(CircleShape)
                    .background(if (showOnlineDot) ext.profitGreen else Color(0xFF94A3B8))
                    .border(2.dp, MaterialTheme.colorScheme.surface, CircleShape)
            )
        }
    }
}

@Composable
private fun P2pStatusPill(status: String) {
    val ext = LocalFleearnColors.current
    val upper = status.uppercase(Locale.US)
    val color = when (upper) {
        "RELEASED", "COMPLETED", "ACTIVE" -> ext.profitGreen
        "PAID" -> Color(0xFF3B82F6)
        "NOT_RECEIVED", "CANCELLED", "PAUSED" -> MaterialTheme.colorScheme.error
        else -> Color(0xFFF59E0B)
    }
    Surface(
        shape = RoundedCornerShape(50),
        color = color.copy(alpha = 0.16f)
    ) {
        Text(
            text = upper.replace("_", " "),
            color = color,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
        )
    }
}

@Composable
fun P2pMarketplaceTab(
    ads: List<P2pAdItem>,
    myOrders: List<P2pOrderItem>,
    isBusy: Boolean,
    onRefresh: () -> Unit,
    onPlaceOrder: (adId: String, amountFsd: Double, selectedBank: String) -> Unit,
    onOpenOrderChat: (String) -> Unit
) {
    val ext = LocalFleearnColors.current
    var selectedAdForBuy by remember { mutableStateOf<P2pAdItem?>(null) }

    LaunchedEffect(Unit) {
        onRefresh()
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, ext.glassBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "P2P FSD Escrow Exchange",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = FleearnMagentaBright
                    )
                    Text(
                        text = "1 FSD = 130.00 BDT wallet credit • Seller funds locked in escrow",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(
                    onClick = onRefresh,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("p2p_market_refresh_btn")
                ) {
                    Icon(Icons.Filled.Refresh, contentDescription = "Refresh P2P Ads")
                }
            }
        }

        if (myOrders.isNotEmpty()) {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, FleearnMagenta.copy(alpha = 0.4f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "My P2P Orders (${myOrders.size})",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    myOrders.take(5).forEach { order ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f))
                                .clickable { onOpenOrderChat(order.id) }
                                .padding(horizontal = 12.dp, vertical = 10.dp)
                                .testTag("p2p_my_order_${order.orderRef}")
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${order.orderRef} • ${String.format(Locale.US, "%.2f", order.amountFsd)} FSD",
                                    fontWeight = FontWeight.Bold,
                                    style = MaterialTheme.typography.labelLarge
                                )
                                Text(
                                    text = "Seller: ${order.sellerName} • Pay ৳${String.format(Locale.US, "%.2f", order.payableBdt)} via ${order.selectedBank}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Spacer(Modifier.width(8.dp))
                            P2pStatusPill(order.status)
                        }
                    }
                }
            }
        }

        if (ads.isEmpty()) {
            DashedEmptyStateCard(
                icon = Icons.Outlined.Storefront,
                title = "No P2P sellers online right now",
                subtitle = "Pull to refresh or check back soon for verified P2P dollar sellers."
            )
        } else {
            ads.forEach { ad ->
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, ext.glassBorder),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("p2p_ad_card_${ad.id}")
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            P2pAvatarCircle(
                                photoUrl = ad.orgLogoUrl,
                                displayName = ad.orgName.ifBlank { "Seller" },
                                size = 46.dp,
                                showOnlineDot = ad.isOnline
                            )
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(
                                        text = ad.orgName.ifBlank { "Verified Seller" },
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = if (ad.isOnline) "• Online" else "• Offline",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (ad.isOnline) ext.profitGreen else MaterialTheme.colorScheme.onSurfaceVariant,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                                Text(
                                    text = "Completion ${String.format(Locale.US, "%.0f", ad.reliabilityPercent)}% (${ad.completedCount} orders) • ~${ad.releaseMinutes} min release",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        // Verification Badges
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            if (ad.kycVerified) {
                                VerificationTagChip("KYC Verified", Icons.Filled.VerifiedUser, ext.profitGreen)
                            }
                            if (ad.emailVerified) {
                                VerificationTagChip("Email Verified", Icons.Filled.MarkEmailRead, Color(0xFF38BDF8))
                            }
                            if (ad.identityVerified) {
                                VerificationTagChip("Identity Verified", Icons.Filled.Badge, ext.goldAccent)
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = "Rate per 1 FSD",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = "৳${String.format(Locale.US, "%.2f", ad.rateBdtPerFsd)}",
                                    fontFamily = LocalFleearnFontFamily.current,
                                    fontSize = 20.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = FleearnMagentaBright
                                )
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = "Available",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = "${String.format(Locale.US, "%.2f", ad.availableFsd)} FSD",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            ad.banks.forEach { bank ->
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant,
                                    border = BorderStroke(1.dp, ext.glassBorder)
                                ) {
                                    Text(
                                        text = bank,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }

                        FleearnPrimaryButton(
                            text = "Buy FSD",
                            enabled = !isBusy && ad.availableFsd >= 0.5,
                            onClick = { selectedAdForBuy = ad },
                            modifier = Modifier.fillMaxWidth(),
                            testTag = "p2p_buy_btn_${ad.id}"
                        )
                    }
                }
            }
        }
    }

    selectedAdForBuy?.let { ad ->
        P2pBuyOrderDialog(
            ad = ad,
            isBusy = isBusy,
            onDismiss = { selectedAdForBuy = null },
            onConfirmOrder = { amountFsd, bank ->
                selectedAdForBuy = null
                onPlaceOrder(ad.id, amountFsd, bank)
            }
        )
    }
}

@Composable
private fun VerificationTagChip(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    tint: Color
) {
    Surface(
        shape = RoundedCornerShape(50),
        color = tint.copy(alpha = 0.14f)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        ) {
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(13.dp))
            Spacer(Modifier.width(4.dp))
            Text(label, color = tint, fontSize = 10.sp, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun P2pBuyOrderDialog(
    ad: P2pAdItem,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onConfirmOrder: (amountFsd: Double, bank: String) -> Unit
) {
    var fsdInput by remember { mutableStateOf("5") }
    var selectedBank by remember(ad) { mutableStateOf(ad.banks.firstOrNull() ?: "Bkash") }

    val fsdAmount = fsdInput.toDoubleOrNull() ?: 0.0
    val totalPayableBdt = fsdAmount * ad.rateBdtPerFsd
    val walletCreditBdt = fsdAmount * 130.0
    val valid = fsdAmount > 0.0 && fsdAmount <= ad.availableFsd + 0.0001 && selectedBank.isNotBlank() && !isBusy

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column {
                Text("Buy FSD from ${ad.orgName}", fontWeight = FontWeight.Bold)
                Text(
                    text = "Rate: ৳${String.format(Locale.US, "%.2f", ad.rateBdtPerFsd)} / FSD • Release ~${ad.releaseMinutes}m",
                    style = MaterialTheme.typography.labelSmall,
                    color = FleearnMagentaBright
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .imePadding(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("Seller Payment Instructions", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                        Text(
                            text = ad.instructions.ifBlank { "Pay using one of the accepted banks below and confirm payment in escrow chat." },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                OutlinedTextField(
                    value = fsdInput,
                    onValueChange = { fsdInput = it.filter { c -> c.isDigit() || c == '.' } },
                    label = { Text("Amount to Buy (FSD) • Max ${String.format(Locale.US, "%.2f", ad.availableFsd)}") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("p2p_buy_fsd_input")
                )

                Text("Select Payment Bank", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ad.banks.forEach { bank ->
                        FilterChip(
                            selected = selectedBank == bank,
                            onClick = { selectedBank = bank },
                            label = { Text(bank) },
                            modifier = Modifier.heightIn(min = 48.dp)
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = LocalFleearnColors.current.softAccentBg,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Wallet Credit (1 FSD = 130 BDT):", style = MaterialTheme.typography.bodySmall)
                            Text("৳${String.format(Locale.US, "%.2f", walletCreditBdt)}", fontWeight = FontWeight.Bold)
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Total Payable to Seller:", style = MaterialTheme.typography.bodySmall)
                            Text(
                                text = "৳${String.format(Locale.US, "%.2f", totalPayableBdt)}",
                                fontWeight = FontWeight.ExtraBold,
                                color = FleearnMagentaBright
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            FleearnPrimaryButton(
                text = "Order Now",
                enabled = valid,
                onClick = { onConfirmOrder(fsdAmount, selectedBank) },
                testTag = "p2p_order_now_btn"
            )
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun P2pOrderChatScreen(
    order: P2pOrderItem,
    messages: List<P2pOrderMessage>,
    myUid: String,
    isBusy: Boolean,
    onBack: () -> Unit,
    onRefresh: () -> Unit,
    onSendText: (String) -> Unit,
    onSendVoice: (File, Int) -> Unit,
    onMarkPaid: () -> Unit,
    onMarkNotReceived: () -> Unit,
    onReleaseDollars: () -> Unit,
    onCancelOrder: () -> Unit,
    onNotice: (String) -> Unit
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    val ext = LocalFleearnColors.current
    val listState = rememberLazyListState()
    var draft by remember { mutableStateOf("") }
    var showReleaseConfirm by remember { mutableStateOf(false) }
    var showCancelConfirm by remember { mutableStateOf(false) }

    val isBuyer = myUid == order.buyerUid
    val isSeller = myUid == order.sellerUid
    val isTerminal = order.status == "RELEASED" || order.status == "CANCELLED"

    // 3-minute cooldown tracker for "I have made this payment"
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(order.paymentMarkedAtMs, order.status) {
        while (!isTerminal) {
            nowMs = System.currentTimeMillis()
            delay(1000L)
        }
    }
    val cooldownRemainingSec = if (order.paymentMarkedAtMs > 0L) {
        ((180_000L - (nowMs - order.paymentMarkedAtMs)).coerceAtLeast(0L) / 1000L).toInt()
    } else 0

    // Voice recorder & player
    var isRecording by remember { mutableStateOf(false) }
    var recordSeconds by remember { mutableIntStateOf(0) }
    var recorder by remember { mutableStateOf<MediaRecorder?>(null) }
    var recordingFile by remember { mutableStateOf<File?>(null) }
    var playingMessageId by remember { mutableStateOf<String?>(null) }
    var mediaPlayer by remember { mutableStateOf<MediaPlayer?>(null) }

    LaunchedEffect(order.id) {
        while (true) {
            onRefresh()
            delay(4000L)
        }
    }

    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.lastIndex)
        }
    }

    LaunchedEffect(isRecording) {
        while (isRecording) {
            delay(1000L)
            recordSeconds += 1
        }
    }

    fun stopPlayback() {
        runCatching {
            mediaPlayer?.stop()
            mediaPlayer?.release()
        }
        mediaPlayer = null
        playingMessageId = null
    }

    fun startPlayback(msgId: String, audioUrl: String) {
        if (playingMessageId == msgId) {
            stopPlayback()
            return
        }
        stopPlayback()
        runCatching {
            mediaPlayer = MediaPlayer().apply {
                setDataSource(audioUrl)
                setOnPreparedListener {
                    playingMessageId = msgId
                    start()
                }
                setOnCompletionListener { stopPlayback() }
                setOnErrorListener { _, _, _ ->
                    stopPlayback()
                    onNotice("Unable to play voice note.")
                    true
                }
                prepareAsync()
            }
        }.onFailure {
            stopPlayback()
            onNotice("Unable to play voice note.")
        }
    }

    fun beginRecording() {
        val outFile = File(context.cacheDir, "p2p_voice_${System.currentTimeMillis()}.m4a")
        runCatching {
            val mr = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) MediaRecorder(context)
            else @Suppress("DEPRECATION") MediaRecorder()
            mr.setAudioSource(MediaRecorder.AudioSource.MIC)
            mr.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            mr.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            mr.setAudioEncodingBitRate(96000)
            mr.setAudioSamplingRate(44100)
            mr.setOutputFile(outFile.absolutePath)
            mr.prepare()
            mr.start()
            recorder = mr
            recordingFile = outFile
            recordSeconds = 0
            isRecording = true
        }.onFailure {
            runCatching { outFile.delete() }
            onNotice("Unable to start microphone recording.")
        }
    }

    fun stopRecording(send: Boolean) {
        val mr = recorder
        val file = recordingFile
        val elapsed = recordSeconds.coerceAtLeast(1)
        recorder = null
        recordingFile = null
        isRecording = false
        recordSeconds = 0
        runCatching { mr?.stop() }
        runCatching { mr?.release() }
        if (send && file != null && file.exists() && file.length() > 0L) {
            onSendVoice(file, elapsed)
        } else {
            runCatching { file?.delete() }
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            stopPlayback()
            runCatching { recorder?.stop(); recorder?.release() }
            recorder = null
            runCatching { recordingFile?.delete() }
            recordingFile = null
        }
    }

    val micPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) beginRecording() else onNotice("Microphone permission is required for voice notes.")
    }

    val peerName = if (isBuyer) order.sellerName else order.buyerName
    val peerPhoto = if (isBuyer) order.sellerPhotoUrl else order.buyerPhotoUrl

    if (showReleaseConfirm) {
        AlertDialog(
            onDismissRequest = { showReleaseConfirm = false },
            title = { Text("Confirm Release Dollars", fontWeight = FontWeight.Bold) },
            text = {
                Text("Release ${String.format(Locale.US, "%.2f", order.amountFsd)} FSD (৳${String.format(Locale.US, "%.2f", order.creditBdt)}) to ${order.buyerName}? This action cannot be undone.")
            },
            confirmButton = {
                FleearnPrimaryButton(
                    text = "Confirm Release",
                    onClick = {
                        showReleaseConfirm = false
                        onReleaseDollars()
                    },
                    testTag = "p2p_confirm_release_btn"
                )
            },
            dismissButton = {
                TextButton(onClick = { showReleaseConfirm = false }) { Text("Cancel") }
            }
        )
    }

    if (showCancelConfirm) {
        AlertDialog(
            onDismissRequest = { showCancelConfirm = false },
            title = { Text("Cancel P2P Order?", fontWeight = FontWeight.Bold) },
            text = { Text("Cancel order ${order.orderRef}? Seller escrow will be unlocked.") },
            confirmButton = {
                FleearnPrimaryButton(
                    text = "Yes, Cancel",
                    onClick = {
                        showCancelConfirm = false
                        onCancelOrder()
                    }
                )
            },
            dismissButton = {
                TextButton(onClick = { showCancelConfirm = false }) { Text("Keep Order") }
            }
        )
    }

    Scaffold(
        contentWindowInsets = WindowInsets(0),
        topBar = {
            TopAppBar(
                windowInsets = WindowInsets.statusBars,
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        P2pAvatarCircle(photoUrl = peerPhoto, displayName = peerName.ifBlank { "Peer" }, size = 36.dp)
                        Column {
                            Text(peerName.ifBlank { "P2P Counterparty" }, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text("Order ${order.orderRef}", style = MaterialTheme.typography.labelSmall, color = FleearnMagentaBright)
                        }
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.minimumInteractiveComponentSize()) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(onClick = onRefresh, modifier = Modifier.minimumInteractiveComponentSize()) {
                        Icon(Icons.Filled.Refresh, contentDescription = "Refresh Order")
                    }
                }
            )
        }
    ) { inner ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(inner)
                .navigationBarsPadding()
                .imePadding()
        ) {
            // Escrow Order Summary + Action Controls
            Surface(
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, ext.glassBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "${String.format(Locale.US, "%.2f", order.amountFsd)} FSD · Wallet ৳${String.format(Locale.US, "%.2f", order.creditBdt)}",
                                fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.titleSmall
                            )
                            Text(
                                text = "Pay ৳${String.format(Locale.US, "%.2f", order.payableBdt)} via ${order.selectedBank}",
                                style = MaterialTheme.typography.bodySmall,
                                color = FleearnMagentaBright,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        P2pStatusPill(order.status)
                    }

                    if (!isTerminal) {
                        if (isBuyer) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                FleearnPrimaryButton(
                                    text = if (cooldownRemainingSec > 0) {
                                        "Wait ${String.format(Locale.US, "%02d:%02d", cooldownRemainingSec / 60, cooldownRemainingSec % 60)}"
                                    } else {
                                        "I have made this payment"
                                    },
                                    enabled = !isBusy && cooldownRemainingSec == 0,
                                    onClick = onMarkPaid,
                                    modifier = Modifier.weight(1.4f),
                                    testTag = "p2p_mark_paid_btn"
                                )
                                if (order.status == "PENDING") {
                                    OutlinedButton(
                                        onClick = { showCancelConfirm = true },
                                        enabled = !isBusy,
                                        modifier = Modifier
                                            .weight(0.7f)
                                            .height(48.dp)
                                    ) {
                                        Text("Cancel", color = MaterialTheme.colorScheme.error, maxLines = 1)
                                    }
                                }
                            }
                        } else if (isSeller) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                OutlinedButton(
                                    onClick = onMarkNotReceived,
                                    enabled = !isBusy,
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("p2p_not_received_btn")
                                ) {
                                    Text("Payment Not Received", maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                FleearnPrimaryButton(
                                    text = "Release Dollars",
                                    enabled = !isBusy,
                                    onClick = { showReleaseConfirm = true },
                                    modifier = Modifier.weight(1f),
                                    testTag = "p2p_release_dollars_btn"
                                )
                            }
                        }
                    }
                }
            }

            LazyColumn(
                state = listState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp),
                contentPadding = PaddingValues(vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(messages, key = { it.id }) { msg ->
                    if (msg.senderUid == "SYSTEM" || msg.messageType.equals("SYSTEM", ignoreCase = true)) {
                        Box(
                            modifier = Modifier.fillMaxWidth(),
                            contentAlignment = Alignment.Center
                        ) {
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = ext.softAccentBg,
                                border = BorderStroke(1.dp, ext.glassBorder)
                            ) {
                                Text(
                                    text = msg.content,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = FleearnMagentaBright,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                )
                            }
                        }
                    } else {
                        val isMine = msg.senderUid == myUid
                        val bubbleColor = if (isMine) FleearnMagenta else MaterialTheme.colorScheme.surfaceVariant
                        val textColor = if (isMine) Color.White else MaterialTheme.colorScheme.onSurface
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = if (isMine) Arrangement.End else Arrangement.Start,
                            verticalAlignment = Alignment.Bottom
                        ) {
                            if (!isMine) {
                                P2pAvatarCircle(
                                    photoUrl = msg.senderPhotoUrl ?: peerPhoto,
                                    displayName = msg.senderName.ifBlank { peerName },
                                    size = 30.dp
                                )
                                Spacer(Modifier.width(6.dp))
                            }
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = bubbleColor,
                                modifier = Modifier.widthIn(max = 265.dp)
                            ) {
                                Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                                    if (!isMine && msg.senderName.isNotBlank()) {
                                        Text(
                                            text = msg.senderName,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = FleearnMagentaBright,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                    if (msg.messageType.equals("VOICE", ignoreCase = true)) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier
                                                .minimumInteractiveComponentSize()
                                                .clickable { startPlayback(msg.id, msg.content) }
                                        ) {
                                            Icon(
                                                if (playingMessageId == msg.id) Icons.Filled.PauseCircle else Icons.Filled.PlayCircle,
                                                contentDescription = "Play Voice Note",
                                                tint = textColor,
                                                modifier = Modifier.size(32.dp)
                                            )
                                            Spacer(Modifier.width(8.dp))
                                            Text(
                                                text = String.format(Locale.US, "%02d:%02d", msg.voiceDurationSec / 60, msg.voiceDurationSec % 60),
                                                color = textColor,
                                                fontFamily = LocalFleearnFontFamily.current
                                            )
                                        }
                                    } else {
                                        Text(msg.content, color = textColor)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Input bar
            Surface(
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, ext.glassBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                if (isRecording) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp)
                    ) {
                        IconButton(onClick = { stopRecording(send = false) }) {
                            Icon(Icons.Filled.Close, contentDescription = "Cancel", tint = MaterialTheme.colorScheme.error)
                        }
                        Text(
                            text = "Recording ${String.format(Locale.US, "%02d:%02d", recordSeconds / 60, recordSeconds % 60)}",
                            fontFamily = LocalFleearnFontFamily.current,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(
                            onClick = { stopRecording(send = true) },
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .brandGradientBackground(true)
                        ) {
                            Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Send Voice", tint = Color.White)
                        }
                    }
                } else {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 8.dp)
                    ) {
                        OutlinedTextField(
                            value = draft,
                            onValueChange = { draft = it },
                            placeholder = { Text("Message in escrow chat...") },
                            singleLine = true,
                            shape = RoundedCornerShape(24.dp),
                            modifier = Modifier.weight(1f)
                        )
                        if (draft.isNotBlank()) {
                            IconButton(
                                onClick = {
                                    onSendText(draft.trim())
                                    draft = ""
                                },
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .brandGradientBackground(true)
                            ) {
                                Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Send", tint = Color.White)
                            }
                        } else {
                            IconButton(
                                onClick = {
                                    if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
                                        beginRecording()
                                    } else {
                                        micPermLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                    }
                                },
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .brandGradientBackground(true)
                            ) {
                                Icon(Icons.Filled.Mic, contentDescription = "Record Voice", tint = Color.White)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun P2pReleasedPopupDialog(
    order: P2pOrderItem,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.Filled.CheckCircle,
                contentDescription = "FSD Released",
                tint = LocalFleearnColors.current.profitGreen,
                modifier = Modifier.size(42.dp)
            )
        },
        title = { Text("FSD Released!", fontWeight = FontWeight.Bold) },
        text = {
            Text(
                "Seller has released ${String.format(Locale.US, "%.2f", order.amountFsd)} FSD " +
                    "(৳${String.format(Locale.US, "%.2f", order.creditBdt)} credited) for order ${order.orderRef} to your wallet!"
            )
        },
        confirmButton = {
            FleearnPrimaryButton(
                text = "Great!",
                onClick = onDismiss,
                testTag = "p2p_released_popup_ok_btn"
            )
        }
    )
}

@Composable
fun PublisherP2pHubScreen(
    profile: UserProfile?,
    summary: P2pSellerSummary,
    isBusy: Boolean,
    onBack: () -> Unit,
    onRefresh: () -> Unit,
    onCreateAd: (rateBdtPerFsd: Double, releaseMinutes: Int, instructions: String, banks: List<String>, activeDays: Int, onSuccess: () -> Unit) -> Unit,
    onToggleAd: (adId: String) -> Unit,
    onOpenOrderChat: (orderId: String) -> Unit
) {
    BackHandler(onBack = onBack)
    val ext = LocalFleearnColors.current
    var tab by remember { mutableIntStateOf(0) } // 0=Create Ad, 1=Orders, 2=History

    // Create Ad Form state
    var rateInput by remember { mutableStateOf("130") }
    var releaseMinInput by remember { mutableStateOf("15") }
    var daysInput by remember { mutableStateOf("7") }
    var instructionsInput by remember { mutableStateOf("") }
    var selectedBanks by remember { mutableStateOf(setOf("Bkash", "Nagad")) }
    var showPublishConfirm by remember { mutableStateOf(false) }

    val rateVal = rateInput.toDoubleOrNull() ?: 0.0
    val releaseVal = releaseMinInput.toIntOrNull() ?: 0
    val daysVal = daysInput.toIntOrNull() ?: 0
    val feeBdt = 10.0 + (0.10 * daysVal.coerceAtLeast(1))
    val balanceFsd = (profile?.balanceBdt ?: 0.0) / 130.0
    val formValid = rateVal > 0 && releaseVal > 0 && daysVal > 0 && instructionsInput.isNotBlank() && selectedBanks.isNotEmpty() && !isBusy

    LaunchedEffect(Unit) {
        onRefresh()
    }

    if (showPublishConfirm) {
        AlertDialog(
            onDismissRequest = { showPublishConfirm = false },
            title = { Text("Confirm P2P Ad Placement", fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    "Publish your P2P FSD offer at ৳${String.format(Locale.US, "%.2f", rateVal)} / FSD for $daysVal day(s)?\n\n" +
                        "Placement Fee: ৳${String.format(Locale.US, "%.2f", feeBdt)} (10 BDT + 0.10 BDT/day)."
                )
            },
            confirmButton = {
                FleearnPrimaryButton(
                    text = "Confirm Publish",
                    onClick = {
                        showPublishConfirm = false
                        onCreateAd(rateVal, releaseVal, instructionsInput.trim(), selectedBanks.toList(), daysVal) {
                            instructionsInput = ""
                            tab = 2
                        }
                    },
                    testTag = "p2p_confirm_publish_ad_btn"
                )
            },
            dismissButton = {
                TextButton(onClick = { showPublishConfirm = false }) { Text("Cancel") }
            }
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.navigationBars)
            .imePadding()
    ) {
        FleearnBackHeader(
            title = "P2P Marketplace Hub",
            subtitle = "Balance: ${String.format(Locale.US, "%.2f", balanceFsd)} FSD (1 FSD = 130 BDT)",
            onBack = onBack
        )

        // 3-Tab Segmented Bar
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surfaceVariant,
            border = BorderStroke(1.dp, ext.glassBorder),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                val tabTitles = listOf(
                    "Create Ad",
                    "Orders (${summary.activeOrders.size})",
                    "History"
                )
                tabTitles.forEachIndexed { idx, label ->
                    val selected = tab == idx
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = if (selected) ext.segmentedActivePill else Color.Transparent,
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(20.dp))
                            .clickable {
                                tab = idx
                                onRefresh()
                            }
                            .testTag("pub_p2p_tab_$idx")
                    ) {
                        Box(
                            modifier = Modifier.padding(vertical = 10.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                                color = if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(12.dp))

        when (tab) {
            0 -> {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 6.dp)
                        .padding(bottom = 32.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    FleearnLuxuryCard(modifier = Modifier.fillMaxWidth()) {
                        Text("Create P2P Dollar Ad", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "Buyers pay you via your selected banks and receive FSD from your locked wallet balance upon release.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(12.dp))
                        OutlinedTextField(
                            value = rateInput,
                            onValueChange = { rateInput = it.filter { c -> c.isDigit() || c == '.' } },
                            label = { Text("Selling Rate (BDT per 1 FSD)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                            OutlinedTextField(
                                value = releaseMinInput,
                                onValueChange = { releaseMinInput = it.filter(Char::isDigit) },
                                label = { Text("Est. Release (Min)") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = daysInput,
                                onValueChange = { daysInput = it.filter(Char::isDigit) },
                                label = { Text("Active Days") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Spacer(Modifier.height(8.dp))
                        OutlinedTextField(
                            value = instructionsInput,
                            onValueChange = { instructionsInput = it },
                            label = { Text("Payment Account & Instructions for Buyer") },
                            minLines = 3,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(Modifier.height(10.dp))
                        Text("Accepted Payment Banks", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(6.dp))
                        P2P_ACCEPTED_BANKS.chunked(3).forEach { rowBanks ->
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                rowBanks.forEach { bank ->
                                    val chosen = bank in selectedBanks
                                    FilterChip(
                                        selected = chosen,
                                        onClick = {
                                            selectedBanks = if (chosen) selectedBanks - bank else selectedBanks + bank
                                        },
                                        label = { Text(bank, maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = 11.sp) },
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 48.dp)
                                    )
                                }
                                repeat((3 - rowBanks.size).coerceAtLeast(0)) { Spacer(Modifier.weight(1f)) }
                            }
                            Spacer(Modifier.height(4.dp))
                        }
                        Spacer(Modifier.height(10.dp))
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = ext.softAccentBg,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Ad Placement Fee:", fontWeight = FontWeight.SemiBold)
                                Text(
                                    text = "৳${String.format(Locale.US, "%.2f", feeBdt)} (10 + 0.10/day)",
                                    color = FleearnMagentaBright,
                                    fontWeight = FontWeight.ExtraBold
                                )
                            }
                        }
                        Spacer(Modifier.height(14.dp))
                        FleearnPrimaryButton(
                            text = "Publish P2P Ad (৳${String.format(Locale.US, "%.2f", feeBdt)})",
                            enabled = formValid,
                            onClick = { showPublishConfirm = true },
                            modifier = Modifier.fillMaxWidth(),
                            testTag = "pub_p2p_create_btn"
                        )
                    }
                }
            }

            1 -> {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 32.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (summary.activeOrders.isEmpty()) {
                        item {
                            DashedEmptyStateCard(
                                icon = Icons.Outlined.ReceiptLong,
                                title = "No active P2P orders",
                                subtitle = "Incoming buyer orders awaiting payment or dollar release appear here."
                            )
                        }
                    } else {
                        items(summary.activeOrders, key = { it.id }) { order ->
                            PublisherP2pOrderRow(order = order, onOpenChat = { onOpenOrderChat(order.id) })
                        }
                    }
                }
            }

            else -> {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 32.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    item {
                        Text(
                            text = "My Posted P2P Ads (${summary.myAds.size})",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = FleearnMagentaBright
                        )
                    }
                    if (summary.myAds.isEmpty()) {
                        item {
                            Text("No P2P advertisements created yet.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    } else {
                        items(summary.myAds, key = { "ad_${it.id}" }) { ad ->
                            FleearnLuxuryCard(modifier = Modifier.fillMaxWidth()) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("৳${String.format(Locale.US, "%.2f", ad.rateBdtPerFsd)} / FSD • ${ad.activeDays}d", fontWeight = FontWeight.Bold)
                                        Text(
                                            text = "Banks: ${ad.banks.joinToString(", ")} • Reliability ${String.format(Locale.US, "%.0f", ad.reliabilityPercent)}%",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    P2pStatusPill(if (ad.active) "ACTIVE" else "PAUSED")
                                }
                                Spacer(Modifier.height(8.dp))
                                OutlinedButton(
                                    onClick = { onToggleAd(ad.id) },
                                    enabled = !isBusy,
                                    modifier = Modifier.fillMaxWidth().height(48.dp)
                                ) {
                                    Text(if (ad.active) "Pause Ad" else "Activate Ad")
                                }
                            }
                        }
                    }

                    item {
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "Past & Completed P2P Orders (${summary.historyOrders.size})",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = FleearnMagentaBright
                        )
                    }
                    if (summary.historyOrders.isEmpty()) {
                        item {
                            Text("No completed or cancelled P2P orders yet.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    } else {
                        items(summary.historyOrders, key = { "hist_${it.id}" }) { order ->
                            PublisherP2pOrderRow(order = order, onOpenChat = { onOpenOrderChat(order.id) })
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PublisherP2pOrderRow(
    order: P2pOrderItem,
    onOpenChat: () -> Unit
) {
    FleearnLuxuryCard(
        onClick = onOpenChat,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            P2pAvatarCircle(photoUrl = order.buyerPhotoUrl, displayName = order.buyerName.ifBlank { "Buyer" }, size = 40.dp)
            Column(modifier = Modifier.weight(1f)) {
                Text("${order.orderRef} • ${order.buyerName}", fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    text = "${String.format(Locale.US, "%.2f", order.amountFsd)} FSD (৳${String.format(Locale.US, "%.2f", order.payableBdt)}) • ${order.selectedBank}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            P2pStatusPill(order.status)
        }
        Spacer(Modifier.height(8.dp))
        FleearnPrimaryButton(
            text = "Open Escrow Chat",
            icon = Icons.Filled.Chat,
            onClick = onOpenChat,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

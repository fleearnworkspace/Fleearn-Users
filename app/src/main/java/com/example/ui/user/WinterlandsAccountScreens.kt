package com.example.ui.user

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Badge
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.SupportAgent
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material.icons.outlined.Verified
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.domain.model.KycRequestItem
import com.example.domain.model.SavedAccountEntry
import com.example.domain.model.UniqueUidCheckResult
import com.example.ui.theme.LocalFleearnColors

private val KYC_DOC_TYPES = listOf(
    "National Identity Card",
    "Birth Certificate",
    "Driving License",
    "Passport"
)

@Composable
fun KycVerificationScreen(
    kycStatus: String,
    latestRequest: KycRequestItem?,
    kycFeeBdt: Double = 10.0,
    isUploading: Boolean,
    onBack: () -> Unit,
    onUploadPhoto: (uri: android.net.Uri, folder: String, onUploaded: (String) -> Unit) -> Unit,
    onSubmitKyc: (docType: String, frontUrl: String, backUrl: String, selfieUrl: String, otpPhone: String) -> Unit,
    onVerifyOtp: (String) -> Unit
) {
    BackHandler(onBack = onBack)
    val ext = LocalFleearnColors.current
    val accent = MaterialTheme.colorScheme.primary

    var selectedDocType by remember { mutableStateOf(KYC_DOC_TYPES.first()) }
    var docMenuExpanded by remember { mutableStateOf(false) }
    var frontUrl by remember { mutableStateOf("") }
    var backUrl by remember { mutableStateOf("") }
    var selfieUrl by remember { mutableStateOf("") }
    var otpPhone by remember { mutableStateOf("") }
    var otpCode by remember { mutableStateOf("") }
    var activePickerSlot by remember { mutableStateOf("") }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            onUploadPhoto(uri, "kyc") { uploaded ->
                when (activePickerSlot) {
                    "front" -> frontUrl = uploaded
                    "back" -> backUrl = uploaded
                    "selfie" -> selfieUrl = uploaded
                }
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .padding(bottom = 110.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        SimpleBackBar("KYC Verification", onBack)

        if (kycStatus.equals("VERIFIED", ignoreCase = true)) {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = ext.profitGreen.copy(alpha = 0.12f),
                border = BorderStroke(1.dp, ext.profitGreen),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Outlined.Verified, contentDescription = "Verified", tint = ext.profitGreen, modifier = Modifier.size(56.dp))
                    Text("Account Verified", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Text(
                        "Your identity verification is complete. You can now post Gigs and Courses.",
                        style = MaterialTheme.typography.bodySmall,
                        textAlign = TextAlign.Center
                    )
                }
            }
            return@Column
        }

        if (kycStatus.equals("PENDING", ignoreCase = true) && latestRequest != null) {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = accent.copy(alpha = 0.08f),
                border = BorderStroke(1.dp, accent.copy(alpha = 0.35f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("KYC Waiting for Approval", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                    Text(
                        "KYC is waiting for approval, Once Approved you will notified. N:B - please Verify OTP for confirmation",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text("Document: ${latestRequest.docType} • Phone: ${latestRequest.otpPhone}", style = MaterialTheme.typography.labelSmall)
                    OutlinedTextField(
                        value = otpCode,
                        onValueChange = { otpCode = it.filter { ch -> ch.isDigit() }.take(5) },
                        label = { Text("Enter 5-digit OTP from Admin") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("kyc_otp_input")
                    )
                    Button(
                        onClick = { onVerifyOtp(otpCode) },
                        enabled = otpCode.length == 5 && !isUploading,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("kyc_otp_verify_btn")
                    ) {
                        Text("Verify OTP", fontWeight = FontWeight.Bold)
                    }
                }
            }
            return@Column
        }

        if (kycStatus.equals("REJECTED", ignoreCase = true)) {
            val reasonText = latestRequest?.rejectionReason?.takeIf { it.isNotBlank() }
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.error.copy(alpha = 0.1f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = if (reasonText != null) {
                        "Previous KYC submission was rejected: $reasonText. Please upload clear documents and submit again."
                    } else {
                        "Previous KYC submission was rejected and deleted. Please upload clear documents and submit again."
                    },
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(12.dp)
                )
            }
        }

        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, ext.glassBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Submit Identity Documents", fontWeight = FontWeight.Bold)
                Text(
                    "Verification fee: ৳${String.format(java.util.Locale.US, "%.0f", kycFeeBdt)} (deducted from wallet). Upload clear photos.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Box {
                    OutlinedButton(
                        onClick = { docMenuExpanded = true },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                    ) {
                        Text("Document Type: $selectedDocType", modifier = Modifier.weight(1f), textAlign = TextAlign.Start)
                    }
                    DropdownMenu(expanded = docMenuExpanded, onDismissRequest = { docMenuExpanded = false }) {
                        KYC_DOC_TYPES.forEach { dt ->
                            DropdownMenuItem(
                                text = { Text(dt) },
                                onClick = {
                                    selectedDocType = dt
                                    docMenuExpanded = false
                                }
                            )
                        }
                    }
                }

                KycPhotoSlot("Document Front Photo", frontUrl) {
                    activePickerSlot = "front"
                    picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                }
                KycPhotoSlot("Document Back Photo", backUrl) {
                    activePickerSlot = "back"
                    picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                }
                KycPhotoSlot("Recent Selfie Photo", selfieUrl) {
                    activePickerSlot = "selfie"
                    picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                }

                OutlinedTextField(
                    value = otpPhone,
                    onValueChange = { otpPhone = it },
                    label = { Text("Phone Number for OTP") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("kyc_phone_input")
                )

                Button(
                    onClick = { onSubmitKyc(selectedDocType, frontUrl, backUrl, selfieUrl, otpPhone.trim()) },
                    enabled = !isUploading && frontUrl.isNotBlank() && backUrl.isNotBlank() && selfieUrl.isNotBlank() && otpPhone.isNotBlank(),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("kyc_submit_btn")
                ) {
                    if (isUploading) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), color = Color.White, strokeWidth = 2.dp)
                    } else {
                        Text("Submit KYC (৳${String.format(java.util.Locale.US, "%.0f", kycFeeBdt)})", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
private fun KycPhotoSlot(label: String, url: String, onPick: () -> Unit) {
    val ext = LocalFleearnColors.current
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        border = BorderStroke(1.dp, if (url.isNotBlank()) ext.profitGreen else ext.glassBorder),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onPick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (url.isNotBlank()) {
                AsyncImage(model = url, contentDescription = label, modifier = Modifier.size(40.dp).clip(RoundedCornerShape(8.dp)))
            } else {
                Icon(Icons.Outlined.Image, contentDescription = label, tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Spacer(Modifier.width(12.dp))
            Text(
                text = if (url.isNotBlank()) "$label uploaded" else "Tap to upload $label",
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.weight(1f)
            )
            if (url.isNotBlank()) {
                Icon(Icons.Outlined.CheckCircle, contentDescription = "Uploaded", tint = ext.profitGreen)
            }
        }
    }
}

@Composable
fun UniqueUidScreen(
    currentUid: String,
    checkResult: UniqueUidCheckResult?,
    isBusy: Boolean,
    onBack: () -> Unit,
    onCheckAvailability: (String) -> Unit,
    onBuyWithWallet: (String) -> Unit,
    onBuyWithInstantPay: (Double) -> Unit
) {
    BackHandler(onBack = onBack)
    val ext = LocalFleearnColors.current
    var queryUid by remember { mutableStateOf("") }
    var showPayMethodDialog by remember { mutableStateOf(false) }

    if (showPayMethodDialog && checkResult?.available == true) {
        AlertDialog(
            onDismissRequest = { showPayMethodDialog = false },
            title = { Text("Choose Payment Method", fontWeight = FontWeight.Bold) },
            text = { Text("Upgrade your UID to ${checkResult.uid} for ৳${String.format(java.util.Locale.US, "%.0f", checkResult.priceBdt)}.") },
            confirmButton = {
                Button(onClick = {
                    showPayMethodDialog = false
                    onBuyWithWallet(checkResult.uid)
                }) {
                    Text("Wallet Pay")
                }
            },
            dismissButton = {
                OutlinedButton(onClick = {
                    showPayMethodDialog = false
                    onBuyWithInstantPay(checkResult.priceBdt)
                }) {
                    Text("Instant Pay")
                }
            }
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .padding(bottom = 110.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        SimpleBackBar("Unique UID", onBack)
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, ext.glassBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Outlined.Badge, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(8.dp))
                    Text("Current UID: $currentUid", fontWeight = FontWeight.Bold)
                }
                OutlinedTextField(
                    value = queryUid,
                    onValueChange = { queryUid = it.filter { ch -> ch.isDigit() }.take(12) },
                    label = { Text("Type your mind") },
                    placeholder = { Text("Enter 4–12 digit custom UID") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("unique_uid_input")
                )
                Button(
                    onClick = { onCheckAvailability(queryUid) },
                    enabled = queryUid.length in 4..12 && !isBusy,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("unique_uid_search_btn")
                ) {
                    Icon(Icons.Outlined.Search, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Search for Available", fontWeight = FontWeight.Bold)
                }

                if (checkResult != null) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (checkResult.available) ext.profitGreen.copy(alpha = 0.12f) else MaterialTheme.colorScheme.error.copy(alpha = 0.1f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = checkResult.message,
                                fontWeight = FontWeight.Bold,
                                color = if (checkResult.available) ext.profitGreen else MaterialTheme.colorScheme.error
                            )
                            if (checkResult.available) {
                                Button(
                                    onClick = { showPayMethodDialog = true },
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .testTag("unique_uid_buy_btn")
                                ) {
                                    Text("Make it Yours (৳${String.format(java.util.Locale.US, "%.0f", checkResult.priceBdt)})", fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun SupportChooserDialog(
    aiSupportUrl: String,
    onDismiss: () -> Unit,
    onManualSupport: () -> Unit,
    onOpenAiSupport: (String) -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Outlined.SupportAgent, contentDescription = null) },
        title = { Text("Choose Support Channel", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(
                    onClick = {
                        onDismiss()
                        onManualSupport()
                    },
                    modifier = Modifier.fillMaxWidth().height(48.dp)
                ) {
                    Text("Manual Support")
                }
                OutlinedButton(
                    onClick = {
                        onDismiss()
                        onOpenAiSupport(aiSupportUrl)
                    },
                    enabled = aiSupportUrl.isNotBlank(),
                    modifier = Modifier.fillMaxWidth().height(48.dp)
                ) {
                    Text(if (aiSupportUrl.isNotBlank()) "Instant AI Support" else "Instant AI Support (Not configured)")
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
fun SwitchAccountDialog(
    savedAccounts: List<SavedAccountEntry>,
    activeUid: String,
    onDismiss: () -> Unit,
    onSwitchWithPin: (uid: String, pin: String) -> Unit
) {
    var selectedAccount by remember { mutableStateOf<SavedAccountEntry?>(null) }
    var pinInput by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Outlined.SwapHoriz, contentDescription = null) },
        title = { Text(if (selectedAccount == null) "Switch Account" else "Enter PIN for ${selectedAccount?.name}", fontWeight = FontWeight.Bold) },
        text = {
            if (selectedAccount == null) {
                if (savedAccounts.isEmpty()) {
                    Text("No saved accounts on this device yet.")
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        savedAccounts.forEach { acc ->
                            val isCurrent = acc.uid == activeUid
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                border = if (isCurrent) BorderStroke(1.dp, MaterialTheme.colorScheme.primary) else null,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { if (!isCurrent) selectedAccount = acc }
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier.size(36.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(acc.name.take(1).uppercase(), fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                                    }
                                    Spacer(Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(acc.name, fontWeight = FontWeight.Bold)
                                        Text("UID: ${maskUidLast4(acc.uid)}", style = MaterialTheme.typography.labelSmall)
                                    }
                                    if (isCurrent) {
                                        Text("Active", color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                OutlinedTextField(
                    value = pinInput,
                    onValueChange = { pinInput = it.filter { ch -> ch.isDigit() }.take(6) },
                    label = { Text("6-digit PIN") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            if (selectedAccount != null) {
                Button(
                    onClick = {
                        onSwitchWithPin(selectedAccount!!.uid, pinInput)
                        onDismiss()
                    },
                    enabled = pinInput.length == 6
                ) {
                    Text("Switch Now")
                }
            }
        },
        dismissButton = {
            TextButton(onClick = {
                if (selectedAccount != null) {
                    selectedAccount = null
                    pinInput = ""
                } else {
                    onDismiss()
                }
            }) {
                Text(if (selectedAccount != null) "Back" else "Close")
            }
        }
    )
}

@Composable
internal fun SimpleBackBar(title: String, onBack: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(
            onClick = onBack,
            modifier = Modifier
                .size(48.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant)
        ) {
            Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back")
        }
        Spacer(Modifier.width(12.dp))
        Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
    }
}

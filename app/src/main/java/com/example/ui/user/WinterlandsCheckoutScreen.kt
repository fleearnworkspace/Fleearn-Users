package com.example.ui.user

import androidx.activity.compose.BackHandler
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
import androidx.compose.material.icons.outlined.AccountBalance
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.CreditCard
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.domain.model.AutoPayRequestItem
import com.example.domain.model.LocalPaymentBank
import com.example.domain.model.P2pAdItem
import com.example.domain.model.P2pOrderItem
import com.example.ui.theme.LocalFleearnColors
import java.util.Locale

private fun parseHexColorSafe(hex: String, fallback: Color): Color {
    return runCatching {
        val cleaned = hex.trim().removePrefix("#")
        val value = cleaned.toLong(16)
        when (cleaned.length) {
            6 -> Color((0xFF000000L or value).toInt())
            8 -> Color(value.toInt())
            else -> fallback
        }
    }.getOrDefault(fallback)
}

private fun detectCardBrand(number: String): String {
    val digits = number.filter { it.isDigit() }
    return when {
        digits.startsWith("4") -> "VISA"
        digits.startsWith("51") || digits.startsWith("52") || digits.startsWith("53") ||
            digits.startsWith("54") || digits.startsWith("55") || digits.startsWith("2") -> "Mastercard"
        digits.startsWith("34") || digits.startsWith("37") -> "American Express"
        else -> "Card"
    }
}

@Composable
fun WinterlandsCheckoutScreen(
    purposeLabel: String,
    presetAmountBdt: Double? = null,
    localFeeBdt: Double = 5.0,
    banks: List<LocalPaymentBank>,
    isSubmitting: Boolean,
    onBack: () -> Unit,
    onCopyFeedback: (String) -> Unit,
    onVerifyLocalPayment: (trxId: String, baseAmountBdt: Double, purpose: String) -> Unit,
    myPaymentRequests: List<AutoPayRequestItem> = emptyList(),
    onRefreshPaymentRequests: () -> Unit = {},
    onSubmitAutoPayRequest: ((method: String, baseAmountBdt: Double, senderMobile: String, trxId: String, purpose: String) -> Unit)? = null,
    p2pAds: List<P2pAdItem> = emptyList(),
    myP2pOrders: List<P2pOrderItem> = emptyList(),
    isP2pBusy: Boolean = false,
    onRefreshP2p: () -> Unit = {},
    onPlaceP2pOrder: (adId: String, amountFsd: Double, selectedBank: String) -> Unit = { _, _, _ -> },
    onOpenP2pOrder: (String) -> Unit = {}
) {
    val requiresAmountStep = presetAmountBdt == null || presetAmountBdt <= 0.0
    var checkoutStep by remember(presetAmountBdt) { mutableIntStateOf(if (requiresAmountStep) 0 else 1) } // 0=Enter Amount, 1=Summary & Payment
    val handleBack: () -> Unit = {
        if (checkoutStep == 1 && requiresAmountStep) checkoutStep = 0 else onBack()
    }
    BackHandler(onBack = handleBack)
    val clipboard = LocalClipboardManager.current
    val ext = LocalFleearnColors.current
    val accent = MaterialTheme.colorScheme.primary

    var selectedTab by remember { mutableIntStateOf(0) } // 0=Local, 1=International, 2=P2P
    var amountInput by remember(presetAmountBdt) {
        mutableStateOf(presetAmountBdt?.takeIf { it > 0 }?.let { String.format(Locale.US, "%.0f", it) } ?: "")
    }
    var selectedBankId by remember(banks) { mutableStateOf(banks.firstOrNull()?.id ?: "") }
    var senderMobileInput by remember { mutableStateOf("") }
    var trxIdInput by remember { mutableStateOf("") }

    // International card fields — strictly client-side only, NEVER transmitted or saved!
    var cardHolder by remember { mutableStateOf("") }
    var cardNumber by remember { mutableStateOf("") }
    var cardExpiry by remember { mutableStateOf("") }
    var cardCvv by remember { mutableStateOf("") }
    var showCardErrorDialog by remember { mutableStateOf(false) }

    val baseAmount = amountInput.toDoubleOrNull() ?: 0.0
    val totalWithFee = if (baseAmount > 0) baseAmount + localFeeBdt else 0.0
    val selectedBank = banks.firstOrNull { it.id == selectedBankId } ?: banks.firstOrNull()
    val brand = remember(cardNumber) { detectCardBrand(cardNumber) }

    if (showCardErrorDialog) {
        AlertDialog(
            onDismissRequest = { showCardErrorDialog = false },
            title = { Text("Payment Unable to Process", fontWeight = FontWeight.Bold) },
            text = {
                Text("An unexpected error occurred that prevented the payment from being processed. Please select another method.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        showCardErrorDialog = false
                        selectedTab = 0
                    },
                    modifier = Modifier.testTag("intl_card_error_ok_btn")
                ) {
                    Text("Use Local Payment")
                }
            },
            dismissButton = {
                TextButton(onClick = { showCardErrorDialog = false }) { Text("Close") }
            }
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .padding(bottom = 110.dp)
    ) {
        // Header matching reference mockup
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = handleBack,
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                    contentDescription = "Back",
                    tint = MaterialTheme.colorScheme.onSurface
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (checkoutStep == 0) "Enter Deposit Amount" else "Order Summary & Payment",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = purposeLabel,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Spacer(Modifier.height(16.dp))

        if (checkoutStep == 0) {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, ext.glassBorder),
                tonalElevation = 0.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Text(
                        text = "How much would you like to deposit?",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    OutlinedTextField(
                        value = amountInput,
                        onValueChange = { amountInput = it.filter { ch -> ch.isDigit() || ch == '.' } },
                        label = { Text("Deposit Amount (BDT)") },
                        placeholder = { Text("Enter amount (e.g. 500)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("deposit_step1_amount_input")
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf("100", "300", "500", "1000").forEach { preset ->
                            val isChosen = amountInput == preset
                            OutlinedButton(
                                onClick = { amountInput = preset },
                                border = BorderStroke(1.dp, if (isChosen) accent else ext.glassBorder),
                                colors = ButtonDefaults.outlinedButtonColors(
                                    containerColor = if (isChosen) accent.copy(alpha = 0.14f) else Color.Transparent,
                                    contentColor = if (isChosen) accent else MaterialTheme.colorScheme.onSurface
                                ),
                                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 10.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                            ) {
                                Text("৳$preset", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                            }
                        }
                    }
                    if (baseAmount > 0.0) {
                        SummaryRow("Local payment fee", String.format(Locale.US, "৳%.2f", localFeeBdt))
                        SummaryRow("Payable via Local Payment", String.format(Locale.US, "৳%.2f", totalWithFee))
                    }
                    Button(
                        onClick = { checkoutStep = 1 },
                        enabled = baseAmount > 0.0,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("deposit_step1_next_btn")
                    ) {
                        Text("Next", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    }
                    OutlinedButton(
                        onClick = {
                            selectedTab = 2
                            checkoutStep = 1
                        },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("deposit_step1_p2p_btn")
                    ) {
                        Text("Buy via P2P Dollar Sellers", fontWeight = FontWeight.Bold)
                    }
                }
            }
            return@Column
        }

        // Summary Card
        if (selectedTab != 2) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, ext.glassBorder),
            tonalElevation = 0.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("Order summary", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                SummaryRow("Order amount", String.format(Locale.US, "৳%.2f", baseAmount))
                SummaryRow(
                    "Local payment fee",
                    if (selectedTab == 0) String.format(Locale.US, "৳%.2f", localFeeBdt) else "৳0.00"
                )
                HorizontalDivider(color = ext.glassBorder)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Total:", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = String.format(Locale.US, "৳%.2f", if (selectedTab == 0) totalWithFee else baseAmount),
                        fontWeight = FontWeight.ExtraBold,
                        style = MaterialTheme.typography.titleMedium,
                        color = accent
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Outlined.Schedule, contentDescription = null, modifier = Modifier.size(14.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.width(4.dp))
                    Text(
                        "Estimated verification: Instant via TrxID",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        Spacer(Modifier.height(16.dp))
        }

        // 3 Tabs: Local Payment | International | P2P
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant)
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            listOf("Local Payment", "International", "P2P").forEachIndexed { idx, label ->
                val active = selectedTab == idx
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = if (active) accent else Color.Transparent,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { selectedTab = idx }
                        .testTag("payment_tab_$idx")
                ) {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 6.dp)) {
                        Text(
                            text = label,
                            color = if (active) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(16.dp))

        when (selectedTab) {
            0 -> {
                if (presetAmountBdt == null || presetAmountBdt <= 0.0) {
                    OutlinedTextField(
                        value = amountInput,
                        onValueChange = { amountInput = it.filter { ch -> ch.isDigit() || ch == '.' } },
                        label = { Text("Deposit Amount (BDT)") },
                        placeholder = { Text("Enter amount (e.g. 500)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("local_pay_amount_input")
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf("100", "300", "500", "1000").forEach { preset ->
                            OutlinedButton(
                                onClick = { amountInput = preset },
                                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 8.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 44.dp)
                            ) {
                                Text("৳$preset", fontSize = 12.sp, maxLines = 1)
                            }
                        }
                    }
                    Spacer(Modifier.height(14.dp))
                }

                Text("Payment methods", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(8.dp))

                if (banks.isEmpty()) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "No local payment banks are currently active. Please contact Support.",
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        banks.forEach { bank ->
                            val isSelected = selectedBank?.id == bank.id
                            val cardTint = parseHexColorSafe(bank.cardColorHex, accent)
                            Surface(
                                shape = RoundedCornerShape(18.dp),
                                color = if (isSelected) cardTint else MaterialTheme.colorScheme.surface,
                                border = BorderStroke(
                                    width = if (isSelected) 2.dp else 1.dp,
                                    color = if (isSelected) cardTint else ext.glassBorder
                                ),
                                shadowElevation = if (isSelected) 6.dp else 1.dp,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(18.dp))
                                    .clickable { selectedBankId = bank.id }
                                    .testTag("local_bank_card_${bank.id}")
                            ) {
                                Row(
                                    modifier = Modifier.padding(16.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    if (!bank.logoUrl.isNullOrBlank()) {
                                        AsyncImage(
                                            model = bank.logoUrl,
                                            contentDescription = bank.name,
                                            modifier = Modifier
                                                .size(44.dp)
                                                .clip(RoundedCornerShape(10.dp))
                                                .background(Color.White)
                                        )
                                    } else {
                                        Box(
                                            modifier = Modifier
                                                .size(44.dp)
                                                .clip(CircleShape)
                                                .background(if (isSelected) Color.White.copy(alpha = 0.22f) else cardTint.copy(alpha = 0.14f)),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                Icons.Outlined.AccountBalance,
                                                contentDescription = bank.name,
                                                tint = if (isSelected) Color.White else cardTint
                                            )
                                        }
                                    }
                                    Spacer(Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = bank.name,
                                            fontWeight = FontWeight.Bold,
                                            color = if (isSelected) Color.White else MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = bank.accountNumber,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = if (isSelected) Color.White.copy(alpha = 0.9f) else MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    RadioButton(
                                        selected = isSelected,
                                        onClick = { selectedBankId = bank.id },
                                        colors = RadioButtonDefaults.colors(
                                            selectedColor = Color.White,
                                            unselectedColor = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    )
                                }
                            }
                        }
                    }
                }

                if (selectedBank != null) {
                    val btnTint = parseHexColorSafe(selectedBank.buttonColorHex, accent)
                    Spacer(Modifier.height(14.dp))
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, ext.glassBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = "Send ${String.format(Locale.US, "৳%.2f", totalWithFee)} to ${selectedBank.name}",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = selectedBank.instructions,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(MaterialTheme.colorScheme.surfaceVariant)
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = selectedBank.accountNumber,
                                    fontWeight = FontWeight.Bold,
                                    style = MaterialTheme.typography.titleMedium
                                )
                                IconButton(
                                    onClick = {
                                        clipboard.setText(AnnotatedString(selectedBank.accountNumber))
                                        onCopyFeedback("Account number copied")
                                    },
                                    modifier = Modifier.size(48.dp)
                                ) {
                                    Icon(Icons.Outlined.ContentCopy, contentDescription = "Copy Account Number", tint = btnTint)
                                }
                            }
                            val isAutoPaySupported = onSubmitAutoPayRequest != null &&
                                selectedBank.providerKey.uppercase(Locale.US) in setOf("BKASH", "NAGAD", "UPAY", "ROCKET")
                            if (isAutoPaySupported) {
                                OutlinedTextField(
                                    value = senderMobileInput,
                                    onValueChange = { senderMobileInput = it.filter { ch -> ch.isDigit() || ch == '+' }.take(15) },
                                    label = { Text("Your Sender Mobile Number") },
                                    placeholder = { Text("e.g. 01712345678") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                                    singleLine = true,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("local_pay_sender_mobile_input")
                                )
                            }
                            OutlinedTextField(
                                value = trxIdInput,
                                onValueChange = { trxIdInput = it.uppercase(Locale.US) },
                                label = { Text("Transaction ID (TrxID / TxnID)") },
                                placeholder = { Text("e.g. 9KD7A1B2C3") },
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("local_pay_trx_input")
                            )
                            Spacer(Modifier.height(4.dp))
                            Button(
                                onClick = {
                                    if (isAutoPaySupported) {
                                        onSubmitAutoPayRequest?.invoke(
                                            selectedBank.providerKey.uppercase(Locale.US),
                                            baseAmount,
                                            senderMobileInput.trim(),
                                            trxIdInput.trim(),
                                            purposeLabel
                                        )
                                        trxIdInput = ""
                                    } else {
                                        onVerifyLocalPayment(trxIdInput.trim(), baseAmount, purposeLabel)
                                    }
                                },
                                enabled = !isSubmitting && baseAmount > 0 && trxIdInput.isNotBlank() &&
                                    (!isAutoPaySupported || senderMobileInput.filter(Char::isDigit).length >= 10),
                                colors = ButtonDefaults.buttonColors(containerColor = btnTint, contentColor = Color.White),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(52.dp)
                                    .testTag("local_pay_verify_btn")
                            ) {
                                if (isSubmitting) {
                                    CircularProgressIndicator(modifier = Modifier.size(20.dp), color = Color.White, strokeWidth = 2.dp)
                                } else {
                                    Text(
                                        text = if (isAutoPaySupported) {
                                            "Submit & Auto-Verify ${String.format(Locale.US, "৳%.2f", totalWithFee)}"
                                        } else {
                                            "Verify & Pay ${String.format(Locale.US, "৳%.2f", totalWithFee)}"
                                        },
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                            if (isAutoPaySupported) {
                                Text(
                                    text = "Your request is saved as PENDING and automatically verified once the official ${selectedBank.name} payment SMS is received.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                if (onSubmitAutoPayRequest != null) {
                    Spacer(Modifier.height(8.dp))
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, ext.glassBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "My Payment Requests (${myPaymentRequests.size})",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                TextButton(
                                    onClick = onRefreshPaymentRequests,
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("local_pay_refresh_requests_btn")
                                ) {
                                    Text("Refresh")
                                }
                            }
                            if (myPaymentRequests.isEmpty()) {
                                Text(
                                    text = "No submitted payment requests yet.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            } else {
                                myPaymentRequests.take(10).forEach { req ->
                                    val badgeColor = when (req.status.uppercase(Locale.US)) {
                                        "VERIFIED" -> ext.profitGreen
                                        "REJECTED" -> MaterialTheme.colorScheme.error
                                        else -> Color(0xFFF59E0B)
                                    }
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                                            .padding(horizontal = 12.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "${req.method} • ${req.trxId}",
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.Bold
                                            )
                                            Text(
                                                text = "৳${String.format(Locale.US, "%.2f", req.amountBdt)}" +
                                                    (if (req.senderMobile.isNotBlank()) " • From ${req.senderMobile}" else "") +
                                                    " • ${req.createdAtIso}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        Spacer(Modifier.width(8.dp))
                                        Surface(
                                            shape = RoundedCornerShape(8.dp),
                                            color = badgeColor.copy(alpha = 0.16f)
                                        ) {
                                            Text(
                                                text = req.status.uppercase(Locale.US),
                                                color = badgeColor,
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            1 -> {
                // International Card Tab — zero storage / zero transmission
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, ext.glassBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Outlined.CreditCard, contentDescription = null, tint = accent)
                                Spacer(Modifier.width(8.dp))
                                Text("Credit / Debit Card", fontWeight = FontWeight.Bold)
                            }
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = accent.copy(alpha = 0.12f)
                            ) {
                                Text(
                                    text = brand,
                                    color = accent,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }
                        OutlinedTextField(
                            value = cardHolder,
                            onValueChange = { cardHolder = it },
                            label = { Text("Cardholder Name") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = cardNumber,
                            onValueChange = { cardNumber = it.filter { ch -> ch.isDigit() }.take(16) },
                            label = { Text("Card Number") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedTextField(
                                value = cardExpiry,
                                onValueChange = { cardExpiry = it.take(5) },
                                label = { Text("MM/YY") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = cardCvv,
                                onValueChange = { cardCvv = it.filter { ch -> ch.isDigit() }.take(4) },
                                label = { Text("CVV") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Outlined.Lock, contentDescription = null, modifier = Modifier.size(14.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            Spacer(Modifier.width(6.dp))
                            Text(
                                "Card details are never stored or sent to Fleearn servers.",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Button(
                            onClick = { showCardErrorDialog = true },
                            enabled = cardHolder.isNotBlank() && cardNumber.length >= 13 && cardExpiry.isNotBlank() && cardCvv.length >= 3,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp)
                                .testTag("intl_card_pay_btn")
                        ) {
                            Text("Pay Now", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            else -> {
                P2pMarketplaceTab(
                    ads = p2pAds,
                    myOrders = myP2pOrders,
                    isBusy = isP2pBusy,
                    onRefresh = onRefreshP2p,
                    onPlaceOrder = onPlaceP2pOrder,
                    onOpenOrderChat = onOpenP2pOrder
                )
            }
        }
    }
}

@Composable
private fun SummaryRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
    }
}

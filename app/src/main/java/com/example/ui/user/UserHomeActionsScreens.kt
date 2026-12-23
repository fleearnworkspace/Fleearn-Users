package com.example.ui.user

import android.Manifest
import android.annotation.SuppressLint
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.view.View
import android.view.ViewGroup
import android.webkit.RenderProcessGoneDetail
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.net.toUri
import com.example.core.contacts.DeviceContactsLoader
import com.example.core.contacts.DevicePhoneContact
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.foundation.horizontalScroll
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.example.core.localization.LocalAppCurrency
import com.example.core.localization.LocalFleearnStrings
import com.example.core.localization.formatMoney
import com.example.data.remote.ReferralOverviewResponse
import com.example.data.remote.UserPostedJobsResponse
import com.example.domain.logic.FleearnDomainEngine
import com.example.domain.model.*
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import com.example.core.security.BiometricAuthManager
import com.example.ui.components.DashedEmptyStateCard
import com.example.ui.components.FleearnBackHeader
import com.example.ui.components.FleearnCustomPinKeyboard
import java.util.Locale
import com.example.ui.components.FleearnDarkInputField
import com.example.ui.components.FleearnLuxuryCard
import com.example.ui.components.FleearnPinInputField
import com.example.ui.components.FleearnPrimaryButton
import com.example.ui.components.FleearnTrackedLabel
import com.example.ui.theme.FleearnMagenta
import com.example.ui.theme.FleearnMagentaBright
import com.example.ui.theme.LocalFleearnColors
import com.example.ui.theme.LocalFleearnFontFamily
import com.example.ui.theme.ProfitGreen
import kotlinx.coroutines.delay

@Composable
fun SubScreenScaffold(
    title: String,
    subtitle: String? = null,
    onBack: () -> Unit,
    content: @Composable ColumnScope.() -> Unit
) {
    BackHandler(onBack = onBack)
    Column(
        modifier = Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.navigationBars)
            .imePadding()
    ) {
        FleearnBackHeader(
            title = title,
            subtitle = subtitle,
            onBack = onBack
        )
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp),
            content = content
        )
    }
}

@Composable
fun SendMoneyScreen(
    profile: UserProfile?,
    isLoading: Boolean,
    isBiometricEnabled: Boolean = false,
    onRequestBiometricPin: () -> String? = { null },
    onShowError: (String) -> Unit = {},
    onBack: () -> Unit,
    onSubmitSendMoney: (receiverUid: String, amount: Double, pin: String) -> Unit
) {
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val currency = LocalAppCurrency.current
    val fee = FleearnDomainEngine.SEND_MONEY_FEE_BDT
    var uid by remember { mutableStateOf("") }
    var amountText by remember { mutableStateOf("") }
    var pin by remember { mutableStateOf("") }
    var isPinKeypadActive by remember { mutableStateOf(false) }

    val amountVal = amountText.toDoubleOrNull() ?: 0.0
    val totalDebit = amountVal + fee
    val canSubmit = !isLoading &&
        uid.length == 10 &&
        pin.length == 6 &&
        amountVal > 0.0 &&
        (profile?.balanceBdt ?: 0.0) >= totalDebit
    val canUseBiometric = isBiometricEnabled && BiometricAuthManager.isAvailable(context)

    BackHandler(enabled = isPinKeypadActive) {
        isPinKeypadActive = false
    }

    Box(modifier = Modifier.fillMaxSize()) {
        SubScreenScaffold(
            title = "Send money",
            subtitle = "Balance ${formatMoney(profile?.balanceBdt ?: 0.0, currency)} · fee ${formatMoney(fee, currency)}",
            onBack = {
                if (isPinKeypadActive) isPinKeypadActive = false else onBack()
            }
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(bottom = if (isPinKeypadActive) 290.dp else 32.dp)
            ) {
                FleearnLuxuryCard(
                    cornerRadius = 24.dp,
                    contentPadding = PaddingValues(18.dp),
                    containerColor = MaterialTheme.colorScheme.surface,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    FleearnDarkInputField(
                        value = uid,
                        onValueChange = { if (it.length <= 10) uid = it.filter(Char::isDigit) },
                        placeholder = "Recipient UID",
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        textStyle = MaterialTheme.typography.bodyLarge.copy(
                            fontFamily = LocalFleearnFontFamily.current,
                            letterSpacing = 1.sp
                        ),
                        modifier = Modifier.onFocusChanged { if (it.isFocused) isPinKeypadActive = false },
                        testTag = "send_money_uid_input"
                    )
                    Spacer(Modifier.height(14.dp))
                    FleearnDarkInputField(
                        value = amountText,
                        onValueChange = { amountText = it.filter { c -> c.isDigit() || c == '.' } },
                        placeholder = "Amount in ${currency.code}",
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.onFocusChanged { if (it.isFocused) isPinKeypadActive = false },
                        testTag = "send_money_amount_input"
                    )
                    Spacer(Modifier.height(14.dp))
                    FleearnPinInputField(
                        value = pin,
                        placeholder = "6-digit PIN",
                        isActive = isPinKeypadActive,
                        onActivate = { isPinKeypadActive = true },
                        testTag = "send_money_pin_input"
                    )
                    if (canUseBiometric) {
                        Spacer(Modifier.height(10.dp))
                        OutlinedButton(
                            enabled = !isLoading,
                            onClick = {
                                isPinKeypadActive = false
                                focusManager.clearFocus(force = true)
                                keyboardController?.hide()
                                BiometricAuthManager.authenticate(
                                    context = context,
                                    title = "Biometric PIN Bypass",
                                    subtitle = "Scan fingerprint to confirm Send Money",
                                    onSuccess = {
                                        val unlocked = onRequestBiometricPin()
                                        if (unlocked != null) {
                                            pin = unlocked
                                            if (uid.length == 10 && amountVal > 0.0 && (profile?.balanceBdt ?: 0.0) >= totalDebit) {
                                                onSubmitSendMoney(uid, amountVal, unlocked)
                                            }
                                        }
                                    },
                                    onError = onShowError
                                )
                            },
                            border = BorderStroke(1.dp, FleearnMagenta.copy(alpha = 0.65f)),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("send_money_biometric_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Fingerprint,
                                contentDescription = "Use Fingerprint instead of PIN",
                                tint = FleearnMagentaBright,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "Use Fingerprint instead of PIN",
                                color = FleearnMagentaBright,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                    Spacer(Modifier.height(16.dp))
                    Text(
                        text = "Total debit: ${formatMoney(totalDebit, currency)} (includes the ${formatMoney(fee, currency)} transfer fee).",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(16.dp))
                    FleearnPrimaryButton(
                        text = if (isLoading) "Sending..." else "Send now",
                        enabled = canSubmit,
                        onClick = {
                            isPinKeypadActive = false
                            onSubmitSendMoney(uid, amountVal, pin)
                        },
                        modifier = Modifier.fillMaxWidth(),
                        testTag = "send_money_submit_btn"
                    )
                }
            }
        }

        AnimatedVisibility(
            visible = isPinKeypadActive,
            enter = slideInVertically { it },
            exit = slideOutVertically { it },
            modifier = Modifier.align(Alignment.BottomCenter)
        ) {
            FleearnCustomPinKeyboard(
                onDigit = { digit -> if (pin.length < 6) pin += digit },
                onDelete = { if (pin.isNotEmpty()) pin = pin.dropLast(1) },
                onNext = {
                    isPinKeypadActive = false
                    if (canSubmit) {
                        onSubmitSendMoney(uid, amountVal, pin)
                    }
                }
            )
        }
    }
}

@Composable
fun WithdrawScreen(
    profile: UserProfile?,
    isLoading: Boolean,
    withdrawBanks: WithdrawBankSettings = WithdrawBankSettings(),
    isBiometricEnabled: Boolean = false,
    onRequestBiometricPin: () -> String? = { null },
    onShowError: (String) -> Unit = {},
    onBack: () -> Unit,
    onSubmitWithdraw: (method: String, wallet: String, amount: Double, pin: String, bankDetails: BankDetailsPayload?) -> Unit
) {
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val currency = LocalAppCurrency.current
    val ext = LocalFleearnColors.current
    var method by remember { mutableStateOf("bKash") }
    var wallet by remember { mutableStateOf("") }
    var bankName by remember { mutableStateOf("") }
    var accountHolderName by remember { mutableStateOf("") }
    var accountNumber by remember { mutableStateOf("") }
    var swiftCode by remember { mutableStateOf("") }
    var amountText by remember { mutableStateOf("") }
    var pin by remember { mutableStateOf("") }
    var isPinKeypadActive by remember { mutableStateOf(false) }
    var showManualNoticeDialog by remember { mutableStateOf(false) }

    val amount = amountText.toDoubleOrNull() ?: 0.0
    val charge = FleearnDomainEngine.calculateWithdrawalCharge(amount)
    val totalDeducted = amount + charge
    val plan = profile?.activePlan ?: PlanTier.NONE
    val isPublisher = profile?.role == UserRole.PUBLISHER
    val canWork = isPublisher || FleearnDomainEngine.canPerformWork(profile)
    val canUseBiometric = isBiometricEnabled && BiometricAuthManager.isAvailable(context)
    val isMethodEnabled = when (method) {
        "bKash" -> withdrawBanks.bkashEnabled
        "Nagad" -> withdrawBanks.nagadEnabled
        "Upay" -> withdrawBanks.upayEnabled
        "Redotpay" -> withdrawBanks.redotpayEnabled
        "Binance" -> withdrawBanks.binanceEnabled
        "Wise" -> withdrawBanks.wiseEnabled
        "Payoneer" -> withdrawBanks.payoneerEnabled
        "VISA Card" -> withdrawBanks.visaCardEnabled
        "Swift" -> withdrawBanks.swiftEnabled
        else -> true
    }
    val validationErr = if (amount > 0.0) {
        FleearnDomainEngine.validateWithdrawal(
            amountBdt = amount,
            plan = plan,
            monthlyWithdrawsUsed = profile?.monthlyWithdrawalsUsed ?: 0,
            balanceBdt = profile?.balanceBdt ?: 0.0,
            planExpired = profile?.planExpired == true,
            role = profile?.role ?: UserRole.USER
        )
    } else null

    val isDestinationValid = when (method) {
        "bKash", "Nagad", "Upay" -> wallet.length >= 10
        "Redotpay", "Binance", "Wise", "Payoneer" -> wallet.trim().isNotBlank()
        "VISA Card" -> wallet.filter(Char::isDigit).length >= 12 && accountHolderName.trim().isNotBlank()
        "Swift" -> bankName.trim().isNotBlank() &&
            accountHolderName.trim().isNotBlank() &&
            accountNumber.trim().isNotBlank() &&
            swiftCode.trim().isNotBlank()
        else -> false
    }

    val canSubmitWithdraw = !isLoading && canWork && isMethodEnabled && isDestinationValid && pin.length == 6 && amount > 0 && validationErr == null

    BackHandler(enabled = isPinKeypadActive) {
        isPinKeypadActive = false
    }

    Box(modifier = Modifier.fillMaxSize()) {
        SubScreenScaffold(
            title = "Withdraw",
            subtitle = "Balance ${formatMoney(profile?.balanceBdt ?: 0.0, currency)}",
            onBack = {
                if (isPinKeypadActive) isPinKeypadActive = false else onBack()
            }
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(bottom = if (isPinKeypadActive) 290.dp else 32.dp)
            ) {
                if (!canWork) {
                    PlanRequiredGateBanner(planExpired = profile?.planExpired == true)
                    Spacer(Modifier.height(12.dp))
                }

                FleearnLuxuryCard(
                    cornerRadius = 22.dp,
                    containerColor = MaterialTheme.colorScheme.surface,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    if (isPublisher) {
                        Text("Account: Publisher", fontWeight = FontWeight.Bold, color = FleearnMagentaBright)
                        Spacer(Modifier.height(4.dp))
                        Text("Range: 1000 - 100000 ${currency.code}", color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(
                            "Monthly limit: ${profile?.monthlyWithdrawalsUsed ?: 0}/2 used",
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        Text("Plan: ${plan.displayName}", fontWeight = FontWeight.Bold, color = FleearnMagentaBright)
                        Spacer(Modifier.height(4.dp))
                        Text("Range: ${plan.minWithdrawBdt.toInt()} - ${plan.maxWithdrawBdt.toInt()} ${currency.code}", color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(
                            "Monthly limit: ${plan.monthlyWithdrawLimit?.let { "${profile?.monthlyWithdrawalsUsed ?: 0}/$it used" } ?: "Unlimited"}",
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Spacer(Modifier.height(14.dp))

                FleearnLuxuryCard(
                    cornerRadius = 24.dp,
                    contentPadding = PaddingValues(18.dp),
                    containerColor = MaterialTheme.colorScheme.surface,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    FleearnTrackedLabel("WALLET / BANK METHOD")
                    val methods = listOf("bKash", "Nagad", "Upay", "Redotpay", "Binance", "Wise", "Payoneer", "VISA Card", "Swift")
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        methods.chunked(3).forEach { rowMethods ->
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                rowMethods.forEach { m ->
                                    val selected = method == m
                                    val enabledForBank = when (m) {
                                        "bKash" -> withdrawBanks.bkashEnabled
                                        "Nagad" -> withdrawBanks.nagadEnabled
                                        "Upay" -> withdrawBanks.upayEnabled
                                        "Redotpay" -> withdrawBanks.redotpayEnabled
                                        "Binance" -> withdrawBanks.binanceEnabled
                                        "Wise" -> withdrawBanks.wiseEnabled
                                        "Payoneer" -> withdrawBanks.payoneerEnabled
                                        "VISA Card" -> withdrawBanks.visaCardEnabled
                                        else -> withdrawBanks.swiftEnabled
                                    }
                                    Surface(
                                        shape = RoundedCornerShape(14.dp),
                                        color = if (selected) ext.softAccentBg else if (ext.isDark) Color(0xFF191115) else MaterialTheme.colorScheme.surface,
                                        tonalElevation = 0.dp,
                                        border = BorderStroke(1.dp, if (selected) FleearnMagenta else ext.glassBorder),
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(14.dp))
                                            .clickable {
                                                method = m
                                                wallet = ""
                                            }
                                            .testTag("withdraw_method_$m")
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .heightIn(min = 48.dp)
                                                .padding(vertical = 10.dp, horizontal = 6.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = if (enabledForBank) m else "$m (Off)",
                                                color = if (!enabledForBank) MaterialTheme.colorScheme.error
                                                else if (selected) FleearnMagentaBright
                                                else MaterialTheme.colorScheme.onSurface,
                                                fontSize = 12.sp,
                                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                                repeat((3 - rowMethods.size).coerceAtLeast(0)) {
                                    Spacer(modifier = Modifier.weight(1f))
                                }
                            }
                        }
                    }

                    if (!isMethodEnabled) {
                        Spacer(Modifier.height(10.dp))
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.error.copy(alpha = 0.14f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = LocalFleearnStrings.current.withdrawBankClosed,
                                color = MaterialTheme.colorScheme.error,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }

                    Spacer(Modifier.height(14.dp))
                    when (method) {
                        "bKash", "Nagad", "Upay" -> {
                            FleearnTrackedLabel("$method WALLET NUMBER")
                            FleearnDarkInputField(
                                value = wallet,
                                onValueChange = { wallet = it.filter(Char::isDigit) },
                                placeholder = "01XXXXXXXXX",
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                                modifier = Modifier.onFocusChanged { if (it.isFocused) isPinKeypadActive = false },
                                testTag = "withdraw_wallet_input"
                            )
                        }
                        "Redotpay", "Binance", "Wise", "Payoneer" -> {
                            FleearnTrackedLabel("${method.uppercase()} ID / EMAIL")
                            FleearnDarkInputField(
                                value = wallet,
                                onValueChange = { wallet = it },
                                placeholder = "Enter $method ID or Email",
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                                modifier = Modifier.onFocusChanged { if (it.isFocused) isPinKeypadActive = false },
                                testTag = "withdraw_wallet_input"
                            )
                        }
                        "VISA Card" -> {
                            FleearnTrackedLabel("VISA CARD HOLDER & NUMBER")
                            FleearnDarkInputField(
                                value = accountHolderName,
                                onValueChange = { accountHolderName = it },
                                placeholder = "Card Holder Name",
                                modifier = Modifier.onFocusChanged { if (it.isFocused) isPinKeypadActive = false },
                                testTag = "withdraw_visa_holder_input"
                            )
                            Spacer(Modifier.height(10.dp))
                            FleearnDarkInputField(
                                value = wallet,
                                onValueChange = { wallet = it.filter(Char::isDigit).take(16) },
                                placeholder = "Card Number (16 digits)",
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier.onFocusChanged { if (it.isFocused) isPinKeypadActive = false },
                                testTag = "withdraw_wallet_input"
                            )
                        }
                        "Swift" -> {
                            FleearnTrackedLabel("SWIFT BANK DETAILS")
                            FleearnDarkInputField(
                                value = bankName,
                                onValueChange = { bankName = it },
                                placeholder = "Bank Name",
                                modifier = Modifier.onFocusChanged { if (it.isFocused) isPinKeypadActive = false },
                                testTag = "withdraw_swift_bank_input"
                            )
                            Spacer(Modifier.height(10.dp))
                            FleearnDarkInputField(
                                value = accountHolderName,
                                onValueChange = { accountHolderName = it },
                                placeholder = "Account Holder Name",
                                modifier = Modifier.onFocusChanged { if (it.isFocused) isPinKeypadActive = false },
                                testTag = "withdraw_swift_holder_input"
                            )
                            Spacer(Modifier.height(10.dp))
                            FleearnDarkInputField(
                                value = accountNumber,
                                onValueChange = { accountNumber = it },
                                placeholder = "Account Number / IBAN",
                                modifier = Modifier.onFocusChanged { if (it.isFocused) isPinKeypadActive = false },
                                testTag = "withdraw_swift_account_input"
                            )
                            Spacer(Modifier.height(10.dp))
                            FleearnDarkInputField(
                                value = swiftCode,
                                onValueChange = { swiftCode = it.uppercase() },
                                placeholder = "SWIFT / BIC Code",
                                modifier = Modifier.onFocusChanged { if (it.isFocused) isPinKeypadActive = false },
                                testTag = "withdraw_swift_code_input"
                            )
                        }
                    }

                    Spacer(Modifier.height(14.dp))
                    FleearnTrackedLabel("WITHDRAW AMOUNT (${currency.code})")
                    FleearnDarkInputField(
                        value = amountText,
                        onValueChange = { amountText = it.filter { c -> c.isDigit() || c == '.' } },
                        placeholder = "Enter amount",
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.onFocusChanged { if (it.isFocused) isPinKeypadActive = false },
                        testTag = "withdraw_amount_input"
                    )

                    Spacer(Modifier.height(14.dp))
                    FleearnTrackedLabel("6-DIGIT PIN")
                    FleearnPinInputField(
                        value = pin,
                        placeholder = "6-digit PIN",
                        isActive = isPinKeypadActive,
                        onActivate = { isPinKeypadActive = true },
                        testTag = "withdraw_pin_input"
                    )

                    if (canUseBiometric) {
                        Spacer(Modifier.height(10.dp))
                        OutlinedButton(
                            enabled = !isLoading,
                            onClick = {
                                isPinKeypadActive = false
                                focusManager.clearFocus(force = true)
                                keyboardController?.hide()
                                BiometricAuthManager.authenticate(
                                    context = context,
                                    title = "Biometric PIN Bypass",
                                    subtitle = "Scan fingerprint to confirm withdrawal",
                                    onSuccess = {
                                        val unlocked = onRequestBiometricPin()
                                        if (unlocked != null) {
                                            pin = unlocked
                                            if (canWork && isMethodEnabled && isDestinationValid && amount > 0 && validationErr == null) {
                                                showManualNoticeDialog = true
                                            }
                                        }
                                    },
                                    onError = onShowError
                                )
                            },
                            border = BorderStroke(1.dp, FleearnMagenta.copy(alpha = 0.65f)),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("withdraw_biometric_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Fingerprint,
                                contentDescription = "Use Fingerprint instead of PIN",
                                tint = FleearnMagentaBright,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "Use Fingerprint instead of PIN",
                                color = FleearnMagentaBright,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    if (amount > 0) {
                        Spacer(Modifier.height(14.dp))
                        Text(
                            text = "Withdraw charge: ${formatMoney(charge, currency)} · Total deduction: ${formatMoney(totalDeducted, currency)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    validationErr?.let {
                        Spacer(Modifier.height(8.dp))
                        Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                    }

                    Spacer(Modifier.height(16.dp))
                    FleearnPrimaryButton(
                        text = if (isLoading) "Submitting..." else "Confirm withdraw",
                        enabled = canSubmitWithdraw,
                        onClick = {
                            isPinKeypadActive = false
                            showManualNoticeDialog = true
                        },
                        modifier = Modifier.fillMaxWidth(),
                        testTag = "withdraw_confirm_btn"
                    )
                }
            }
        }

        AnimatedVisibility(
            visible = isPinKeypadActive,
            enter = slideInVertically { it },
            exit = slideOutVertically { it },
            modifier = Modifier.align(Alignment.BottomCenter)
        ) {
            FleearnCustomPinKeyboard(
                onDigit = { digit -> if (pin.length < 6) pin += digit },
                onDelete = { if (pin.isNotEmpty()) pin = pin.dropLast(1) },
                onNext = {
                    isPinKeypadActive = false
                    if (canSubmitWithdraw) {
                        showManualNoticeDialog = true
                    }
                }
            )
        }
    }

    if (showManualNoticeDialog) {
        ManualProcessingNoticeDialog(
            title = "Manual Withdrawal Processing",
            message = "Withdrawals are processed manually by our finance team. Please allow 1 to 36 hours for completion.",
            onConfirm = {
                showManualNoticeDialog = false
                val payload = if (method == "Swift") {
                    BankDetailsPayload(
                        bankName = bankName.trim(),
                        accountHolderName = accountHolderName.trim(),
                        accountNumber = accountNumber.trim(),
                        swiftCode = swiftCode.trim()
                    )
                } else null
                val destWallet = if (method == "Swift") accountNumber.trim() else wallet.trim()
                onSubmitWithdraw(method, destWallet, amount, pin, payload)
            },
            onDismiss = { showManualNoticeDialog = false }
        )
    }
}

@Composable
fun TargetAndBonusScreen(
    progress: TargetProgress,
    streakCount: Int = 0,
    onBack: () -> Unit,
    onClaim: (String) -> Unit,
    onClaimStreak: () -> Unit = {}
) {
    SubScreenScaffold(
        title = "Target & bonus",
        subtitle = "Verified referral milestones & 1000-day streak",
        onBack = onBack
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(bottom = 118.dp)
        ) {
            FleearnLuxuryCard(modifier = Modifier.fillMaxWidth()) {
                Text(
                    "Daily Streak Check-In ($streakCount / 1000 days)",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    "Check in daily toward the 1,000-day loyalty reward",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(10.dp))
                LinearProgressIndicator(
                    progress = { (streakCount.toFloat() / 1000f).coerceIn(0f, 1f) },
                    color = FleearnMagenta,
                    trackColor = LocalFleearnColors.current.softAccentBg,
                    modifier = Modifier.fillMaxWidth().height(6.dp).clip(CircleShape)
                )
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("$streakCount / 1000", fontWeight = FontWeight.SemiBold)
                    FleearnPrimaryButton(
                        text = if (streakCount >= 1000) "Completed" else "Check In",
                        enabled = streakCount < 1000,
                        onClick = onClaimStreak
                    )
                }
            }
            TargetCard(
                title = "Daily Target (4 Verified Referrals)",
                subtitle = "Reward: 50 BDT · Daily active plan referrals",
                current = progress.dailyRefs,
                target = progress.dailyTarget.takeIf { it > 0 } ?: 4,
                claimed = progress.dailyClaimed,
                onClaim = { onClaim("DAILY") }
            )
            TargetCard(
                title = "Weekly Target (15 Verified Referrals)",
                subtitle = "Reward: 100 BDT · Weekly verified referrals",
                current = progress.weeklyRefs,
                target = progress.weeklyTarget.takeIf { it > 0 } ?: 15,
                claimed = progress.weeklyClaimed,
                onClaim = { onClaim("WEEKLY") }
            )
            TargetCard(
                title = "Monthly Target (30 Verified Referrals)",
                subtitle = "Reward: 150 BDT · Full calendar month (1st – end of month)",
                current = progress.monthlyRefs,
                target = progress.monthlyTarget.takeIf { it > 0 } ?: 30,
                claimed = progress.monthlyClaimed,
                onClaim = { onClaim("MONTHLY") }
            )
            TargetCard(
                title = "Yearly Target (150 Verified Referrals)",
                subtitle = "Reward: 300 BDT · Calendar year (Jan 1 – Dec 31)",
                current = progress.yearlyRefs,
                target = progress.yearlyTarget.takeIf { it > 0 } ?: 150,
                claimed = progress.yearlyClaimed,
                onClaim = { onClaim("YEARLY") }
            )
        }
    }
}

@Composable
private fun TargetCard(
    title: String,
    subtitle: String,
    current: Int,
    target: Int,
    claimed: Boolean,
    onClaim: () -> Unit
) {
    val pct = (current.toFloat() / target.coerceAtLeast(1)).coerceIn(0f, 1f)
    FleearnLuxuryCard(modifier = Modifier.fillMaxWidth()) {
        Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(4.dp))
        Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(10.dp))
        LinearProgressIndicator(
            progress = { pct },
            color = FleearnMagenta,
            trackColor = LocalFleearnColors.current.softAccentBg,
            modifier = Modifier.fillMaxWidth().height(6.dp).clip(CircleShape)
        )
        Spacer(Modifier.height(10.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("$current / $target", fontWeight = FontWeight.SemiBold)
            FleearnPrimaryButton(
                text = if (claimed) "Claimed" else "Claim",
                enabled = !claimed && current >= target,
                onClick = onClaim
            )
        }
    }
}

@Composable
private fun PlanRequiredGateBanner(planExpired: Boolean) {
    FleearnLuxuryCard(
        borderColor = MaterialTheme.colorScheme.error,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Icon(Icons.Outlined.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.error)
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (planExpired) "Membership Plan Expired" else "No Active Membership Plan",
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.error
                )
                Text(
                    text = "Activate or renew a membership plan (Basic / Standard / Premium) in Settings -> Plan to unlock tasks and earnings.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun ManualProcessingNoticeDialog(
    title: String,
    message: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    val strings = LocalFleearnStrings.current
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title, fontWeight = FontWeight.Bold) },
        text = { Text(message, style = MaterialTheme.typography.bodyMedium) },
        confirmButton = {
            FleearnPrimaryButton(text = strings.submitText, onClick = onConfirm)
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(strings.cancelText) }
        }
    )
}

@Composable
fun ReferralScreen(
    myUid: String,
    referralData: ReferralOverviewResponse?,
    onRefresh: () -> Unit,
    onBack: () -> Unit
) {
    LaunchedEffect(Unit) { onRefresh() }
    val ext = LocalFleearnColors.current
    var tab by remember { mutableIntStateOf(0) } // 0 = Upline, 1 = Downline
    val clipboard = LocalClipboardManager.current

    SubScreenScaffold(
        title = "Referral",
        subtitle = "5-generation plan commission network",
        onBack = onBack
    ) {
        FleearnLuxuryCard(modifier = Modifier.fillMaxWidth()) {
            FleearnTrackedLabel("YOUR REFERRAL CODE (UID)")
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                Text(myUid, fontFamily = LocalFleearnFontFamily.current, style = MaterialTheme.typography.headlineMedium, color = FleearnMagentaBright)
                FleearnPrimaryButton("Copy", icon = Icons.Filled.ContentCopy, onClick = { clipboard.setText(AnnotatedString(myUid)) })
            }
            Spacer(Modifier.height(8.dp))
            Text(
                "Basic: 80/30/20/10/5 · Standard: 120/50/30/20/10 · Premium: 200/100/50/30/15 BDT (Gen 1–5)",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(Modifier.height(12.dp))
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surfaceVariant,
            tonalElevation = 0.dp,
            border = BorderStroke(1.dp, ext.glassBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(modifier = Modifier.fillMaxWidth().padding(4.dp)) {
                listOf("Upline", "Downline").forEachIndexed { idx, label ->
                    val selected = tab == idx
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = if (selected) ext.segmentedActivePill else Color.Transparent,
                        tonalElevation = 0.dp,
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(20.dp))
                            .clickable { tab = idx }
                    ) {
                        Box(modifier = Modifier.padding(vertical = 10.dp), contentAlignment = Alignment.Center) {
                            Text(
                                label,
                                style = MaterialTheme.typography.labelLarge,
                                color = if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold
                            )
                        }
                    }
                }
            }
        }
        val list = if (tab == 0) referralData?.uplineChain.orEmpty() else referralData?.downlineMembers.orEmpty()
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(top = 12.dp, bottom = 118.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (list.isEmpty()) {
                item {
                    DashedEmptyStateCard(
                        icon = Icons.Outlined.GroupAdd,
                        title = "No referral records yet."
                    )
                }
            }
            items(list) { member ->
                FleearnLuxuryCard(modifier = Modifier.fillMaxWidth()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        AsyncImage(
                            model = member.photoUrl,
                            contentDescription = member.name,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.size(44.dp).clip(CircleShape)
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(member.name, fontWeight = FontWeight.Bold)
                            Text("UID: ${member.uid} · Gen ${member.generation}", fontFamily = LocalFleearnFontFamily.current, style = MaterialTheme.typography.bodyMedium)
                        }
                        AssistChip(
                            onClick = {},
                            label = { Text(if (member.isPlanActive) "Verified" else "Unverified") }
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun NoticeScreen(
    notices: List<NoticeItem>,
    onRefresh: () -> Unit,
    onOpenUrl: (String) -> Unit,
    onBack: () -> Unit
) {
    LaunchedEffect(Unit) { onRefresh() }
    SubScreenScaffold(
        title = "Notice board",
        subtitle = "Official announcements from Fleearn",
        onBack = onBack
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(top = 6.dp, bottom = 118.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (notices.isEmpty()) {
                item {
                    DashedEmptyStateCard(
                        icon = Icons.Outlined.Campaign,
                        title = "No notices published yet."
                    )
                }
            }
            items(notices) { item ->
                FleearnLuxuryCard(modifier = Modifier.fillMaxWidth()) {
                    Text(item.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(4.dp))
                    Text(item.bodyText, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    item.attachmentUrl?.let { url ->
                        Spacer(Modifier.height(8.dp))
                        if (item.attachmentType == "IMAGE") {
                            AsyncImage(model = url, contentDescription = item.title, modifier = Modifier.fillMaxWidth().height(160.dp))
                        } else {
                            FleearnPrimaryButton("Open ${item.attachmentType}", onClick = { onOpenUrl(url) })
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun LeaderboardScreen(
    entries: List<LeaderboardEntry>,
    teams: List<TeamInfo>,
    onLoad: (String?) -> Unit,
    onBack: () -> Unit
) {
    LaunchedEffect(Unit) { onLoad(null) }
    val strings = LocalFleearnStrings.current
    val currency = LocalAppCurrency.current
    val ext = LocalFleearnColors.current
    var selectedTeam by remember { mutableStateOf<String?>(null) }
    val rankedEntries = remember(entries) {
        entries.sortedByDescending { it.balanceBdt }
    }
    val podiumTop3 = remember(rankedEntries) { rankedEntries.take(3) }
    val remainingEntries = remember(rankedEntries) { rankedEntries.drop(3).take(97) }

    SubScreenScaffold(
        title = strings.leaderboardTitle,
        subtitle = "Top 100 members by balance",
        onBack = onBack
    ) {
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilterChip(
                selected = selectedTeam == null,
                onClick = { selectedTeam = null; onLoad(null) },
                label = { Text("Global Top 100") }
            )
            teams.take(4).forEach { team ->
                FilterChip(
                    selected = selectedTeam == team.name,
                    onClick = { selectedTeam = team.name; onLoad(team.name) },
                    label = { Text(team.name) }
                )
            }
        }
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(top = 12.dp, bottom = 118.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (rankedEntries.isEmpty()) {
                item {
                    DashedEmptyStateCard(
                        icon = Icons.Outlined.EmojiEvents,
                        title = "No rankings loaded yet."
                    )
                }
            }

            // Vertical Top-3 Podium Stack (#1 Hero at top -> #2 below #1 -> #3 below #2)
            items(podiumTop3.size) { idx ->
                val e = podiumTop3[idx]
                val rank = idx + 1
                val medalColor = when (rank) {
                    1 -> ext.goldAccent
                    2 -> Color(0xFFC0C9D6)
                    else -> Color(0xFFCD7F32)
                }
                val avatarSize = when (rank) {
                    1 -> 62.dp
                    2 -> 52.dp
                    else -> 48.dp
                }
                val rankTitle = when (rank) {
                    1 -> "CHAMPION · #1"
                    2 -> "RUNNER-UP · #2"
                    else -> "TOP THREE · #3"
                }
                FleearnLuxuryCard(
                    borderColor = medalColor.copy(alpha = if (rank == 1) 0.85f else 0.55f),
                    contentPadding = PaddingValues(if (rank == 1) 18.dp else 14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("leaderboard_podium_rank_$rank")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = medalColor.copy(alpha = 0.18f),
                            border = BorderStroke(1.5.dp, medalColor),
                            modifier = Modifier.size(avatarSize + 6.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                AsyncImage(
                                    model = e.photoUrl,
                                    contentDescription = e.name,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(avatarSize)
                                        .clip(CircleShape)
                                )
                            }
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = if (rank == 1) Icons.Outlined.WorkspacePremium else Icons.Outlined.EmojiEvents,
                                    contentDescription = rankTitle,
                                    tint = medalColor,
                                    modifier = Modifier.size(if (rank == 1) 18.dp else 15.dp)
                                )
                                Text(
                                    text = rankTitle,
                                    color = medalColor,
                                    fontSize = if (rank == 1) 11.5.sp else 10.5.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    letterSpacing = 1.sp
                                )
                            }
                            Spacer(Modifier.height(3.dp))
                            Text(
                                text = e.name,
                                fontWeight = FontWeight.Bold,
                                fontSize = if (rank == 1) 18.sp else 15.5.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = "UID: ${FleearnDomainEngine.maskUidLast4(e.uid)}",
                                    fontFamily = LocalFleearnFontFamily.current,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                if (e.activePlan.isNotBlank() && e.activePlan != "NONE") {
                                    Surface(
                                        shape = RoundedCornerShape(50),
                                        color = ext.softAccentBg
                                    ) {
                                        Text(
                                            text = e.activePlan,
                                            color = FleearnMagentaBright,
                                            fontSize = 9.5.sp,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                            }
                        }
                        Spacer(Modifier.width(8.dp))
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = formatMoney(e.balanceBdt, currency),
                                color = ext.profitGreen,
                                fontFamily = LocalFleearnFontFamily.current,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = if (rank == 1) 16.sp else 14.sp
                            )
                        }
                    }
                }
            }

            if (remainingEntries.isNotEmpty()) {
                item {
                    Spacer(Modifier.height(4.dp))
                    FleearnTrackedLabel("RANKINGS #4 – #${remainingEntries.size + 3}")
                }
            }

            items(remainingEntries.size) { idx ->
                val e = remainingEntries[idx]
                val displayRank = idx + 4
                FleearnLuxuryCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "#$displayRank",
                            fontWeight = FontWeight.Bold,
                            color = FleearnMagentaBright,
                            modifier = Modifier.widthIn(min = 34.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        AsyncImage(
                            model = e.photoUrl,
                            contentDescription = e.name,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                        )
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = e.name,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                                if (e.activePlan.isNotBlank() && e.activePlan != "NONE") {
                                    Spacer(Modifier.width(6.dp))
                                    Surface(
                                        shape = RoundedCornerShape(50),
                                        color = ext.softAccentBg
                                    ) {
                                        Text(
                                            text = e.activePlan,
                                            color = FleearnMagentaBright,
                                            fontSize = 9.5.sp,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                            }
                            Text(
                                text = "UID: ${FleearnDomainEngine.maskUidLast4(e.uid)}",
                                fontFamily = LocalFleearnFontFamily.current,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = formatMoney(e.balanceBdt, currency),
                            color = ext.profitGreen,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun TeamScreen(
    profile: UserProfile?,
    members: List<TeamMemberSafeView>,
    allTeams: List<TeamInfo>,
    isLoading: Boolean,
    onLoadMyTeam: () -> Unit,
    onLoadAllTeams: () -> Unit,
    onCreateTeam: (name: String, description: String, teamLink: String, leaderTelegram: String, admin1Telegram: String, admin2Telegram: String) -> Unit,
    onSwitchTeam: (String) -> Unit,
    onBack: () -> Unit
) {
    LaunchedEffect(Unit) {
        onLoadMyTeam()
        onLoadAllTeams()
    }
    val currency = LocalAppCurrency.current
    val ext = LocalFleearnColors.current
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    var selectedTab by remember { mutableIntStateOf(0) } // 0 = My Team, 1 = Discover
    var teamNameInput by remember { mutableStateOf("") }
    var descriptionInput by remember { mutableStateOf("") }
    var teamLinkInput by remember { mutableStateOf("") }
    var leaderTelegramInput by remember { mutableStateOf("") }
    var admin1TelegramInput by remember { mutableStateOf("") }
    var admin2TelegramInput by remember { mutableStateOf("") }
    var discoverQuery by remember { mutableStateOf("") }
    var pendingSwitchTeam by remember { mutableStateOf<TeamInfo?>(null) }
    var showCreateCard by remember { mutableStateOf(false) }

    val feeAmount = FleearnDomainEngine.TEAM_CREATE_FEE_BDT.toInt()
    val rankedMembers = remember(members) { members.sortedByDescending { it.balanceBdt } }
    val filteredTeams = remember(allTeams, discoverQuery) {
        val q = discoverQuery.trim()
        if (q.isBlank()) allTeams
        else allTeams.filter { it.name.contains(q, ignoreCase = true) }
    }
    val currentTeamName = profile?.teamName?.trim().orEmpty()
    val currentTeamInfo = remember(allTeams, currentTeamName) {
        allTeams.firstOrNull { currentTeamName.isNotBlank() && it.name.equals(currentTeamName, ignoreCase = true) }
    }

    SubScreenScaffold(
        title = "Team hub",
        subtitle = if (currentTeamName.isNotBlank()) "Current team: $currentTeamName" else "Build, join, or switch your team",
        onBack = onBack
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surfaceVariant,
            tonalElevation = 0.dp,
            border = BorderStroke(1.dp, ext.glassBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(modifier = Modifier.fillMaxWidth().padding(4.dp)) {
                val tabItems = listOf("My Team", "Discover (${allTeams.size})")
                tabItems.forEachIndexed { idx, label ->
                    val selected = selectedTab == idx
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = if (selected) ext.segmentedActivePill else Color.Transparent,
                        tonalElevation = 0.dp,
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(20.dp))
                            .testTag(if (idx == 0) "team_tab_my_team" else "team_tab_discover")
                            .clickable {
                                selectedTab = idx
                                if (idx == 1) onLoadAllTeams() else onLoadMyTeam()
                            }
                    ) {
                        Box(modifier = Modifier.padding(vertical = 10.dp), contentAlignment = Alignment.Center) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelLarge,
                                color = if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(12.dp))

        if (selectedTab == 0) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 118.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item {
                    FleearnLuxuryCard(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { showCreateCard = !showCreateCard },
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Create a New Team ($feeAmount BDT Fee)", fontWeight = FontWeight.Bold)
                                Text(
                                    "Teams appear on Sign-Up & Discover with contact info.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Icon(
                                imageVector = if (showCreateCard) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                                contentDescription = "Toggle Create Team"
                            )
                        }
                        if (showCreateCard) {
                            Spacer(Modifier.height(12.dp))
                            FleearnDarkInputField(
                                value = teamNameInput,
                                onValueChange = { teamNameInput = it },
                                placeholder = "Team Name *",
                                testTag = "team_create_name_input"
                            )
                            Spacer(Modifier.height(8.dp))
                            FleearnDarkInputField(
                                value = descriptionInput,
                                onValueChange = { descriptionInput = it },
                                placeholder = "Team Description",
                                singleLine = false,
                                testTag = "team_create_desc_input"
                            )
                            Spacer(Modifier.height(8.dp))
                            FleearnDarkInputField(
                                value = teamLinkInput,
                                onValueChange = { teamLinkInput = it },
                                placeholder = "Team Link (Telegram / Group URL)",
                                testTag = "team_create_link_input"
                            )
                            Spacer(Modifier.height(8.dp))
                            FleearnDarkInputField(
                                value = leaderTelegramInput,
                                onValueChange = { leaderTelegramInput = it },
                                placeholder = "Leader Telegram (@username)",
                                testTag = "team_create_leader_tg_input"
                            )
                            Spacer(Modifier.height(8.dp))
                            FleearnDarkInputField(
                                value = admin1TelegramInput,
                                onValueChange = { admin1TelegramInput = it },
                                placeholder = "Admin 1 Telegram (@username)",
                                testTag = "team_create_admin1_tg_input"
                            )
                            Spacer(Modifier.height(8.dp))
                            FleearnDarkInputField(
                                value = admin2TelegramInput,
                                onValueChange = { admin2TelegramInput = it },
                                placeholder = "Admin 2 Telegram (@username)",
                                testTag = "team_create_admin2_tg_input"
                            )
                            Spacer(Modifier.height(12.dp))
                            FleearnPrimaryButton(
                                text = "Pay $feeAmount BDT & Create Team",
                                enabled = !isLoading && teamNameInput.isNotBlank() && (profile?.activePlan?.canCreateTeam == true) && (profile.balanceBdt >= FleearnDomainEngine.TEAM_CREATE_FEE_BDT),
                                onClick = {
                                    onCreateTeam(
                                        teamNameInput.trim(),
                                        descriptionInput.trim(),
                                        teamLinkInput.trim(),
                                        leaderTelegramInput.trim(),
                                        admin1TelegramInput.trim(),
                                        admin2TelegramInput.trim()
                                    )
                                    teamNameInput = ""
                                    descriptionInput = ""
                                    teamLinkInput = ""
                                    leaderTelegramInput = ""
                                    admin1TelegramInput = ""
                                    admin2TelegramInput = ""
                                    showCreateCard = false
                                },
                                modifier = Modifier.fillMaxWidth(),
                                testTag = "team_create_submit_btn"
                            )
                            if (profile?.activePlan?.canCreateTeam != true) {
                                Spacer(Modifier.height(6.dp))
                                Text("Requires active Standard or Premium plan.", color = ext.warningAmber, style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }

                currentTeamInfo?.let { team ->
                    item {
                        TeamDetailsInfoCard(
                            team = team,
                            onOpenLink = { url ->
                                val normalized = if (url.startsWith("http", ignoreCase = true)) url else "https://$url"
                                runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, normalized.toUri())) }
                            },
                            onCopyHandle = { handle -> clipboard.setText(AnnotatedString(handle)) }
                        )
                    }
                }

                item {
                    Text("Team Leaderboard (${rankedMembers.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                }

                if (rankedMembers.isEmpty()) {
                    item {
                        DashedEmptyStateCard(
                            icon = Icons.Outlined.Group,
                            title = if (currentTeamName.isBlank()) "You haven't joined a team yet. Check Discover!" else "No team members found."
                        )
                    }
                }
                items(rankedMembers.size) { idx ->
                    val m = rankedMembers[idx]
                    FleearnLuxuryCard(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "#${idx + 1}",
                                fontWeight = FontWeight.Bold,
                                color = FleearnMagentaBright,
                                modifier = Modifier.widthIn(min = 32.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            AsyncImage(
                                model = m.photoUrl,
                                contentDescription = m.name,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                            )
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(m.name, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(
                                    text = "UID: ${FleearnDomainEngine.maskUidLast4(m.uid)} · Plan: ${m.activePlan}",
                                    fontFamily = LocalFleearnFontFamily.current,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = formatMoney(m.balanceBdt, currency),
                                color = ext.profitGreen,
                                fontWeight = FontWeight.ExtraBold
                            )
                        }
                    }
                }
            }
        } else {
            FleearnDarkInputField(
                value = discoverQuery,
                onValueChange = { discoverQuery = it },
                placeholder = "Search teams by name...",
                testTag = "team_discover_search_input"
            )
            Spacer(Modifier.height(10.dp))
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(top = 4.dp, bottom = 118.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (filteredTeams.isEmpty()) {
                    item {
                        DashedEmptyStateCard(
                            icon = Icons.Outlined.Explore,
                            title = if (discoverQuery.isBlank()) "No teams available yet." else "No teams match \"$discoverQuery\"."
                        )
                    }
                }
                items(filteredTeams, key = { it.id.ifBlank { it.name } }) { team ->
                    val isCurrent = currentTeamName.isNotBlank() && currentTeamName.equals(team.name, ignoreCase = true)
                    FleearnLuxuryCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("discover_team_card_${team.name}")
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = team.name,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f, fill = false)
                                    )
                                    if (isCurrent) {
                                        Spacer(Modifier.width(8.dp))
                                        Surface(
                                            shape = RoundedCornerShape(50),
                                            color = ProfitGreen.copy(alpha = 0.16f)
                                        ) {
                                            Text(
                                                text = "Current",
                                                color = ProfitGreen,
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                }
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = "${team.memberCount} members • Leader: ${FleearnDomainEngine.maskUidLast4(team.leaderUid)}",
                                    fontFamily = LocalFleearnFontFamily.current,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Spacer(Modifier.width(10.dp))
                            if (!isCurrent) {
                                OutlinedButton(
                                    onClick = {
                                        if (currentTeamName.isNotBlank()) {
                                            pendingSwitchTeam = team
                                        } else {
                                            onSwitchTeam(team.name)
                                        }
                                    },
                                    enabled = !isLoading,
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("team_switch_btn_${team.name}")
                                ) {
                                    Text(
                                        text = if (currentTeamName.isNotBlank()) "Switch" else "Join",
                                        fontWeight = FontWeight.Bold,
                                        color = FleearnMagentaBright
                                    )
                                }
                            }
                        }
                        if (team.description.isNotBlank() || team.teamLink.isNotBlank() ||
                            team.leaderTelegram.isNotBlank() || team.admin1Telegram.isNotBlank() || team.admin2Telegram.isNotBlank()
                        ) {
                            Spacer(Modifier.height(8.dp))
                            TeamMetaLines(
                                team = team,
                                onOpenLink = { url ->
                                    val normalized = if (url.startsWith("http", ignoreCase = true)) url else "https://$url"
                                    runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, normalized.toUri())) }
                                },
                                onCopyHandle = { handle -> clipboard.setText(AnnotatedString(handle)) }
                            )
                        }
                    }
                }
            }
        }
    }

    pendingSwitchTeam?.let { target ->
        AlertDialog(
            onDismissRequest = { pendingSwitchTeam = null },
            title = { Text("Switch Team?") },
            text = {
                Text(
                    text = "Do you want to switch from your current team '$currentTeamName' to '${target.name}'?"
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        pendingSwitchTeam = null
                        onSwitchTeam(target.name)
                    }
                ) {
                    Text("Switch Team")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingSwitchTeam = null }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun TeamDetailsInfoCard(
    team: TeamInfo,
    onOpenLink: (String) -> Unit,
    onCopyHandle: (String) -> Unit
) {
    FleearnLuxuryCard(modifier = Modifier.fillMaxWidth()) {
        Text("My Team Info · ${team.name}", fontWeight = FontWeight.Bold, color = FleearnMagentaBright)
        Spacer(Modifier.height(6.dp))
        TeamMetaLines(team = team, onOpenLink = onOpenLink, onCopyHandle = onCopyHandle)
    }
}

@Composable
private fun TeamMetaLines(
    team: TeamInfo,
    onOpenLink: (String) -> Unit,
    onCopyHandle: (String) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        if (team.description.isNotBlank()) {
            Text(team.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (team.teamLink.isNotBlank()) {
            Text(
                text = "Link: ${team.teamLink}",
                style = MaterialTheme.typography.labelMedium,
                color = FleearnMagentaBright,
                modifier = Modifier.clickable { onOpenLink(team.teamLink) }
            )
        }
        val handles = listOfNotNull(
            team.leaderTelegram.takeIf { it.isNotBlank() }?.let { "Leader: $it" to it },
            team.admin1Telegram.takeIf { it.isNotBlank() }?.let { "Admin 1: $it" to it },
            team.admin2Telegram.takeIf { it.isNotBlank() }?.let { "Admin 2: $it" to it }
        )
        if (handles.isNotEmpty()) {
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                handles.forEach { (label, raw) ->
                    AssistChip(
                        onClick = { onCopyHandle(raw) },
                        label = { Text(label, style = MaterialTheme.typography.labelSmall) }
                    )
                }
            }
        }
    }
}

@Composable
fun TypingJobScreen(
    profile: UserProfile? = null,
    isLoading: Boolean,
    topicTitle: String = "",
    onBack: () -> Unit,
    onSubmitArticle: (String) -> Unit
) {
    var article by remember { mutableStateOf("") }
    val wordCount = FleearnDomainEngine.countWords(article)
    val canWork = FleearnDomainEngine.canPerformWork(profile)
    val activePlan = profile?.activePlan ?: PlanTier.NONE
    val planDailyLimit = FleearnDomainEngine.typingDailyLimitForPlan(activePlan, profile?.planExpired == true).coerceAtLeast(1)
    val planReward = FleearnDomainEngine.typingRewardForPlan(activePlan, profile?.planExpired == true)
        .let { if (it > 0.0) it else FleearnDomainEngine.TYPING_JOB_REWARD_BDT }
    val rewardLabel = String.format(Locale.US, "৳%.2f", planReward)
    val displayTopic = topicTitle.trim().ifBlank { "Today's topic will be set from the Admin Panel" }
    SubScreenScaffold(
        title = "Typing Job",
        subtitle = "300+ words · $rewardLabel · Max $planDailyLimit/day (${activePlan.displayName})",
        onBack = onBack
    ) {
        if (!canWork) {
            PlanRequiredGateBanner(planExpired = profile?.planExpired == true)
            Spacer(Modifier.height(10.dp))
        }
        FleearnLuxuryCard(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("typing_topic_card")
        ) {
            Text(
                text = "TODAY'S TOPIC (300+ words · Max $planDailyLimit/day)",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = FleearnMagentaBright
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = displayTopic,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "Write 300+ words on the topic above and submit. Once approved by Admin, $rewardLabel will be added to your wallet. Limits: Basic 1/day (৳1.00) · Standard 2/day (৳1.50) · Premium 3/day (৳3.00).",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(Modifier.height(10.dp))
        Text(
            "Words: $wordCount / 300",
            fontWeight = FontWeight.Bold,
            color = if (wordCount >= 300) LocalFleearnColors.current.profitGreen else FleearnMagentaBright
        )
        Spacer(Modifier.height(8.dp))
        FleearnDarkInputField(
            value = article,
            onValueChange = { article = it },
            placeholder = "Write 300+ words on the topic above...",
            singleLine = false,
            modifier = Modifier.fillMaxWidth().weight(1f)
        )
        Spacer(Modifier.height(12.dp))
        FleearnPrimaryButton(
            text = if (isLoading) "Submitting..." else "Submit Article ($rewardLabel)",
            enabled = !isLoading && canWork && wordCount >= 300,
            onClick = { onSubmitArticle(article) },
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(118.dp))
    }
}

@Composable
fun AdsViewScreen(
    profile: UserProfile? = null,
    adLinks: List<String>,
    adViewState: DailyAdViewState,
    onBack: () -> Unit,
    onCompleteSlot: (Int) -> Unit,
    onLockSlotEarly: (Int) -> Unit
) {
    val totalSlots = FleearnDomainEngine.AD_VIEW_DAILY_LIMIT
    val totalDurationSec = FleearnDomainEngine.AD_VIEW_DURATION_SECONDS
    val canWork = FleearnDomainEngine.canPerformWork(profile)
    val activePlan = profile?.activePlan ?: PlanTier.NONE
    val rewardPerLink = FleearnDomainEngine.adRewardForPlan(activePlan, profile?.planExpired == true)
        .let { if (it > 0.0) it else FleearnDomainEngine.AD_VIEW_REWARD_BDT }
    val poishaInt = (rewardPerLink * 100).toInt()
    val rewardLabel = String.format(Locale.US, "৳%.2f", rewardPerLink)
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            nowMs = System.currentTimeMillis()
            delay(1000L)
        }
    }

    val rawStatuses = remember(adViewState.slotStatuses) {
        (adViewState.slotStatuses + List(totalSlots) { "PENDING" })
            .take(totalSlots)
            .map { if (it == "COMPLETED" || it == "LOCKED") it else "PENDING" }
    }
    val elapsedSinceCycleMs = if (adViewState.cycleStartedAtMs > 0L) (nowMs - adViewState.cycleStartedAtMs).coerceAtLeast(0L) else 0L
    val remainingCooldownMs = (FleearnDomainEngine.AD_VIEW_COOLDOWN_MS - elapsedSinceCycleMs).coerceAtLeast(0L)
    val isCooldownResetReady = adViewState.cycleStartedAtMs > 0L && remainingCooldownMs == 0L
    val statuses = if (isCooldownResetReady) List(totalSlots) { "PENDING" } else rawStatuses

    val completedCount = statuses.count { it == "COMPLETED" }
    val processedCount = statuses.count { it != "PENDING" }
    val isCycleBlocked = processedCount >= totalSlots && !isCooldownResetReady
    val remMinutesTotal = (remainingCooldownMs / 60_000L).toInt().coerceAtLeast(0)
    val remSecs = ((remainingCooldownMs % 60_000L) / 1000L).toInt().coerceAtLeast(0)

    var activeSlotIndex by remember { mutableStateOf<Int?>(null) }
    var activeUrl by remember { mutableStateOf("") }

    SubScreenScaffold(
        title = "Ads View",
        subtitle = "$totalSlots links · $rewardLabel ($poishaInt Poisha) per 1m 30s view · Resets every 1 hour",
        onBack = onBack
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(top = 4.dp, bottom = 118.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (!canWork) {
                item {
                    PlanRequiredGateBanner(planExpired = profile?.planExpired == true)
                }
            }

            item {
                FleearnLuxuryCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Session Progress: $processedCount / $totalSlots Links",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = FleearnMagentaBright
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = "Earned: ৳${String.format(Locale.US, "%.2f", completedCount * rewardPerLink)} (${activePlan.displayName} · $rewardLabel/link)",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Icon(
                            imageVector = if (isCycleBlocked || !canWork) Icons.Filled.Lock else Icons.Outlined.PlayCircle,
                            contentDescription = "Ad View Status",
                            tint = if (isCycleBlocked || !canWork) MaterialTheme.colorScheme.error else FleearnMagentaBright,
                            modifier = Modifier.size(32.dp)
                        )
                    }
                    if (isCycleBlocked) {
                        Spacer(Modifier.height(10.dp))
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.error.copy(alpha = 0.14f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "All $totalSlots links completed — resets in ${remMinutesTotal}m ${remSecs}s.",
                                color = MaterialTheme.colorScheme.error,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }
                }
            }

            items((0 until totalSlots).toList()) { idx ->
                val rawLink = adLinks.getOrNull(idx)?.trim().orEmpty()
                val normalizedLink = when {
                    rawLink.isBlank() -> ""
                    rawLink.startsWith("http://", ignoreCase = true) ||
                        rawLink.startsWith("https://", ignoreCase = true) -> rawLink
                    else -> "https://$rawLink"
                }
                val slotStatus = statuses[idx]
                val canOpen = canWork && !isCycleBlocked && slotStatus == "PENDING" && normalizedLink.isNotBlank()

                FleearnLuxuryCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("ad_slot_card_$idx")
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Ad Link #${idx + 1}",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        val (badgeText, badgeColor) = when (slotStatus) {
                            "COMPLETED" -> "Done (+$rewardLabel)" to ProfitGreen
                            "LOCKED" -> "Locked" to MaterialTheme.colorScheme.error
                            else -> if (normalizedLink.isBlank()) "No Link" to MaterialTheme.colorScheme.onSurfaceVariant
                            else "Pending" to FleearnMagentaBright
                        }
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = badgeColor.copy(alpha = 0.15f)
                        ) {
                            Text(
                                text = badgeText,
                                color = badgeColor,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }

                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = when {
                            slotStatus == "COMPLETED" -> "You stayed for 1m 30s and earned $rewardLabel ($poishaInt Poisha)."
                            slotStatus == "LOCKED" -> "Exited before 1m 30s finished. No reward was credited and this link is locked until the 1-hour reset."
                            normalizedLink.isBlank() -> "Admin has not added Link #${idx + 1} yet."
                            else -> "Tap to visit and stay on this page for 1 minute 30 seconds to earn $rewardLabel ($poishaInt Poisha)."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Spacer(Modifier.height(12.dp))
                    FleearnPrimaryButton(
                        text = when {
                            !canWork -> "Activate a Plan"
                            isCycleBlocked && slotStatus == "PENDING" -> "Resets in ${remMinutesTotal}m ${remSecs}s"
                            slotStatus == "COMPLETED" -> "Completed (+$rewardLabel)"
                            slotStatus == "LOCKED" -> "Locked (No Reward)"
                            normalizedLink.isBlank() -> "Waiting for Link"
                            else -> "Open Ad Link"
                        },
                        enabled = canOpen,
                        onClick = {
                            activeUrl = normalizedLink
                            activeSlotIndex = idx
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("ad_slot_click_$idx")
                    )
                }
            }
        }
    }

    val openingIdx = activeSlotIndex
    if (openingIdx != null && activeUrl.isNotBlank()) {
        InAppAdBrowserDialog(
            slotNumber = openingIdx + 1,
            url = activeUrl,
            durationSeconds = totalDurationSec,
            onCompleted = {
                activeSlotIndex = null
                onCompleteSlot(openingIdx)
            },
            onExitEarly = {
                activeSlotIndex = null
                onLockSlotEarly(openingIdx)
            }
        )
    }
}

@SuppressLint("SetJavaScriptEnabled")
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun InAppAdBrowserDialog(
    slotNumber: Int,
    url: String,
    durationSeconds: Int,
    onCompleted: () -> Unit,
    onExitEarly: () -> Unit
) {
    val context = LocalContext.current
    var remainingSec by remember(url, slotNumber) { mutableIntStateOf(durationSeconds) }
    var finished by remember(url, slotNumber) { mutableStateOf(false) }
    var rendererCrashed by remember(url, slotNumber) { mutableStateOf(false) }
    var crashRetryCount by remember(url, slotNumber) { mutableIntStateOf(0) }
    var webReloadKey by remember(url, slotNumber) { mutableIntStateOf(0) }
    val useSoftwareLayer = remember(crashRetryCount) {
        crashRetryCount > 0 ||
            Build.FINGERPRINT.contains("generic", ignoreCase = true) ||
            Build.FINGERPRINT.contains("emulator", ignoreCase = true) ||
            Build.MODEL.contains("Emulator", ignoreCase = true) ||
            Build.MODEL.contains("Android SDK built for", ignoreCase = true) ||
            Build.HARDWARE.contains("ranchu", ignoreCase = true) ||
            Build.HARDWARE.contains("goldfish", ignoreCase = true)
    }

    LaunchedEffect(url, slotNumber) {
        remainingSec = durationSeconds
        finished = false
        while (remainingSec > 0) {
            delay(1000L)
            remainingSec -= 1
        }
        finished = true
        onCompleted()
    }

    val handleBack: () -> Unit = {
        if (!finished) {
            onExitEarly()
        }
    }

    Dialog(
        onDismissRequest = handleBack,
        properties = DialogProperties(usePlatformDefaultWidth = false, dismissOnBackPress = true)
    ) {
        BackHandler(onBack = handleBack)
        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            topBar = {
                Column {
                    TopAppBar(
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = MaterialTheme.colorScheme.background,
                            titleContentColor = MaterialTheme.colorScheme.onBackground,
                            navigationIconContentColor = MaterialTheme.colorScheme.onBackground
                        ),
                        title = {
                            Column {
                                Text("Ad Visit #$slotNumber", fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(
                                    text = "Exiting before 1m 30s cancels the reward and locks this link",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        },
                        navigationIcon = {
                            IconButton(onClick = handleBack, modifier = Modifier.minimumInteractiveComponentSize()) {
                                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                            }
                        },
                        actions = {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = FleearnMagenta.copy(alpha = 0.16f),
                                modifier = Modifier.padding(end = 12.dp)
                            ) {
                                Text(
                                    text = String.format(Locale.US, "%02d:%02d", remainingSec / 60, remainingSec % 60),
                                    color = FleearnMagentaBright,
                                    fontFamily = LocalFleearnFontFamily.current,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                )
                            }
                        }
                    )
                    LinearProgressIndicator(
                        progress = { ((durationSeconds - remainingSec).toFloat() / durationSeconds.coerceAtLeast(1)).coerceIn(0f, 1f) },
                        color = FleearnMagenta,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        ) { inner ->
            if (rendererCrashed) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(inner)
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Icon(
                        Icons.Outlined.WarningAmber,
                        contentDescription = null,
                        tint = FleearnMagenta,
                        modifier = Modifier.size(44.dp)
                    )
                    Spacer(Modifier.height(12.dp))
                    Text(
                        text = "Page Renderer Paused",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "Visit timer is still running. Tap Reload or open in external browser.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(16.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Button(
                            onClick = {
                                rendererCrashed = false
                                webReloadKey += 1
                            }
                        ) {
                            Text("Reload")
                        }
                        OutlinedButton(
                            onClick = {
                                runCatching {
                                    context.startActivity(Intent(Intent.ACTION_VIEW, url.toUri()))
                                }
                            }
                        ) {
                            Text("External Browser")
                        }
                    }
                }
            } else {
                key(url, slotNumber, webReloadKey) {
                    AndroidView(
                        factory = { ctx ->
                            WebView(ctx).apply {
                                if (useSoftwareLayer) {
                                    setLayerType(View.LAYER_TYPE_SOFTWARE, null)
                                }
                                settings.javaScriptEnabled = true
                                settings.domStorageEnabled = true
                                settings.useWideViewPort = true
                                settings.loadWithOverviewMode = true
                                settings.mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                                    setRendererPriorityPolicy(WebView.RENDERER_PRIORITY_IMPORTANT, false)
                                }
                                webViewClient = object : WebViewClient() {
                                    override fun shouldOverrideUrlLoading(
                                        view: WebView?,
                                        request: WebResourceRequest?
                                    ): Boolean {
                                        val nextUrl = request?.url?.toString().orEmpty()
                                        val scheme = request?.url?.scheme?.lowercase().orEmpty()
                                        if (scheme.isNotEmpty() && scheme !in setOf("http", "https", "about", "data", "blob")) {
                                            runCatching {
                                                ctx.startActivity(Intent(Intent.ACTION_VIEW, nextUrl.toUri()))
                                            }
                                            return true
                                        }
                                        return false
                                    }

                                    override fun onRenderProcessGone(
                                        view: WebView?,
                                        detail: RenderProcessGoneDetail?
                                    ): Boolean {
                                        runCatching {
                                            view?.tag = "RENDERER_GONE"
                                            view?.webViewClient = WebViewClient()
                                            (view?.parent as? ViewGroup)?.removeView(view)
                                            view?.destroy()
                                        }
                                        if (crashRetryCount < 1) {
                                            crashRetryCount += 1
                                            webReloadKey += 1
                                        } else {
                                            rendererCrashed = true
                                        }
                                        return true
                                    }
                                }
                                if (url.isNotBlank()) {
                                    runCatching { loadUrl(url) }
                                }
                            }
                        },
                        onRelease = { webView ->
                            if (webView.tag == "RENDERER_GONE") return@AndroidView
                            runCatching {
                                webView.webViewClient = WebViewClient()
                                webView.stopLoading()
                                webView.loadUrl("about:blank")
                                webView.clearHistory()
                                webView.onPause()
                                webView.removeAllViews()
                                (webView.parent as? ViewGroup)?.removeView(webView)
                                webView.destroy()
                            }
                        },
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(inner)
                    )
                }
            }
        }
    }
}

@Composable
fun SmmScreen(
    profile: UserProfile? = null,
    platforms: List<SmmPlatform>,
    @Suppress("UNUSED_PARAMETER") claimedEmails: List<SmmClaimedEmail> = emptyList(),
    isLoading: Boolean,
    onRefresh: () -> Unit,
    onBack: () -> Unit,
    onOpenUrl: (title: String, url: String) -> Unit,
    @Suppress("UNUSED_PARAMETER") onClaimEmail: (platformId: String) -> Unit = {},
    onSubmitSmm: (platformId: String, entries: List<SmmFieldEntry>) -> Unit
) {
    LaunchedEffect(Unit) { onRefresh() }
    val ext = LocalFleearnColors.current
    val canWork = FleearnDomainEngine.canPerformWork(profile)
    var selectedPlatform by remember { mutableStateOf<SmmPlatform?>(null) }
    var submitCounter by remember { mutableIntStateOf(0) }

    if (selectedPlatform != null) {
        BackHandler { selectedPlatform = null }
    }

    SubScreenScaffold(
        title = "SMM tasks",
        subtitle = "Complete social media marketing tasks & submit proof",
        onBack = {
            if (selectedPlatform != null) selectedPlatform = null else onBack()
        }
    ) {
        if (!canWork) {
            PlanRequiredGateBanner(planExpired = profile?.planExpired == true)
            Spacer(Modifier.height(10.dp))
        }
        val activePlatform = selectedPlatform
        if (activePlatform == null) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(top = 6.dp, bottom = 118.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (platforms.isEmpty()) {
                    item {
                        DashedEmptyStateCard(
                            icon = Icons.Outlined.Share,
                            title = "No SMM platforms available yet."
                        )
                    }
                }
                items(platforms, key = { it.id }) { p ->
                    val fields = p.credentialFields.ifEmpty { listOf("Credential", "Password") }
                    val slotText = if (p.totalSlots > 0) "Slots: ${p.remainingSlots}/${p.totalSlots}" else "Unlimited"
                    FleearnLuxuryCard(
                        onClick = { selectedPlatform = p },
                        modifier = Modifier.fillMaxWidth().testTag("smm_platform_${p.id}")
                    ) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(p.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text(formatMoney(p.rewardPriceBdt), color = ext.profitGreen, fontWeight = FontWeight.Bold)
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(
                            p.instructions,
                            style = MaterialTheme.typography.bodyMedium,
                            maxLines = 2,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "Boxes: ${fields.joinToString(", ")} · $slotText",
                            style = MaterialTheme.typography.labelSmall,
                            color = FleearnMagentaBright
                        )
                    }
                }
            }
        } else {
            val latestPlatform = platforms.firstOrNull { it.id == activePlatform.id } ?: activePlatform
            val fields = remember(latestPlatform.id) { latestPlatform.credentialFields.ifEmpty { listOf("Credential", "Password") } }
            val fieldValues = remember(latestPlatform.id, submitCounter) {
                mutableStateMapOf<String, String>().apply {
                    fields.forEach { put(it, "") }
                }
            }
            val allFilled = fields.all { fieldValues[it].orEmpty().isNotBlank() }
            val slotsExhausted = latestPlatform.totalSlots > 0 && latestPlatform.remainingSlots <= 0

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(bottom = 120.dp)
            ) {
                FleearnLuxuryCard(modifier = Modifier.fillMaxWidth()) {
                    Text(latestPlatform.name, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(6.dp))
                    Text(latestPlatform.instructions, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = if (latestPlatform.totalSlots > 0) {
                            "Reward: ${formatMoney(latestPlatform.rewardPriceBdt)} · Slots: ${latestPlatform.remainingSlots}/${latestPlatform.totalSlots}"
                        } else {
                            "Reward upon approval: ${formatMoney(latestPlatform.rewardPriceBdt)}"
                        },
                        color = ext.profitGreen,
                        fontWeight = FontWeight.Bold
                    )
                    if (!latestPlatform.tutorialVideoUrl.isNullOrBlank()) {
                        Spacer(Modifier.height(10.dp))
                        OutlinedButton(
                            onClick = { onOpenUrl("${latestPlatform.name} Tutorial", latestPlatform.tutorialVideoUrl) },
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                        ) {
                            Icon(Icons.Outlined.PlayCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Watch Tutorial Video")
                        }
                    }
                }

                Spacer(Modifier.height(14.dp))
                if (slotsExhausted) {
                    Text(
                        text = "All slots for this SMM task have been filled.",
                        color = MaterialTheme.colorScheme.error,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(bottom = 8.dp)
                    )
                }
                fields.forEachIndexed { idx, label ->
                    FleearnTrackedLabel(label.uppercase())
                    FleearnDarkInputField(
                        value = fieldValues[label].orEmpty(),
                        onValueChange = { fieldValues[label] = it },
                        placeholder = "Enter $label",
                        testTag = "smm_box_input_$idx"
                    )
                    Spacer(Modifier.height(10.dp))
                }
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedButton(
                        onClick = { selectedPlatform = null },
                        modifier = Modifier.weight(1f).height(52.dp)
                    ) { Text("Back") }
                    FleearnPrimaryButton(
                        text = if (isLoading) "Submitting..." else "Confirm SMM",
                        enabled = !isLoading && canWork && allFilled && !slotsExhausted,
                        onClick = {
                            val entries = fields.map { label ->
                                SmmFieldEntry(label = label, value = fieldValues[label].orEmpty().trim())
                            }
                            onSubmitSmm(latestPlatform.id, entries)
                            submitCounter++
                        },
                        modifier = Modifier.weight(1f),
                        testTag = "smm_submit_order_btn"
                    )
                }
            }
        }
    }
}

@Composable
fun MobileRechargeScreen(
    profile: UserProfile?,
    isLoading: Boolean,
    onBack: () -> Unit,
    onSubmitRecharge: (operator: String, number: String, amount: Double) -> Unit
) {
    val context = LocalContext.current
    val ext = LocalFleearnColors.current
    val currency = LocalAppCurrency.current
    val canWork = FleearnDomainEngine.canPerformWork(profile)
    var operator by remember { mutableStateOf(TelecomOperator.GRAMEENPHONE) }
    var number by remember { mutableStateOf("") }
    var amount by remember { mutableStateOf("") }
    var showManualNoticeDialog by remember { mutableStateOf(false) }
    val amountVal = amount.toDoubleOrNull() ?: 0.0

    var hasContactsPermission by remember { mutableStateOf(DeviceContactsLoader.hasContactsPermission(context)) }
    var contacts by remember { mutableStateOf<List<DevicePhoneContact>>(emptyList()) }
    var isLoadingContacts by remember { mutableStateOf(false) }
    var contactQuery by remember { mutableStateOf("") }

    val contactsPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasContactsPermission = granted
    }

    LaunchedEffect(hasContactsPermission) {
        if (hasContactsPermission) {
            isLoadingContacts = true
            contacts = DeviceContactsLoader.loadPhoneContacts(context)
            isLoadingContacts = false
        }
    }

    val filteredContacts = remember(contacts, contactQuery) {
        val q = contactQuery.trim()
        if (q.isEmpty()) contacts else contacts.filter {
            it.name.contains(q, ignoreCase = true) || it.phoneNumber.contains(q)
        }
    }

    SubScreenScaffold(
        title = "Mobile Recharge",
        subtitle = "Balance ${formatMoney(profile?.balanceBdt ?: 0.0, currency)}",
        onBack = onBack
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(bottom = 118.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (!canWork) {
                PlanRequiredGateBanner(planExpired = profile?.planExpired == true)
            }
            FleearnLuxuryCard(modifier = Modifier.fillMaxWidth()) {
                FleearnTrackedLabel("SELECT OPERATOR")
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    TelecomOperator.entries.forEach { op ->
                        FilterChip(
                            selected = operator == op,
                            onClick = { operator = op },
                            label = { Text(op.displayName) }
                        )
                    }
                }
                Spacer(Modifier.height(14.dp))
                FleearnTrackedLabel("MOBILE NUMBER")
                FleearnDarkInputField(
                    value = number,
                    onValueChange = { number = it.filter(Char::isDigit) },
                    placeholder = "01XXXXXXXXX",
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    testTag = "recharge_number_input"
                )
                Spacer(Modifier.height(14.dp))
                FleearnTrackedLabel("AMOUNT (${currency.code})")
                FleearnDarkInputField(
                    value = amount,
                    onValueChange = { amount = it.filter(Char::isDigit) },
                    placeholder = "Minimum 10",
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    testTag = "recharge_amount_input"
                )
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(20, 50, 100, 200).forEach { preset ->
                        FilterChip(
                            selected = amount == preset.toString(),
                            onClick = { amount = preset.toString() },
                            label = { Text("$preset") }
                        )
                    }
                }
                if (amountVal > (profile?.balanceBdt ?: 0.0)) {
                    Spacer(Modifier.height(6.dp))
                    Text("Insufficient balance.", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
                Spacer(Modifier.height(16.dp))
                FleearnPrimaryButton(
                    text = if (isLoading) "Processing..." else "Recharge Now",
                    enabled = !isLoading && canWork && number.length >= 10 && amountVal >= 10.0 && (profile?.balanceBdt ?: 0.0) >= amountVal,
                    onClick = { showManualNoticeDialog = true },
                    modifier = Modifier.fillMaxWidth(),
                    testTag = "recharge_submit_btn"
                )
            }

            FleearnLuxuryCard(modifier = Modifier.fillMaxWidth()) {
                FleearnTrackedLabel("PHONE CONTACTS")
                if (!hasContactsPermission) {
                    Text(
                        text = "Grant Contacts permission to pick a mobile number directly from your phonebook for quick recharge.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(10.dp))
                    FleearnPrimaryButton(
                        text = "Select from Contacts",
                        icon = Icons.Outlined.Contacts,
                        onClick = { contactsPermissionLauncher.launch(Manifest.permission.READ_CONTACTS) },
                        modifier = Modifier.fillMaxWidth(),
                        testTag = "recharge_allow_contacts_btn"
                    )
                } else {
                    FleearnDarkInputField(
                        value = contactQuery,
                        onValueChange = { contactQuery = it },
                        placeholder = "Search contact name or number...",
                        testTag = "recharge_contact_search_input"
                    )
                    Spacer(Modifier.height(10.dp))
                    when {
                        isLoadingContacts -> {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                                Text("Loading phone contacts...", style = MaterialTheme.typography.bodySmall)
                            }
                        }
                        filteredContacts.isEmpty() -> {
                            Text(
                                text = "No contacts found.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        else -> {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                filteredContacts.take(40).forEach { contact ->
                                    val detectedOp = DeviceContactsLoader.detectBangladeshiOperator(contact.phoneNumber)
                                    Surface(
                                        shape = RoundedCornerShape(14.dp),
                                        color = MaterialTheme.colorScheme.surfaceVariant,
                                        border = BorderStroke(1.dp, ext.glassBorder),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(14.dp))
                                            .clickable {
                                                number = contact.phoneNumber
                                                if (detectedOp != null) operator = detectedOp
                                            }
                                            .testTag("recharge_contact_${contact.phoneNumber}")
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(contact.name, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                Text(
                                                    contact.phoneNumber,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                            if (detectedOp != null) {
                                                Text(
                                                    text = detectedOp.displayName,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = FleearnMagentaBright,
                                                    fontWeight = FontWeight.Bold
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showManualNoticeDialog) {
        ManualProcessingNoticeDialog(
            title = "Manual Recharge Processing",
            message = "Mobile recharges are processed manually by our team. Delivery usually completes within 1 to 36 hours.",
            onConfirm = {
                showManualNoticeDialog = false
                onSubmitRecharge(operator.displayName, number.trim(), amountVal)
            },
            onDismiss = { showManualNoticeDialog = false }
        )
    }
}

@Composable
fun DriveOffersScreen(
    profile: UserProfile?,
    driveOffers: List<DriveOffer>,
    isLoading: Boolean,
    onBack: () -> Unit,
    onBuyDriveOffer: (operator: String, number: String, priceBdt: Double, driveOfferId: String) -> Unit
) {
    val currency = LocalAppCurrency.current
    val ext = LocalFleearnColors.current
    val canWork = FleearnDomainEngine.canPerformWork(profile)
    var operator by remember { mutableStateOf(TelecomOperator.GRAMEENPHONE) }
    var selectedOffer by remember { mutableStateOf<DriveOffer?>(null) }
    var number by remember { mutableStateOf("") }
    var showManualNoticeDialog by remember { mutableStateOf(false) }

    val filtered = remember(driveOffers, operator) {
        driveOffers.filter { it.operatorName.equals(operator.displayName, ignoreCase = true) || it.operatorName.equals("ALL", ignoreCase = true) }
    }

    SubScreenScaffold(
        title = "Drive Offers",
        subtitle = "Balance ${formatMoney(profile?.balanceBdt ?: 0.0, currency)}",
        onBack = onBack
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(bottom = 118.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (!canWork) {
                PlanRequiredGateBanner(planExpired = profile?.planExpired == true)
            }
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                TelecomOperator.entries.forEach { op ->
                    FilterChip(
                        selected = operator == op,
                        onClick = { operator = op; selectedOffer = null },
                        label = { Text(op.displayName) }
                    )
                }
            }

            if (filtered.isEmpty()) {
                DashedEmptyStateCard(
                    icon = Icons.Outlined.SimCard,
                    title = "No Drive Offers for ${operator.displayName}",
                    subtitle = "Admin-configured offers for this operator will appear here."
                )
            } else {
                filtered.forEach { offer ->
                    val isSelected = selectedOffer?.id == offer.id
                    FleearnLuxuryCard(
                        borderColor = if (isSelected) FleearnMagenta else null,
                        onClick = { selectedOffer = offer },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(offer.title, fontWeight = FontWeight.Bold)
                                Text(
                                    text = "${offer.dataGb} · ${offer.voiceMinutes} · ${offer.validityDays} days",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(formatMoney(offer.priceBdt, currency), fontWeight = FontWeight.Bold)
                                Text(
                                    text = "+${formatMoney(offer.commissionProfitBdt, currency)} profit",
                                    color = ext.profitGreen,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }

            selectedOffer?.let { offer ->
                FleearnLuxuryCard(modifier = Modifier.fillMaxWidth()) {
                    FleearnTrackedLabel("TARGET MOBILE NUMBER")
                    FleearnDarkInputField(
                        value = number,
                        onValueChange = { number = it.filter(Char::isDigit) },
                        placeholder = "01XXXXXXXXX",
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        testTag = "drive_offer_number_input"
                    )
                    Spacer(Modifier.height(12.dp))
                    FleearnPrimaryButton(
                        text = if (isLoading) "Buying..." else "Buy ${offer.title} (${formatMoney(offer.priceBdt, currency)})",
                        enabled = !isLoading && canWork && number.length >= 10 && (profile?.balanceBdt ?: 0.0) >= offer.priceBdt,
                        onClick = { showManualNoticeDialog = true },
                        modifier = Modifier.fillMaxWidth(),
                        testTag = "drive_offer_buy_btn"
                    )
                }
            }
        }
    }

    val pendingOffer = selectedOffer
    if (showManualNoticeDialog && pendingOffer != null) {
        ManualProcessingNoticeDialog(
            title = "Manual Drive Offer Processing",
            message = "Drive offers are activated manually by our team. Activation usually completes within 1 to 36 hours.",
            onConfirm = {
                showManualNoticeDialog = false
                onBuyDriveOffer(operator.displayName, number.trim(), pendingOffer.priceBdt, pendingOffer.id)
            },
            onDismiss = { showManualNoticeDialog = false }
        )
    }
}

@Composable
fun GameTopUpScreen(
    profile: UserProfile?,
    packages: List<TopUpPackage>,
    isLoading: Boolean,
    onBack: () -> Unit,
    onSubmitTopUp: (game: String, pkgId: String, playerUid: String) -> Unit
) {
    val currency = LocalAppCurrency.current
    val ext = LocalFleearnColors.current
    val canWork = FleearnDomainEngine.canPerformWork(profile)
    var selectedGame by remember { mutableStateOf("Free Fire") }
    var selectedPkg by remember { mutableStateOf<TopUpPackage?>(null) }
    var playerUid by remember { mutableStateOf("") }
    var showManualNoticeDialog by remember { mutableStateOf(false) }

    val availablePacks = remember(packages, selectedGame) {
        packages.filter { it.gameName.contains(selectedGame, ignoreCase = true) }
    }

    SubScreenScaffold(
        title = "Game TopUp",
        subtitle = "Balance ${formatMoney(profile?.balanceBdt ?: 0.0, currency)}",
        onBack = onBack
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(bottom = 118.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (!canWork) {
                PlanRequiredGateBanner(planExpired = profile?.planExpired == true)
            }
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(selected = selectedGame == "Free Fire", onClick = { selectedGame = "Free Fire"; selectedPkg = null }, label = { Text("Free Fire") })
                FilterChip(selected = false, onClick = {}, enabled = false, label = { Text("PUBG (Closed)") })
                FilterChip(selected = false, onClick = {}, enabled = false, label = { Text("Blood Strike (Closed)") })
            }

            if (availablePacks.isEmpty()) {
                DashedEmptyStateCard(
                    icon = Icons.Outlined.SportsEsports,
                    title = "No packages configured for $selectedGame"
                )
            } else {
                availablePacks.forEach { pkg ->
                    val isSelected = selectedPkg?.id == pkg.id
                    FleearnLuxuryCard(
                        borderColor = if (isSelected) FleearnMagenta else null,
                        onClick = { selectedPkg = pkg },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(pkg.diamondsLabel, fontWeight = FontWeight.Bold)
                            Column(horizontalAlignment = Alignment.End) {
                                Text(formatMoney(pkg.priceBdt, currency), fontWeight = FontWeight.Bold)
                                Text(
                                    text = "Cashback ${formatMoney(pkg.cashbackBdt, currency)}",
                                    color = ext.profitGreen,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }

            FleearnLuxuryCard(modifier = Modifier.fillMaxWidth()) {
                FleearnTrackedLabel("$selectedGame PLAYER UID")
                FleearnDarkInputField(
                    value = playerUid,
                    onValueChange = { playerUid = it },
                    placeholder = "Enter Player UID",
                    testTag = "topup_player_uid_input"
                )
                Spacer(Modifier.height(14.dp))
                FleearnPrimaryButton(
                    text = if (isLoading) "Submitting..." else "Confirm TopUp",
                    enabled = !isLoading && canWork && selectedPkg != null && playerUid.isNotBlank() && (profile?.balanceBdt ?: 0.0) >= (selectedPkg?.priceBdt ?: 0.0),
                    onClick = { showManualNoticeDialog = true },
                    modifier = Modifier.fillMaxWidth(),
                    testTag = "topup_submit_btn"
                )
            }
        }
    }

    val pendingPkg = selectedPkg
    if (showManualNoticeDialog && pendingPkg != null) {
        ManualProcessingNoticeDialog(
            title = "Manual Game TopUp Processing",
            message = "Game TopUps are delivered manually by our team. Please allow 1 to 36 hours for completion.",
            onConfirm = {
                showManualNoticeDialog = false
                onSubmitTopUp(selectedGame, pendingPkg.id, playerUid.trim())
            },
            onDismiss = { showManualNoticeDialog = false }
        )
    }
}

@Composable
fun FeedScreen(
    feedPosts: List<FeedPost>,
    onOpenUrl: (title: String, url: String) -> Unit,
    onRefresh: () -> Unit,
    onBack: () -> Unit
) {
    LaunchedEffect(Unit) { onRefresh() }
    SubScreenScaffold(
        title = "Feed",
        subtitle = "Official photos, videos & community updates",
        onBack = onBack
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(top = 6.dp, bottom = 118.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (feedPosts.isEmpty()) {
                item {
                    DashedEmptyStateCard(
                        icon = Icons.Outlined.DynamicFeed,
                        title = "No feed posts yet.",
                        subtitle = "Admin announcements, tutorials, and media updates appear here."
                    )
                }
            }
            items(feedPosts, key = { it.id }) { post ->
                FleearnLuxuryCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("feed_post_card_${post.id}")
                ) {
                    Text(post.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    if (post.authorName.isNotBlank() || post.createdAtIso.isNotBlank()) {
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = listOfNotNull(
                                post.authorName.takeIf { it.isNotBlank() },
                                post.createdAtIso.take(10).takeIf { it.isNotBlank() }
                            ).joinToString(" · "),
                            style = MaterialTheme.typography.labelSmall,
                            color = FleearnMagentaBright
                        )
                    }
                    if (!post.mediaUrl.isNullOrBlank()) {
                        Spacer(Modifier.height(10.dp))
                        if (post.mediaType.equals("PHOTO", ignoreCase = true) || post.mediaType.equals("IMAGE", ignoreCase = true)) {
                            AsyncImage(
                                model = post.mediaUrl,
                                contentDescription = post.title,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(190.dp)
                                    .clip(RoundedCornerShape(14.dp))
                            )
                        } else if (post.mediaType.equals("VIDEO", ignoreCase = true)) {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = LocalFleearnColors.current.softAccentBg,
                                border = BorderStroke(1.dp, LocalFleearnColors.current.glassBorder),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable { onOpenUrl(post.title, post.mediaUrl) }
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier.padding(14.dp)
                                ) {
                                    Icon(Icons.Filled.PlayCircleFilled, contentDescription = "Watch Video", tint = FleearnMagentaBright, modifier = Modifier.size(34.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("Watch Video", fontWeight = FontWeight.Bold)
                                        Text(post.mediaUrl, style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                }
                            }
                        }
                    }
                    if (post.body.isNotBlank()) {
                        Spacer(Modifier.height(8.dp))
                        Text(post.body, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}

@Composable
fun PostJobHubScreen(
    profile: UserProfile?,
    categories: List<JobCategory>,
    postedJobs: UserPostedJobsResponse?,
    isLoading: Boolean,
    onLoadPostedJobs: () -> Unit,
    onCreateMicroJob: (title: String, desc: String, catId: String, thumbs: List<Uri>, price: Double, slots: Int, regionType: String, proofFields: List<MicroJobProofField>) -> Unit,
    onReviewSubmission: (submissionId: String, status: String) -> Unit,
    onOpenUrl: (String) -> Unit,
    onBack: () -> Unit
) {
    LaunchedEffect(Unit) { onLoadPostedJobs() }
    val ext = LocalFleearnColors.current
    val currency = LocalAppCurrency.current
    val canWork = FleearnDomainEngine.canPerformWork(profile)
    var selectedTab by remember { mutableIntStateOf(0) } // 0 = Post Job, 1 = Submissions
    var showCreateDialog by remember { mutableStateOf(false) }

    val myJobs = postedJobs?.myJobs.orEmpty()
    val submissions = postedJobs?.submissions.orEmpty()

    SubScreenScaffold(
        title = "Post job",
        subtitle = "Create micro jobs (+10% fee) & review worker proofs",
        onBack = onBack
    ) {
        if (!canWork) {
            PlanRequiredGateBanner(planExpired = profile?.planExpired == true)
            Spacer(Modifier.height(10.dp))
        }
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surfaceVariant,
            tonalElevation = 0.dp,
            border = BorderStroke(1.dp, ext.glassBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(modifier = Modifier.fillMaxWidth().padding(4.dp)) {
                listOf("My Jobs (${myJobs.size})", "Submissions (${submissions.size})").forEachIndexed { idx, label ->
                    val selected = selectedTab == idx
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = if (selected) ext.segmentedActivePill else Color.Transparent,
                        tonalElevation = 0.dp,
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(20.dp))
                            .clickable {
                                selectedTab = idx
                                onLoadPostedJobs()
                            }
                    ) {
                        Box(modifier = Modifier.padding(vertical = 10.dp), contentAlignment = Alignment.Center) {
                            Text(
                                label,
                                style = MaterialTheme.typography.labelLarge,
                                color = if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(12.dp))
        FleearnPrimaryButton(
            text = "Post New Micro Job (+10% Fee)",
            enabled = !isLoading && canWork,
            icon = Icons.Outlined.Add,
            onClick = { showCreateDialog = true },
            modifier = Modifier.fillMaxWidth(),
            testTag = "post_job_hub_create_btn"
        )
        Spacer(Modifier.height(12.dp))

        if (selectedTab == 0) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 118.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (myJobs.isEmpty()) {
                    item {
                        DashedEmptyStateCard(
                            icon = Icons.Outlined.WorkOutline,
                            title = "No jobs posted yet",
                            subtitle = "Tap above to publish a micro job for workers."
                        )
                    }
                }
                items(myJobs, key = { it.id }) { job ->
                    FleearnLuxuryCard(modifier = Modifier.fillMaxWidth()) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(job.title, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                            Text(job.status, color = FleearnMagentaBright, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "${job.categoryName} · ${job.regionType} · ${formatMoney(job.pricePerSlotBdt, currency)}/slot · ${job.remainingSlots}/${job.totalSlots} left",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 118.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (submissions.isEmpty()) {
                    item {
                        DashedEmptyStateCard(
                            icon = Icons.Outlined.FactCheck,
                            title = "No worker submissions yet"
                        )
                    }
                }
                items(submissions, key = { it.id }) { sub ->
                    FleearnLuxuryCard(modifier = Modifier.fillMaxWidth()) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(sub.jobTitle.ifBlank { sub.jobId }, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                            Text(sub.status, color = if (sub.status == "APPROVED") ext.profitGreen else FleearnMagentaBright, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                        }
                        Spacer(Modifier.height(4.dp))
                        Text("Worker: ${sub.workerName.ifBlank { sub.workerUid }} (${sub.workerUid}) · Reward: ${formatMoney(sub.rewardBdt, currency)}", style = MaterialTheme.typography.bodySmall)
                        if (sub.proofEntries.isNotEmpty()) {
                            Spacer(Modifier.height(6.dp))
                            sub.proofEntries.forEach { entry ->
                                if (entry.isMedia && entry.value.startsWith("http")) {
                                    TextButton(onClick = { onOpenUrl(entry.value) }) {
                                        Text("${entry.label}: Open Proof Media")
                                    }
                                } else {
                                    Text("${entry.label}: ${entry.value}", style = MaterialTheme.typography.bodySmall)
                                }
                            }
                        } else if (sub.proofText.isNotBlank()) {
                            Spacer(Modifier.height(4.dp))
                            Text(sub.proofText, style = MaterialTheme.typography.bodySmall)
                        }
                        if (!sub.proofMediaUrl.isNullOrBlank()) {
                            TextButton(onClick = { onOpenUrl(sub.proofMediaUrl) }) {
                                Text("Open Attached Screenshot")
                            }
                        }
                        if (sub.status == "PENDING") {
                            Spacer(Modifier.height(8.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(
                                    onClick = { onReviewSubmission(sub.id, "REJECTED") },
                                    enabled = !isLoading,
                                    modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                                ) {
                                    Text("Reject", color = MaterialTheme.colorScheme.error)
                                }
                                FleearnPrimaryButton(
                                    text = "Approve",
                                    enabled = !isLoading,
                                    onClick = { onReviewSubmission(sub.id, "APPROVED") },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCreateDialog) {
        CreateMicroJobDialog(
            categories = categories,
            balanceBdt = profile?.balanceBdt ?: 0.0,
            isLoading = isLoading,
            onDismiss = { showCreateDialog = false },
            onConfirm = { title, desc, catId, thumbs, price, slots, regionType, proofFields ->
                showCreateDialog = false
                onCreateMicroJob(title, desc, catId, thumbs, price, slots, regionType, proofFields)
            }
        )
    }
}

@Composable
fun RoastingCampaignScreen(
    profile: UserProfile?,
    roastingCurrent: RoastingCurrentResponse?,
    isLoading: Boolean,
    onRefresh: () -> Unit,
    onSubmitComment: (String) -> Unit,
    onBack: () -> Unit
) {
    LaunchedEffect(Unit) { onRefresh() }
    val strings = LocalFleearnStrings.current
    val currency = LocalAppCurrency.current
    val ext = LocalFleearnColors.current
    val canWork = FleearnDomainEngine.canPerformWork(profile)
    val config = roastingCurrent?.config ?: RoastingCampaignConfig()
    val submittedToday = roastingCurrent?.submittedToday == true
    val mySubmissions = roastingCurrent?.mySubmissions.orEmpty()
    var commentText by remember { mutableStateOf("") }

    SubScreenScaffold(
        title = strings.roastingCampaignHeader,
        subtitle = if (config.active) {
            "${strings.roastingRewardUponApproval}: +${formatMoney(config.rewardBdt, currency)}"
        } else {
            strings.roastingClosed
        },
        onBack = onBack
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(bottom = 118.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (!canWork) {
                FleearnLuxuryCard(
                    borderColor = MaterialTheme.colorScheme.error.copy(alpha = 0.6f),
                    modifier = Modifier.fillMaxWidth().testTag("roasting_plan_required_card")
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Icon(Icons.Outlined.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                        Text(
                            text = strings.roastingPlanRequired,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.error,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }

            if (!config.active) {
                DashedEmptyStateCard(
                    icon = Icons.Outlined.Whatshot,
                    title = strings.roastingClosed
                )
            } else {
                FleearnLuxuryCard(modifier = Modifier.fillMaxWidth()) {
                    if (config.imageUrl.isNotBlank()) {
                        AsyncImage(
                            model = config.imageUrl,
                            contentDescription = config.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(210.dp)
                                .clip(RoundedCornerShape(16.dp))
                        )
                        Spacer(Modifier.height(12.dp))
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = config.title.ifBlank { strings.roastingCampaignHeader },
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(Modifier.width(8.dp))
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = ext.softAccentBg
                        ) {
                            Text(
                                text = "+${formatMoney(config.rewardBdt, currency)}",
                                color = FleearnMagentaBright,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }
                    }
                    if (config.promptText.isNotBlank()) {
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = config.promptText,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(Modifier.height(14.dp))
                    if (submittedToday) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = ext.profitGreen.copy(alpha = 0.14f),
                            border = BorderStroke(1.dp, ext.profitGreen.copy(alpha = 0.45f)),
                            modifier = Modifier.fillMaxWidth().testTag("roasting_already_submitted_banner")
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Outlined.CheckCircle, contentDescription = null, tint = ext.profitGreen)
                                Text(
                                    text = strings.roastingAlreadySubmitted,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = ext.profitGreen,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    } else {
                        FleearnDarkInputField(
                            value = commentText,
                            onValueChange = { commentText = it },
                            placeholder = strings.roastingCommentHint,
                            singleLine = false,
                            modifier = Modifier.heightIn(min = 100.dp),
                            testTag = "roasting_comment_input"
                        )
                        Spacer(Modifier.height(12.dp))
                        FleearnPrimaryButton(
                            text = if (isLoading) "..." else strings.roastingSubmitButton,
                            enabled = !isLoading && canWork && commentText.trim().length >= 3,
                            onClick = {
                                val textToSend = commentText.trim()
                                commentText = ""
                                onSubmitComment(textToSend)
                            },
                            modifier = Modifier.fillMaxWidth(),
                            testTag = "roasting_submit_btn"
                        )
                    }
                }
            }

            if (mySubmissions.isNotEmpty()) {
                FleearnTrackedLabel(strings.roastingMySubmissions.uppercase())
                mySubmissions.forEach { sub ->
                    val statusColor = when (sub.status.uppercase()) {
                        "APPROVED" -> ext.profitGreen
                        "REJECTED" -> MaterialTheme.colorScheme.error
                        else -> ext.warningAmber
                    }
                    FleearnLuxuryCard(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = sub.dateKey.ifBlank { sub.createdAtIso.take(10) },
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = statusColor.copy(alpha = 0.14f),
                                border = BorderStroke(1.dp, statusColor.copy(alpha = 0.4f))
                            ) {
                                Text(
                                    text = sub.status.uppercase(),
                                    color = statusColor,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                )
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(sub.commentText, style = MaterialTheme.typography.bodyMedium)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "+${formatMoney(sub.rewardBdt, currency)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = FleearnMagentaBright,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}


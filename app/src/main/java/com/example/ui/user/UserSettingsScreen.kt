package com.example.ui.user

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.net.toUri
import coil.compose.AsyncImage
import com.example.R
import androidx.compose.ui.focus.onFocusChanged
import com.example.core.crypto.TotpManager
import com.example.core.launcher.AppIconSwitcher
import com.example.core.localization.*
import com.example.core.security.BiometricAuthManager
import com.example.data.local.UserAppPreferences
import com.example.data.remote.PromoValidationResponse
import com.example.domain.logic.FleearnDomainEngine
import com.example.domain.model.AudioTrackItem
import com.example.domain.model.KycRequestItem
import com.example.domain.model.PlanTier
import com.example.domain.model.SavedAccountEntry
import com.example.domain.model.TransactionRecord
import com.example.domain.model.UniqueUidCheckResult
import com.example.domain.model.UserProfile
import com.example.ui.components.TotpQrCodeCanvas
import com.example.ui.components.DashedEmptyStateCard
import com.example.ui.components.FleearnBackHeader
import com.example.ui.components.FleearnDarkInputField
import com.example.ui.components.FleearnLuxuryCard
import com.example.ui.components.FleearnPinCapableDialog
import com.example.ui.components.FleearnPinInputField
import com.example.ui.components.FleearnPrimaryButton
import com.example.ui.components.FleearnTopUserHeader
import com.example.ui.components.FleearnTrackedLabel
import com.example.ui.components.dashedRoundedBorder
import com.example.ui.theme.AppFontOption
import com.example.ui.theme.AppGraphicsTheme
import com.example.ui.theme.FleearnMagenta
import com.example.ui.theme.FleearnMagentaBright
import com.example.ui.theme.LocalFleearnColors
import com.example.ui.theme.LocalFleearnFontFamily
import kotlinx.coroutines.delay

enum class SettingsSubPage {
    MAIN,
    PROFILE_EDIT,
    PLANS,
    TRANSACTIONS,
    ACCESSIBILITY,
    KYC,
    UNIQUE_UID
}

@Composable
fun UserSettingsScreen(
    profile: UserProfile?,
    preferences: UserAppPreferences,
    transactions: List<TransactionRecord>,
    isLoading: Boolean,
    initialSubPage: SettingsSubPage = SettingsSubPage.MAIN,
    appliedPromoValidation: PromoValidationResponse? = null,
    onValidatePromo: (String) -> Unit = {},
    onClearPromo: () -> Unit = {},
    onNotificationsClick: () -> Unit,
    onDepositClick: () -> Unit,
    onUpdateProfile: (address: String, gender: String, age: Int, country: String, nid: String?, fatherName: String?, newPhoto: Uri?) -> Unit,
    onUpdatePin: (oldPin: String, newPin: String) -> Unit,
    onToggleTotp: (secretBase32: String?, code: String?, enable: Boolean) -> Unit,
    onPurchasePlan: (PlanTier, String?) -> Unit,
    onRenewPlan: () -> Unit,
    onSubmitSupportOrReport: (type: String, title: String, desc: String, telegram: String) -> Unit,
    onSubmitFeedback: (stars: Int, comment: String) -> Unit,
    onLoadTransactions: () -> Unit,
    onSetThemeDark: (Boolean) -> Unit,
    onSetLanguage: (String) -> Unit,
    onSetCurrency: (String) -> Unit,
    onSetPremiumCustomization: (icon: String, graphics: String) -> Unit,
    onSetCustomFont: (String) -> Unit = {},
    onUpgradeToPremiumClick: () -> Unit = {},
    onOpenUrl: (String, String) -> Unit,
    onLogout: () -> Unit,
    onDeleteAccount: (pin: String) -> Unit,
    unreadNotificationCount: Int = 0,
    audioTracks: List<AudioTrackItem> = emptyList(),
    savedAccounts: List<SavedAccountEntry> = emptyList(),
    onSetBgmSettings: (Boolean, AudioTrackItem?) -> Unit = { _, _ -> },
    onSelectCallerTune: (AudioTrackItem?) -> Unit = {},
    onSwitchAccount: (SavedAccountEntry) -> Unit = {},
    onRemoveSavedAccount: (String) -> Unit = {},
    onAddAnotherAccount: () -> Unit = {},
    onEnableBiometric: (pin: String) -> Unit = {},
    onDisableBiometric: () -> Unit = {},
    onRequestBiometricPin: () -> String? = { null },
    onShowError: (String) -> Unit = {},
    myKycStatus: String = "NONE",
    myKycRequest: KycRequestItem? = null,
    kycFeeBdt: Double = 10.0,
    uniqueUidCheck: UniqueUidCheckResult? = null,
    onLoadMyKyc: () -> Unit = {},
    onUploadKycPhoto: (Uri, String, (String) -> Unit) -> Unit = { _, _, _ -> },
    onSubmitKyc: (String, String, String, String, String) -> Unit = { _, _, _, _, _ -> },
    onVerifyKycOtp: (String) -> Unit = {},
    onCheckUniqueUid: (String) -> Unit = {},
    onPurchaseUniqueUid: (String) -> Unit = {},
    onOpenInstantPay: (Double) -> Unit = {},
    instantAiSupportUrl: String = ""
) {
    val context = LocalContext.current
    val strings = LocalFleearnStrings.current
    val ext = LocalFleearnColors.current

    val isPlanExpired = profile?.planExpired == true ||
        (profile?.activePlan != null && profile.activePlan != PlanTier.NONE && profile.planDaysRemaining <= 0)
    val isActivePremium = profile?.activePlan == PlanTier.PREMIUM && !isPlanExpired
    val isBiometricEnabled = isActivePremium && (profile?.uid in preferences.biometricEncryptedPins)

    var subPage by remember(initialSubPage) { mutableStateOf(initialSubPage) }
    var showPinDialog by remember { mutableStateOf(false) }
    var showTotpDialog by remember { mutableStateOf(false) }
    var showEnableBiometricDialog by remember { mutableStateOf(false) }
    var showSupportOrReport by remember { mutableStateOf<String?>(null) }
    var showSupportChooser by remember { mutableStateOf(false) }
    var showFeedbackDialog by remember { mutableStateOf(false) }
    var showDeleteDialog by remember { mutableStateOf(false) }
    var showSwitchAccountDialog by remember { mutableStateOf(false) }

    when (subPage) {
        SettingsSubPage.PROFILE_EDIT -> {
            BackHandler { subPage = SettingsSubPage.MAIN }
            ProfileEditSubScreen(
                profile = profile,
                isLoading = isLoading,
                onBack = { subPage = SettingsSubPage.MAIN },
                onSave = { addr, g, age, country, nid, father, uri ->
                    onUpdateProfile(addr, g, age, country, nid, father, uri)
                    subPage = SettingsSubPage.MAIN
                }
            )
            return
        }
        SettingsSubPage.PLANS -> {
            BackHandler {
                onClearPromo()
                subPage = SettingsSubPage.MAIN
            }
            PlansHubSubScreen(
                profile = profile,
                isLoading = isLoading,
                appliedPromoValidation = appliedPromoValidation,
                onValidatePromo = onValidatePromo,
                onClearPromo = onClearPromo,
                onBack = {
                    onClearPromo()
                    subPage = SettingsSubPage.MAIN
                },
                onPurchase = onPurchasePlan,
                onRenew = onRenewPlan
            )
            return
        }
        SettingsSubPage.TRANSACTIONS -> {
            BackHandler { subPage = SettingsSubPage.MAIN }
            LaunchedEffect(Unit) { onLoadTransactions() }
            TransactionHistorySubScreen(
                transactions = transactions,
                onBack = { subPage = SettingsSubPage.MAIN }
            )
            return
        }
        SettingsSubPage.ACCESSIBILITY -> {
            BackHandler { subPage = SettingsSubPage.MAIN }
            AccessibilitySubScreen(
                profile = profile,
                preferences = preferences,
                audioTracks = audioTracks,
                onBack = { subPage = SettingsSubPage.MAIN },
                onSetThemeDark = onSetThemeDark,
                onSetLanguage = onSetLanguage,
                onSetCurrency = onSetCurrency,
                onSetPremiumCustomization = onSetPremiumCustomization,
                onSetCustomFont = onSetCustomFont,
                onSetBgmSettings = onSetBgmSettings,
                onSelectCallerTune = onSelectCallerTune,
                onUpgradeToPremiumClick = {
                    subPage = SettingsSubPage.PLANS
                    onUpgradeToPremiumClick()
                }
            )
            return
        }
        SettingsSubPage.KYC -> {
            BackHandler { subPage = SettingsSubPage.MAIN }
            LaunchedEffect(Unit) { onLoadMyKyc() }
            KycVerificationScreen(
                kycStatus = myKycStatus.ifBlank { profile?.kycStatus ?: "NONE" },
                latestRequest = myKycRequest,
                kycFeeBdt = kycFeeBdt,
                isUploading = isLoading,
                onBack = { subPage = SettingsSubPage.MAIN },
                onUploadPhoto = onUploadKycPhoto,
                onSubmitKyc = onSubmitKyc,
                onVerifyOtp = onVerifyKycOtp
            )
            return
        }

        SettingsSubPage.UNIQUE_UID -> {
            BackHandler { subPage = SettingsSubPage.MAIN }
            UniqueUidScreen(
                currentUid = profile?.uid.orEmpty(),
                checkResult = uniqueUidCheck,
                isBusy = isLoading,
                onBack = { subPage = SettingsSubPage.MAIN },
                onCheckAvailability = onCheckUniqueUid,
                onBuyWithWallet = onPurchaseUniqueUid,
                onBuyWithInstantPay = onOpenInstantPay
            )
            return
        }

        SettingsSubPage.MAIN -> Unit
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 112.dp),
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

        // Large Profile Summary Card
        item {
            FleearnLuxuryCard(
                onClick = { subPage = SettingsSubPage.PROFILE_EDIT },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .testTag("settings_profile_card")
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    AsyncImage(
                        model = profile?.profilePhotoUrl ?: R.drawable.ic_fleearn_brand_logo,
                        contentDescription = "Profile Photo",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(66.dp)
                            .clip(CircleShape)
                            .border(2.dp, FleearnMagenta, CircleShape)
                    )
                    Spacer(Modifier.width(16.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(profile?.name ?: "Member", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        Text(
                            profile?.uid ?: "0000000000",
                            fontFamily = LocalFleearnFontFamily.current,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontSize = 13.sp
                        )
                        Spacer(Modifier.height(4.dp))
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = ext.softAccentBg,
                            tonalElevation = 0.dp
                        ) {
                            Text(
                                text = (profile?.activePlan ?: PlanTier.NONE).displayName.uppercase(),
                                color = FleearnMagentaBright,
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.8.sp,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 2.dp)
                            )
                        }
                        Spacer(Modifier.height(6.dp))
                        val isExpired = profile?.planExpired == true ||
                            (profile?.activePlan != null && profile.activePlan != PlanTier.NONE && profile.planDaysRemaining <= 0)
                        Text(
                            text = if (isExpired) {
                                "Plan expired — Renew now • opened ${profile?.createdAtIso?.take(10) ?: "--"}"
                            } else {
                                "Renew in ${profile?.planDaysRemaining ?: 0} day(s) • opened ${profile?.createdAtIso?.take(10) ?: "--"}"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isExpired) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                            fontWeight = if (isExpired) FontWeight.Bold else FontWeight.Normal
                        )
                    }
                    Icon(Icons.Filled.ChevronRight, contentDescription = "Edit Account Details", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }

        // Row 1: Compact Horizontal Pill Cards — PIN & 2FA Security
        item {
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
            ) {
                SettingsCompactPillBox("PIN", Icons.Outlined.Lock, { showPinDialog = true }, Modifier.weight(1f))
                SettingsCompactPillBox(
                    if (profile?.mfaEnabled == true) "2FA: ON" else "2FA Security",
                    Icons.Outlined.Security,
                    { showTotpDialog = true },
                    Modifier.weight(1f).testTag("settings_2fa_pill")
                )
            }
        }

        // Biometric Login & PIN Bypass Card (Strictly Active Premium Only)
        item {
            val handleToggleBiometric: () -> Unit = {
                if (!isActivePremium) {
                    onShowError(strings.biometricEnablePremiumOnly)
                    subPage = SettingsSubPage.PLANS
                    onUpgradeToPremiumClick()
                } else if (isBiometricEnabled) {
                    onDisableBiometric()
                } else {
                    val unavailable = BiometricAuthManager.availabilityMessage(context)
                    if (unavailable != null) {
                        onShowError(unavailable)
                    } else {
                        showEnableBiometricDialog = true
                    }
                }
            }
            FleearnLuxuryCard(
                cornerRadius = 22.dp,
                onClick = handleToggleBiometric,
                borderColor = if (isBiometricEnabled) ext.profitGreen.copy(alpha = 0.55f) else null,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .testTag("settings_biometric_card")
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Fingerprint,
                        contentDescription = "Biometric Login",
                        tint = if (isBiometricEnabled) ext.profitGreen else FleearnMagentaBright,
                        modifier = Modifier.size(24.dp)
                    )
                    Spacer(Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = "Biometric Login",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = if (isBiometricEnabled) ext.profitGreen.copy(alpha = 0.16f) else ext.softAccentBg,
                                border = BorderStroke(1.dp, if (isBiometricEnabled) ext.profitGreen.copy(alpha = 0.4f) else FleearnMagenta.copy(alpha = 0.4f))
                            ) {
                                Text(
                                    text = if (isBiometricEnabled) "ENABLED" else "PREMIUM ONLY",
                                    color = if (isBiometricEnabled) ext.profitGreen else FleearnMagentaBright,
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 0.6.sp,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                )
                            }
                        }
                        Spacer(Modifier.height(3.dp))
                        Text(
                            text = when {
                                !isActivePremium -> strings.biometricEnablePremiumOnly
                                isBiometricEnabled -> "Fingerprint Login & PIN Bypass enabled · Tap to disable"
                                else -> "Enable Fingerprint to replace PIN for Login & transactions"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    Switch(
                        checked = isBiometricEnabled,
                        onCheckedChange = { handleToggleBiometric() },
                        modifier = Modifier.testTag("settings_biometric_switch")
                    )
                }
            }
        }

        // Full-Width Plan Card
        item {
            FleearnLuxuryCard(
                onClick = { subPage = SettingsSubPage.PLANS },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .testTag("settings_plan_card")
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Outlined.AutoAwesome, contentDescription = null, tint = FleearnMagentaBright, modifier = Modifier.size(22.dp))
                    Spacer(Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(strings.planTitle, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        Text("My plan • Discover plans", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Icon(Icons.Filled.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }

        // Row 2: Support + Report + Feedback
        item {
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
            ) {
                SettingsCenterTileBox(strings.supportTitle, Icons.Outlined.Support, { showSupportChooser = true }, Modifier.weight(1f))
                SettingsCenterTileBox(strings.reportTitle, Icons.Outlined.SmsFailed, { showSupportOrReport = "REPORT" }, Modifier.weight(1f))
                SettingsCenterTileBox(strings.feedbackTitle, Icons.Outlined.StarOutline, { showFeedbackDialog = true }, Modifier.weight(1f))
            }
        }

        // Row 3: Tall Cards — Transaction history + Accessibility
        item {
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
            ) {
                SettingsTallTileBox(
                    title = strings.transactionHistoryTitle,
                    subtitle = "Deposits, withdrawals, rewards",
                    icon = Icons.Outlined.AccountBalanceWallet,
                    onClick = { subPage = SettingsSubPage.TRANSACTIONS },
                    modifier = Modifier.weight(1f)
                )
                SettingsTallTileBox(
                    title = strings.accessibilityTitle,
                    subtitle = "Theme, language, currency",
                    icon = Icons.Outlined.Devices,
                    onClick = { subPage = SettingsSubPage.ACCESSIBILITY },
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // Stacked Action Rows
        item {
            SettingsActionRow("Download the latest app", Icons.Outlined.Download) {
                onOpenUrl("Latest Fleearn App", "https://fleearn.site/#app-download")
            }
        }
        item {
            SettingsActionRow("More from us", Icons.Outlined.Inventory2) {
                onOpenUrl("More From Fleearn", "https://www.fleearn.site")
            }
        }
        item {
            SettingsActionRow("Website", Icons.Outlined.Language) {
                onOpenUrl("Fleearn Official Website", "https://www.fleearn.site")
            }
        }
        item {
            SettingsActionRow(
                label = if ((myKycStatus.ifBlank { profile?.kycStatus }).equals("VERIFIED", ignoreCase = true)) {
                    "KYC Verification (Verified)"
                } else {
                    "KYC Verification"
                },
                icon = Icons.Outlined.VerifiedUser
            ) {
                subPage = SettingsSubPage.KYC
            }
        }
        item {
            SettingsActionRow("Unique UID (Custom ID)", Icons.Outlined.Badge) {
                subPage = SettingsSubPage.UNIQUE_UID
            }
        }
        item {
            SettingsActionRow("Switch Account (${savedAccounts.size})", Icons.Outlined.SwitchAccount) {
                showSwitchAccountDialog = true
            }
        }
        item {
            SettingsActionRow(strings.logoutLabel, Icons.AutoMirrored.Outlined.Logout, onClick = onLogout)
        }
        item {
            SettingsActionRow(
                strings.deleteAccountLabel,
                Icons.Outlined.Delete,
                isDanger = true,
                onClick = { showDeleteDialog = true }
            )
        }
    }

    if (showPinDialog) {
        ChangePinDialog(
            isBiometricEnabled = isBiometricEnabled,
            onRequestBiometricPin = onRequestBiometricPin,
            onShowError = onShowError,
            onDismiss = { showPinDialog = false },
            onConfirm = { oldPin, newPin -> showPinDialog = false; onUpdatePin(oldPin, newPin) }
        )
    }

    if (showEnableBiometricDialog) {
        EnableBiometricDialog(
            onDismiss = { showEnableBiometricDialog = false },
            onShowError = onShowError,
            onConfirm = { pin ->
                showEnableBiometricDialog = false
                onEnableBiometric(pin)
            }
        )
    }

    if (showTotpDialog) {
        UserTwoFactorDialog(
            currentlyEnabled = profile?.mfaEnabled == true,
            accountLabel = profile?.email?.ifBlank { profile.uid } ?: profile?.uid ?: "Member",
            onDismiss = { showTotpDialog = false },
            onEnable = { secret, code ->
                showTotpDialog = false
                onToggleTotp(secret, code, true)
            },
            onDisable = {
                showTotpDialog = false
                onToggleTotp(null, null, false)
            }
        )
    }

    if (showSupportChooser) {
        SupportChooserDialog(
            aiSupportUrl = instantAiSupportUrl,
            onDismiss = { showSupportChooser = false },
            onManualSupport = { showSupportOrReport = "SUPPORT" },
            onOpenAiSupport = { url -> onOpenUrl("Instant AI Support", url) }
        )
    }

    showSupportOrReport?.let { type ->
        SupportOrReportDialog(
            type = type,
            onDismiss = { showSupportOrReport = null },
            onSubmit = { title, desc, tg ->
                showSupportOrReport = null
                onSubmitSupportOrReport(type, title, desc, tg)
            }
        )
    }

    if (showFeedbackDialog) {
        FeedbackDialog(
            onDismiss = { showFeedbackDialog = false },
            onSubmit = { stars, comment -> showFeedbackDialog = false; onSubmitFeedback(stars, comment) }
        )
    }

    if (showDeleteDialog) {
        DeleteAccountConfirmDialog(
            isBiometricEnabled = isBiometricEnabled,
            onRequestBiometricPin = onRequestBiometricPin,
            onShowError = onShowError,
            onDismiss = { showDeleteDialog = false },
            onConfirm = { pin -> showDeleteDialog = false; onDeleteAccount(pin) }
        )
    }

    if (showSwitchAccountDialog) {
        SwitchAccountDialog(
            currentUid = profile?.uid,
            savedAccounts = savedAccounts,
            onDismiss = { showSwitchAccountDialog = false },
            onSwitch = { entry ->
                showSwitchAccountDialog = false
                onSwitchAccount(entry)
            },
            onRemove = { uid -> onRemoveSavedAccount(uid) },
            onAddAccount = {
                showSwitchAccountDialog = false
                onAddAnotherAccount()
            }
        )
    }
}

@Composable
private fun SettingsCompactPillBox(
    label: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    FleearnLuxuryCard(
        cornerRadius = 18.dp,
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 16.dp),
        onClick = onClick,
        modifier = modifier
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, contentDescription = label, tint = FleearnMagentaBright, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(10.dp))
            Text(label, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun SettingsCenterTileBox(
    label: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    FleearnLuxuryCard(
        cornerRadius = 20.dp,
        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 14.dp),
        onClick = onClick,
        modifier = modifier.height(94.dp)
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.fillMaxSize()
        ) {
            Icon(icon, contentDescription = label, tint = FleearnMagentaBright, modifier = Modifier.size(22.dp))
            Spacer(Modifier.height(8.dp))
            Text(label, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, maxLines = 1)
        }
    }
}

@Composable
private fun SettingsTallTileBox(
    title: String,
    subtitle: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    FleearnLuxuryCard(
        cornerRadius = 22.dp,
        contentPadding = PaddingValues(18.dp),
        onClick = onClick,
        modifier = modifier.height(142.dp)
    ) {
        Column(verticalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxSize()) {
            Icon(icon, contentDescription = title, tint = FleearnMagentaBright, modifier = Modifier.size(22.dp))
            Column {
                Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, maxLines = 1)
                Spacer(Modifier.height(4.dp))
                Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2)
            }
        }
    }
}

@Composable
private fun SettingsActionRow(
    label: String,
    icon: ImageVector,
    isDanger: Boolean = false,
    onClick: () -> Unit
) {
    val tint = if (isDanger) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
    FleearnLuxuryCard(
        cornerRadius = 20.dp,
        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 16.dp),
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            Icon(icon, contentDescription = label, tint = tint, modifier = Modifier.size(21.dp))
            Spacer(Modifier.width(14.dp))
            Text(label, style = MaterialTheme.typography.titleMedium, color = tint, modifier = Modifier.weight(1f))
            Icon(Icons.Filled.ChevronRight, contentDescription = null, tint = if (isDanger) tint else MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun ProfileEditSubScreen(
    profile: UserProfile?,
    isLoading: Boolean,
    onBack: () -> Unit,
    onSave: (String, String, Int, String, String?, String?, Uri?) -> Unit
) {
    val ext = LocalFleearnColors.current
    var address by remember(profile) { mutableStateOf(profile?.address.orEmpty()) }
    var gender by remember(profile) { mutableStateOf(profile?.gender.orEmpty().ifBlank { "Male" }) }
    var age by remember(profile) { mutableStateOf(profile?.age?.toString().orEmpty()) }
    var country by remember(profile) { mutableStateOf(profile?.country.orEmpty()) }
    var nid by remember(profile) { mutableStateOf(profile?.nidOrBirthReg.orEmpty()) }
    var father by remember(profile) { mutableStateOf(profile?.fatherName.orEmpty()) }
    var newPhoto by remember { mutableStateOf<Uri?>(null) }
    var showGenderMenu by remember { mutableStateOf(false) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { newPhoto = it }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.navigationBars)
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(bottom = 118.dp)
    ) {
        FleearnBackHeader(
            title = "My account",
            subtitle = "Edit your details",
            onBack = onBack
        )

        FleearnLuxuryCard(
            cornerRadius = 24.dp,
            contentPadding = PaddingValues(18.dp),
            containerColor = MaterialTheme.colorScheme.surface,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .size(88.dp)
                        .clip(CircleShape)
                        .dashedRoundedBorder(
                            color = FleearnMagenta.copy(alpha = 0.72f),
                            cornerRadius = 44.dp,
                            strokeWidth = 1.4.dp
                        )
                        .padding(3.dp)
                        .clip(CircleShape)
                        .clickable {
                            picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        }
                ) {
                    AsyncImage(
                        model = newPhoto ?: profile?.profilePhotoUrl ?: R.drawable.ic_fleearn_brand_logo,
                        contentDescription = "Profile Photo",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize().clip(CircleShape)
                    )
                }
                Spacer(Modifier.height(10.dp))
                FleearnTrackedLabel(
                    text = if (newPhoto == null) "PROFILE PHOTO" else "NEW PHOTO SELECTED",
                    modifier = Modifier.align(Alignment.CenterHorizontally)
                )
            }

            Spacer(Modifier.height(10.dp))
            FleearnTrackedLabel("NAME")
            FleearnDarkInputField(
                value = profile?.name.orEmpty(),
                onValueChange = {},
                placeholder = "Full Name",
                enabled = false
            )

            Spacer(Modifier.height(14.dp))
            FleearnTrackedLabel("MOBILE NUMBER")
            FleearnDarkInputField(
                value = profile?.mobile.orEmpty(),
                onValueChange = {},
                placeholder = "Mobile Number",
                enabled = false
            )

            Spacer(Modifier.height(14.dp))
            FleearnTrackedLabel("EMAIL")
            FleearnDarkInputField(
                value = profile?.email.orEmpty(),
                onValueChange = {},
                placeholder = "Email",
                enabled = false
            )

            Spacer(Modifier.height(14.dp))
            FleearnTrackedLabel("ADDRESS")
            FleearnDarkInputField(
                value = address,
                onValueChange = { address = it },
                placeholder = "City, District"
            )

            Spacer(Modifier.height(14.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(modifier = Modifier.weight(1.2f)) {
                    Column {
                        FleearnTrackedLabel("GENDER")
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = if (ext.isDark) Color(0xFF191115) else MaterialTheme.colorScheme.surface,
                            tonalElevation = 0.dp,
                            border = BorderStroke(1.dp, ext.glassBorder),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 52.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .clickable { showGenderMenu = true }
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = gender,
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Icon(
                                    imageVector = Icons.Outlined.KeyboardArrowDown,
                                    contentDescription = "Select Gender",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                    DropdownMenu(
                        expanded = showGenderMenu,
                        onDismissRequest = { showGenderMenu = false },
                        containerColor = MaterialTheme.colorScheme.surfaceVariant
                    ) {
                        listOf("Male", "Female", "Other").forEach { option ->
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = option,
                                        fontWeight = if (gender == option) FontWeight.Bold else FontWeight.Normal,
                                        color = if (gender == option) FleearnMagentaBright else MaterialTheme.colorScheme.onSurface
                                    )
                                },
                                onClick = {
                                    gender = option
                                    showGenderMenu = false
                                }
                            )
                        }
                    }
                }

                Column(modifier = Modifier.weight(1f)) {
                    FleearnTrackedLabel("AGE")
                    FleearnDarkInputField(
                        value = age,
                        onValueChange = { age = it.filter(Char::isDigit) },
                        placeholder = "18",
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                    )
                }
            }

            Spacer(Modifier.height(14.dp))
            FleearnTrackedLabel("COUNTRY")
            FleearnDarkInputField(
                value = country,
                onValueChange = { country = it },
                placeholder = "Bangladesh"
            )

            Spacer(Modifier.height(14.dp))
            FleearnTrackedLabel("NID / BIRTH REGISTRATION")
            FleearnDarkInputField(
                value = nid,
                onValueChange = { nid = it },
                placeholder = "Optional"
            )

            Spacer(Modifier.height(14.dp))
            FleearnTrackedLabel("FATHER'S NAME")
            FleearnDarkInputField(
                value = father,
                onValueChange = { father = it },
                placeholder = "Father's name"
            )

            Spacer(Modifier.height(20.dp))
            FleearnPrimaryButton(
                text = if (isLoading) "Saving..." else "Save changes",
                enabled = !isLoading,
                onClick = { onSave(address, gender, age.toIntOrNull() ?: 18, country, nid.ifBlank { null }, father.ifBlank { null }, newPhoto) },
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun PlansHubSubScreen(
    profile: UserProfile?,
    isLoading: Boolean,
    appliedPromoValidation: PromoValidationResponse?,
    onValidatePromo: (String) -> Unit,
    onClearPromo: () -> Unit,
    onBack: () -> Unit,
    onPurchase: (PlanTier, String?) -> Unit,
    onRenew: () -> Unit
) {
    val currency = LocalAppCurrency.current
    val ext = LocalFleearnColors.current
    var tab by remember { mutableIntStateOf(0) }
    var selectedCheckoutTier by remember { mutableStateOf<PlanTier?>(null) }
    var promoInput by remember { mutableStateOf("") }
    var pendingPlanPurchase by remember { mutableStateOf<Triple<PlanTier, String?, Double>?>(null) }
    var pendingRenewConfirm by remember { mutableStateOf(false) }
    val isExpired = profile?.planExpired == true ||
        (profile?.activePlan != null && profile.activePlan != PlanTier.NONE && profile.planDaysRemaining <= 0)

    pendingPlanPurchase?.let { (tier, promo, netPay) ->
        AlertDialog(
            onDismissRequest = { pendingPlanPurchase = null },
            title = { Text("Confirm Plan Purchase", fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    "Are you sure you want to buy the ${tier.displayName} plan for ${formatMoney(netPay, currency)} from your wallet balance?"
                )
            },
            confirmButton = {
                FleearnPrimaryButton(
                    text = "Confirm Buy",
                    onClick = {
                        pendingPlanPurchase = null
                        onPurchase(tier, promo)
                    },
                    testTag = "plan_purchase_modal_confirm_btn"
                )
            },
            dismissButton = {
                TextButton(onClick = { pendingPlanPurchase = null }) { Text("Cancel") }
            }
        )
    }

    if (pendingRenewConfirm) {
        val activeTier = profile?.activePlan ?: PlanTier.NONE
        AlertDialog(
            onDismissRequest = { pendingRenewConfirm = false },
            title = { Text("Confirm Plan Renewal", fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    "Are you sure you want to renew your ${activeTier.displayName} plan for ${formatMoney(activeTier.monthlyRenewFeeBdt, currency)}?"
                )
            },
            confirmButton = {
                FleearnPrimaryButton(
                    text = "Confirm Buy",
                    onClick = {
                        pendingRenewConfirm = false
                        onRenew()
                    },
                    testTag = "plan_renew_modal_confirm_btn"
                )
            },
            dismissButton = {
                TextButton(onClick = { pendingRenewConfirm = false }) { Text("Cancel") }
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
            title = "Plan",
            subtitle = "My plan · Discover plans",
            onBack = onBack
        )

        // Segmented Pill Tab Bar
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surfaceVariant,
            tonalElevation = 0.dp,
            border = BorderStroke(1.dp, ext.glassBorder),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(4.dp)
            ) {
                listOf("My plan", "Discover plans").forEachIndexed { idx, label ->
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
                        Box(
                            modifier = Modifier.padding(vertical = 10.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelLarge,
                                color = if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold
                            )
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(14.dp))

        if (tab == 0) {
            val active = profile?.activePlan ?: PlanTier.NONE
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(start = 16.dp, end = 16.dp, bottom = 118.dp)
            ) {
                if (isExpired) {
                    FleearnLuxuryCard(
                        borderColor = MaterialTheme.colorScheme.error.copy(alpha = 0.6f),
                        containerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.25f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 12.dp)
                    ) {
                        Text(
                            text = "Plan expired — Renew now",
                            color = MaterialTheme.colorScheme.error,
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.titleSmall
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = "Your 30-day membership cycle has ended. Renew now to keep withdrawing and enjoying plan features.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                FleearnLuxuryCard(
                    cornerRadius = 24.dp,
                    contentPadding = PaddingValues(20.dp),
                    containerColor = MaterialTheme.colorScheme.surface,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = active.displayName,
                            fontFamily = LocalFleearnFontFamily.current,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Icon(
                            imageVector = Icons.Outlined.Verified,
                            contentDescription = "Active Plan",
                            tint = FleearnMagentaBright,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = when {
                            active == PlanTier.NONE -> "No active membership plan · Open Discover plans to activate"
                            isExpired -> "Plan expired — Renew now · monthly renew fee ${formatMoney(active.monthlyRenewFeeBdt, currency)}"
                            else -> "Renew in ${profile?.planDaysRemaining ?: 0} day(s) · monthly renew fee ${formatMoney(active.monthlyRenewFeeBdt, currency)}"
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (isExpired) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(16.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        active.facilities.forEach { facility ->
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Filled.Check,
                                    contentDescription = null,
                                    tint = FleearnMagentaBright,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(Modifier.width(12.dp))
                                Text(
                                    text = facility.removePrefix("• ").trim(),
                                    style = MaterialTheme.typography.bodyLarge,
                                    fontSize = 13.5.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                    if (active != PlanTier.NONE) {
                        Spacer(Modifier.height(18.dp))
                        FleearnPrimaryButton(
                            text = "Renew (${formatMoney(active.monthlyRenewFeeBdt, currency)})",
                            enabled = !isLoading,
                            onClick = { pendingRenewConfirm = true },
                            modifier = Modifier.fillMaxWidth()
                        )
                    } else {
                        Spacer(Modifier.height(18.dp))
                        FleearnPrimaryButton(
                            text = "Discover plans",
                            onClick = { tab = 1 },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 118.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                items(listOf(PlanTier.BASIC, PlanTier.STANDARD, PlanTier.PREMIUM)) { tier ->
                    val isCurrent = profile?.activePlan == tier && !isExpired
                    val isSelectedForCheckout = selectedCheckoutTier == tier
                    val validDiscount = if (appliedPromoValidation?.valid == true) appliedPromoValidation.discountBdt else 0.0
                    val netPayable = FleearnDomainEngine.applyPromoDiscount(tier.lifetimePriceBdt, validDiscount)

                    FleearnLuxuryCard(
                        cornerRadius = 24.dp,
                        contentPadding = PaddingValues(20.dp),
                        containerColor = MaterialTheme.colorScheme.surface,
                        borderColor = if (isSelectedForCheckout || tier == PlanTier.PREMIUM) FleearnMagenta.copy(alpha = 0.65f) else null,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = tier.displayName,
                                fontFamily = LocalFleearnFontFamily.current,
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold
                            )
                            tier.badgeTag?.let { badge ->
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = FleearnMagenta,
                                    tonalElevation = 0.dp
                                ) {
                                    Text(
                                        text = badge.uppercase(),
                                        color = Color.White,
                                        fontSize = 9.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        letterSpacing = 0.8.sp,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }

                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = formatMoney(tier.lifetimePriceBdt, currency),
                            fontFamily = LocalFleearnFontFamily.current,
                            fontSize = 26.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = "Renew ${formatMoney(tier.monthlyRenewFeeBdt, currency)} monthly",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        Spacer(Modifier.height(14.dp))
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            tier.facilities.forEach { f ->
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Filled.Check,
                                        contentDescription = null,
                                        tint = FleearnMagentaBright,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Spacer(Modifier.width(10.dp))
                                    Text(
                                        text = f.removePrefix("• ").trim(),
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontSize = 13.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }

                        Spacer(Modifier.height(18.dp))
                        if (isSelectedForCheckout && !isCurrent) {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                border = BorderStroke(1.dp, ext.glassBorder),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Text(
                                        text = "Have a Promo Code?",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        OutlinedTextField(
                                            value = promoInput,
                                            onValueChange = { promoInput = it.uppercase() },
                                            label = { Text("Promo Code (Optional)") },
                                            singleLine = true,
                                            modifier = Modifier
                                                .weight(1f)
                                                .testTag("plan_promo_input")
                                        )
                                        OutlinedButton(
                                            onClick = { onValidatePromo(promoInput.trim()) },
                                            enabled = !isLoading && promoInput.isNotBlank(),
                                            modifier = Modifier.heightIn(min = 48.dp)
                                        ) {
                                            Text("Apply")
                                        }
                                    }
                                    if (appliedPromoValidation != null) {
                                        val isValid = appliedPromoValidation.valid
                                        Text(
                                            text = if (isValid) {
                                                "Applied '${appliedPromoValidation.code}' · Discount -${formatMoney(appliedPromoValidation.discountBdt, currency)}"
                                            } else {
                                                appliedPromoValidation.message ?: "Invalid or inactive promo code."
                                            },
                                            color = if (isValid) ext.profitGreen else MaterialTheme.colorScheme.error,
                                            style = MaterialTheme.typography.bodySmall,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text("Net Payable:", fontWeight = FontWeight.SemiBold)
                                        Text(
                                            text = formatMoney(netPayable, currency),
                                            fontWeight = FontWeight.ExtraBold,
                                            color = FleearnMagentaBright
                                        )
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        OutlinedButton(
                                            onClick = {
                                                selectedCheckoutTier = null
                                                promoInput = ""
                                                onClearPromo()
                                            },
                                            modifier = Modifier
                                                .weight(1f)
                                                .heightIn(min = 48.dp)
                                        ) {
                                            Text("Cancel")
                                        }
                                        FleearnPrimaryButton(
                                            text = "Confirm (${formatMoney(netPayable, currency)})",
                                            enabled = !isLoading,
                                            onClick = {
                                                val appliedCode = appliedPromoValidation
                                                    ?.takeIf { it.valid }
                                                    ?.code
                                                    ?: promoInput.trim().takeIf { it.isNotEmpty() }
                                                pendingPlanPurchase = Triple(tier, appliedCode, netPayable)
                                            },
                                            modifier = Modifier.weight(1.4f),
                                            testTag = "confirm_plan_purchase_btn"
                                        )
                                    }
                                }
                            }
                        } else {
                            FleearnPrimaryButton(
                                text = when {
                                    isCurrent -> "Active"
                                    profile?.activePlan == tier && isExpired -> "Renew / Upgrade"
                                    else -> "Select Plan"
                                },
                                enabled = !isLoading && !isCurrent,
                                onClick = {
                                    selectedCheckoutTier = tier
                                    promoInput = ""
                                    onClearPromo()
                                },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TransactionHistorySubScreen(
    transactions: List<TransactionRecord>,
    onBack: () -> Unit
) {
    val strings = LocalFleearnStrings.current
    val currency = LocalAppCurrency.current
    val ext = LocalFleearnColors.current
    val sortedTransactions = remember(transactions) {
        transactions.sortedWith(
            compareByDescending<TransactionRecord> { it.createdAtMs }
                .thenByDescending { it.createdAtIso }
        )
    }
    Column(modifier = Modifier.fillMaxSize()) {
        FleearnBackHeader(
            title = strings.transactionHistoryTitle,
            subtitle = "Chronological wallet ledger (${sortedTransactions.size})",
            onBack = onBack
        )
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 118.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (sortedTransactions.isEmpty()) {
                item {
                    DashedEmptyStateCard(
                        icon = Icons.Outlined.ReceiptLong,
                        title = "No transactions recorded yet",
                        subtitle = "Your deposits, withdrawals, transfers, and rewards appear here in real time."
                    )
                }
            }
            items(sortedTransactions, key = { it.id }) { tx ->
                val normalizedStatus = tx.status.ifBlank { "COMPLETED" }.uppercase()
                val statusColor = when (normalizedStatus) {
                    "COMPLETED", "APPROVED", "SUCCESS" -> ext.profitGreen
                    "PENDING", "PROCESSING" -> ext.warningAmber
                    "REJECTED", "FAILED", "LOCKED", "CANCELLED" -> MaterialTheme.colorScheme.error
                    else -> FleearnMagentaBright
                }
                FleearnLuxuryCard(
                    cornerRadius = 20.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("tx_item_${tx.id}")
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Top
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = tx.title,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(Modifier.height(3.dp))
                            Text(
                                text = "${tx.type.replace('_', ' ')} · ${tx.createdAtIso.replace('T', ' ').take(16)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (tx.feeBdt > 0.0 || !tx.refId.isNullOrBlank()) {
                                Spacer(Modifier.height(3.dp))
                                val extraMeta = buildList {
                                    if (tx.feeBdt > 0.0) add("Fee: ${formatMoney(tx.feeBdt, currency)}")
                                    if (!tx.refId.isNullOrBlank()) add("Ref: ${tx.refId}")
                                }.joinToString(" · ")
                                Text(
                                    text = extraMeta,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = "${if (tx.isCredit) "+" else "-"}${formatMoney(tx.amountBdt, currency)}",
                                color = if (tx.isCredit) ext.profitGreen else MaterialTheme.colorScheme.error,
                                fontFamily = LocalFleearnFontFamily.current,
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp
                            )
                            Spacer(Modifier.height(4.dp))
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = statusColor.copy(alpha = 0.14f),
                                border = BorderStroke(1.dp, statusColor.copy(alpha = 0.4f))
                            ) {
                                Text(
                                    text = normalizedStatus,
                                    color = statusColor,
                                    fontSize = 9.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 0.5.sp,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AccessibilitySubScreen(
    profile: UserProfile?,
    preferences: UserAppPreferences,
    audioTracks: List<AudioTrackItem>,
    onBack: () -> Unit,
    onSetThemeDark: (Boolean) -> Unit,
    onSetLanguage: (String) -> Unit,
    onSetCurrency: (String) -> Unit,
    onSetPremiumCustomization: (String, String) -> Unit,
    onSetCustomFont: (String) -> Unit,
    onSetBgmSettings: (Boolean, AudioTrackItem?) -> Unit,
    onSelectCallerTune: (AudioTrackItem?) -> Unit,
    onUpgradeToPremiumClick: () -> Unit = {}
) {
    val strings = LocalFleearnStrings.current
    val ext = LocalFleearnColors.current
    val isExpired = profile?.planExpired == true ||
        (profile?.activePlan != null && profile.activePlan != PlanTier.NONE && profile.planDaysRemaining <= 0)
    val isPremium = profile?.activePlan == PlanTier.PREMIUM && !isExpired
    var showLanguageDropdown by remember { mutableStateOf(false) }
    var showCurrencyDropdown by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.navigationBars)
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(bottom = 118.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        FleearnBackHeader(
            title = strings.accessibilityTitle,
            subtitle = "Theme, language, currency & fonts",
            onBack = onBack
        )

        // THEME card
        FleearnLuxuryCard(
            cornerRadius = 22.dp,
            contentPadding = PaddingValues(18.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
        ) {
            FleearnTrackedLabel(strings.themeLabel)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                ThemeChoiceBox(
                    label = strings.lightLabel,
                    icon = Icons.Outlined.WbSunny,
                    selected = !preferences.isDarkTheme,
                    onClick = { onSetThemeDark(false) },
                    modifier = Modifier.weight(1f)
                )
                ThemeChoiceBox(
                    label = strings.darkLabel,
                    icon = Icons.Outlined.DarkMode,
                    selected = preferences.isDarkTheme,
                    onClick = { onSetThemeDark(true) },
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // LANGUAGE card
        FleearnLuxuryCard(
            cornerRadius = 22.dp,
            contentPadding = PaddingValues(18.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
        ) {
            FleearnTrackedLabel(strings.languageLabel)
            Box {
                val activeLang = AppLanguage.fromCode(preferences.languageCode)
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = if (ext.isDark) Color(0xFF191115) else MaterialTheme.colorScheme.surface,
                    tonalElevation = 0.dp,
                    border = BorderStroke(1.dp, ext.glassBorder),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 52.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .clickable { showLanguageDropdown = true }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(activeLang.displayName, style = MaterialTheme.typography.bodyLarge)
                        Icon(
                            imageVector = Icons.Outlined.KeyboardArrowDown,
                            contentDescription = "Choose Language",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
                DropdownMenu(
                    expanded = showLanguageDropdown,
                    onDismissRequest = { showLanguageDropdown = false },
                    containerColor = MaterialTheme.colorScheme.surfaceVariant
                ) {
                    AppLanguage.entries.forEach { lang ->
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = lang.displayName,
                                    fontWeight = if (preferences.languageCode == lang.code) FontWeight.Bold else FontWeight.Normal,
                                    color = if (preferences.languageCode == lang.code) FleearnMagentaBright else MaterialTheme.colorScheme.onSurface
                                )
                            },
                            onClick = {
                                showLanguageDropdown = false
                                onSetLanguage(lang.code)
                            }
                        )
                    }
                }
            }
        }

        // CURRENCY card
        FleearnLuxuryCard(
            cornerRadius = 22.dp,
            contentPadding = PaddingValues(18.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
        ) {
            FleearnTrackedLabel(strings.currencyLabel)
            Box {
                val cur = AppCurrency.fromCode(preferences.currencyCode)
                fun currencyLabel(c: AppCurrency): String = when (c) {
                    AppCurrency.FSD -> "FSD (default) · 1 FSD = 130 BDT"
                    AppCurrency.USD -> "USD ($) · 1 USD = 130 BDT"
                    AppCurrency.BDT -> "BDT (৳) · 130 BDT = 1 FSD"
                }
                val label = currencyLabel(cur)
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = if (ext.isDark) Color(0xFF191115) else MaterialTheme.colorScheme.surface,
                    tonalElevation = 0.dp,
                    border = BorderStroke(1.dp, ext.glassBorder),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 52.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .clickable { showCurrencyDropdown = true }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(label, style = MaterialTheme.typography.bodyLarge)
                        Icon(
                            imageVector = Icons.Outlined.KeyboardArrowDown,
                            contentDescription = "Choose Currency",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
                DropdownMenu(
                    expanded = showCurrencyDropdown,
                    onDismissRequest = { showCurrencyDropdown = false },
                    containerColor = MaterialTheme.colorScheme.surfaceVariant
                ) {
                    AppCurrency.entries.forEach { option ->
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = currencyLabel(option),
                                    fontWeight = if (cur == option) FontWeight.Bold else FontWeight.Normal,
                                    color = if (cur == option) FleearnMagentaBright else MaterialTheme.colorScheme.onSurface
                                )
                            },
                            onClick = {
                                showCurrencyDropdown = false
                                onSetCurrency(option.code)
                            }
                        )
                    }
                }
            }
        }

        // Background Music & Caller Tune (Premium Feature)
        val bgmTracks = remember(audioTracks) {
            audioTracks.filter { it.category.equals("BGM", true) || it.category.equals("BOTH", true) }
        }
        val callerTuneTracks = remember(audioTracks) {
            audioTracks.filter { it.category.equals("CALLER_TUNE", true) || it.category.equals("BOTH", true) }
        }
        var showBgmMenu by remember { mutableStateOf(false) }
        var showCallerTuneMenu by remember { mutableStateOf(false) }

        FleearnLuxuryCard(
            cornerRadius = 22.dp,
            contentPadding = PaddingValues(18.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .testTag("settings_premium_audio_card")
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    FleearnTrackedLabel("BACKGROUND MUSIC & CALLER TUNE")
                    Text(
                        text = if (isPremium) "Unlocked for Premium members" else "Premium plan required for Background Music & Caller Tune",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Surface(
                    shape = RoundedCornerShape(50),
                    color = if (isPremium) ext.softAccentBg else MaterialTheme.colorScheme.surfaceVariant
                ) {
                    Text(
                        text = if (isPremium) "PREMIUM" else "LOCKED",
                        color = if (isPremium) FleearnMagentaBright else MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Background Music", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    Text(
                        text = preferences.selectedBgmTitle?.takeIf { it.isNotBlank() } ?: if (bgmTracks.isEmpty()) "No songs uploaded yet" else "Select a track below",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = isPremium && preferences.bgmEnabled,
                    onCheckedChange = { enabled ->
                        if (!isPremium) {
                            onUpgradeToPremiumClick()
                        } else {
                            val chosen = bgmTracks.firstOrNull { it.audioUrl == preferences.selectedBgmUrl } ?: bgmTracks.firstOrNull()
                            onSetBgmSettings(enabled, chosen)
                        }
                    },
                    modifier = Modifier.testTag("settings_bgm_switch")
                )
            }
            Spacer(Modifier.height(8.dp))
            Box {
                OutlinedButton(
                    onClick = {
                        if (!isPremium) onUpgradeToPremiumClick() else showBgmMenu = true
                    },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                ) {
                    Icon(Icons.Outlined.MusicNote, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = if (!isPremium) "Upgrade to Premium for BGM" else "Choose BGM Song (${bgmTracks.size})",
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                DropdownMenu(expanded = showBgmMenu, onDismissRequest = { showBgmMenu = false }) {
                    if (bgmTracks.isEmpty()) {
                        DropdownMenuItem(text = { Text("No BGM tracks uploaded by Admin") }, onClick = { showBgmMenu = false })
                    } else {
                        bgmTracks.forEach { track ->
                            DropdownMenuItem(
                                text = { Text(track.title) },
                                onClick = {
                                    showBgmMenu = false
                                    onSetBgmSettings(true, track)
                                }
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            HorizontalDivider(color = ext.glassBorder)
            Spacer(Modifier.height(12.dp))
            val activeCallerTrack = callerTuneTracks.firstOrNull { it.audioUrl == profile?.callerTuneUrl }
            Text("Caller Tune", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            Text(
                text = activeCallerTrack?.title ?: if (!profile?.callerTuneUrl.isNullOrBlank()) "Custom Caller Tune Active" else "Off (None)",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(8.dp))
            Box {
                OutlinedButton(
                    onClick = {
                        if (!isPremium) onUpgradeToPremiumClick() else showCallerTuneMenu = true
                    },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                ) {
                    Icon(Icons.Outlined.RingVolume, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = if (!isPremium) "Upgrade to Premium for Caller Tune" else "Set Caller Tune (${callerTuneTracks.size})",
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                DropdownMenu(expanded = showCallerTuneMenu, onDismissRequest = { showCallerTuneMenu = false }) {
                    DropdownMenuItem(
                        text = { Text("None / Turn Off") },
                        onClick = {
                            showCallerTuneMenu = false
                            onSelectCallerTune(null)
                        }
                    )
                    callerTuneTracks.forEach { track ->
                        DropdownMenuItem(
                            text = { Text(track.title) },
                            onClick = {
                                showCallerTuneMenu = false
                                onSelectCallerTune(track)
                            }
                        )
                    }
                }
            }
        }

        // Custom App Icons (Premium Feature)
        val activeIconKey = remember(preferences.customIconStyle) {
            AppIconSwitcher.options.firstOrNull {
                it.key.equals(preferences.customIconStyle, ignoreCase = true)
            }?.key ?: "Classic"
        }
        FleearnLuxuryCard(
            cornerRadius = 22.dp,
            contentPadding = PaddingValues(18.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .testTag("settings_custom_app_icons_card")
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    FleearnTrackedLabel("CUSTOM APP ICON")
                    Text(
                        text = if (isPremium) {
                            "Tap any logo to change your home screen icon"
                        } else {
                            "Premium plan required to unlock 6 custom logos"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(Modifier.width(8.dp))
                Surface(
                    shape = RoundedCornerShape(50),
                    color = if (isPremium) ext.softAccentBg else MaterialTheme.colorScheme.surfaceVariant,
                    tonalElevation = 0.dp
                ) {
                    Text(
                        text = when {
                            isPremium -> "UNLOCKED"
                            profile?.activePlan == PlanTier.PREMIUM && isExpired -> "EXPIRED"
                            else -> "PREMIUM"
                        },
                        color = if (isPremium) FleearnMagentaBright else MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.7.sp,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }
            Spacer(Modifier.height(14.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                AppIconSwitcher.options.forEach { option ->
                    val isSelected = activeIconKey.equals(option.key, ignoreCase = true)
                    val isLocked = option.premiumOnly && !isPremium
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .width(68.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .clickable {
                                if (isLocked) {
                                    onUpgradeToPremiumClick()
                                } else {
                                    onSetPremiumCustomization(option.key, preferences.customGraphicsMode)
                                }
                            }
                            .padding(vertical = 4.dp)
                            .testTag("app_icon_option_${option.key.lowercase()}")
                    ) {
                        Box(
                            modifier = Modifier.size(58.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Image(
                                painter = painterResource(id = option.previewResId),
                                contentDescription = "${option.label} App Icon",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(56.dp)
                                    .clip(RoundedCornerShape(16.dp))
                                    .border(
                                        width = if (isSelected) 2.5.dp else 1.dp,
                                        color = if (isSelected) FleearnMagentaBright else ext.glassBorder,
                                        shape = RoundedCornerShape(16.dp)
                                    )
                            )
                            if (isSelected) {
                                Surface(
                                    shape = CircleShape,
                                    color = FleearnMagenta,
                                    modifier = Modifier
                                        .align(Alignment.BottomEnd)
                                        .size(20.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Filled.Check,
                                            contentDescription = "Selected",
                                            tint = Color.White,
                                            modifier = Modifier.size(12.dp)
                                        )
                                    }
                                }
                            } else if (isLocked) {
                                Surface(
                                    shape = CircleShape,
                                    color = Color.Black.copy(alpha = 0.72f),
                                    modifier = Modifier
                                        .align(Alignment.BottomEnd)
                                        .size(20.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Outlined.Lock,
                                            contentDescription = "Premium Locked",
                                            tint = Color.White,
                                            modifier = Modifier.size(11.dp)
                                        )
                                    }
                                }
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = option.label,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            color = if (isSelected) FleearnMagentaBright else MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        }

        // Graphics (5 Color Themes - Premium Feature, Obsidian Default)
        FleearnLuxuryCard(
            cornerRadius = 22.dp,
            contentPadding = PaddingValues(18.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Graphics", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = if (isPremium) "Unlocked · ${AppGraphicsTheme.fromKey(preferences.customGraphicsMode).label}" else "Main graphics default · Extra colors require Premium",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Surface(
                    shape = RoundedCornerShape(50),
                    color = if (isPremium) ext.profitGreen.copy(alpha = 0.16f) else ext.softAccentBg,
                    border = BorderStroke(1.dp, if (isPremium) ext.profitGreen.copy(alpha = 0.4f) else FleearnMagenta.copy(alpha = 0.4f))
                ) {
                    Text(
                        text = if (isPremium) "PREMIUM" else "LOCKED",
                        color = if (isPremium) ext.profitGreen else FleearnMagentaBright,
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.7.sp,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }
            Spacer(Modifier.height(14.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                AppGraphicsTheme.entries.forEach { gfx ->
                    val isDefault = gfx == AppGraphicsTheme.OBSIDIAN
                    val isSelected = AppGraphicsTheme.fromKey(preferences.customGraphicsMode) == gfx
                    val isLocked = !isDefault && !isPremium
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = if (isSelected) ext.softAccentBg else MaterialTheme.colorScheme.surface,
                        border = BorderStroke(
                            width = if (isSelected) 2.dp else 1.dp,
                            color = if (isSelected) gfx.previewAccent else ext.glassBorder
                        ),
                        modifier = Modifier
                            .width(106.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .clickable {
                                if (isLocked) {
                                    onUpgradeToPremiumClick()
                                } else {
                                    onSetPremiumCustomization(preferences.customIconStyle, gfx.key)
                                }
                            }
                            .testTag("graphics_option_${gfx.key.lowercase().replace(" ", "_")}")
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.padding(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(CircleShape)
                                    .background(gfx.previewBg)
                                    .border(3.dp, gfx.previewAccent, CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                if (isSelected) {
                                    Icon(Icons.Filled.Check, contentDescription = "Selected", tint = gfx.previewAccent, modifier = Modifier.size(16.dp))
                                } else if (isLocked) {
                                    Icon(Icons.Outlined.Lock, contentDescription = "Locked", tint = Color.White, modifier = Modifier.size(14.dp))
                                }
                            }
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = gfx.label,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                color = if (isSelected) gfx.previewAccent else MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            }
        }

        // Custom Font (Roboto Default + 5 English + 5 Bangla + Device Font — Premium Gated)
        val activeFontOption = remember(preferences.customFontStyle, isPremium) {
            if (isPremium) AppFontOption.fromKey(preferences.customFontStyle) else AppFontOption.ROBOTO
        }
        val defaultAndSystemFonts = remember {
            listOf(AppFontOption.ROBOTO, AppFontOption.DEVICE)
        }
        val englishFonts = remember {
            AppFontOption.entries.filter { it.category == "ENGLISH" }
        }
        val banglaFonts = remember {
            AppFontOption.entries.filter { it.category == "BANGLA" }
        }

        FleearnLuxuryCard(
            cornerRadius = 22.dp,
            contentPadding = PaddingValues(18.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .testTag("settings_custom_font_card")
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    FleearnTrackedLabel("CUSTOM FONT")
                    Text(
                        text = if (isPremium) {
                            "Active: ${activeFontOption.label} · 5 English, 5 Bangla & Device Font unlocked"
                        } else {
                            "Roboto runs by default · Premium unlocks 10 Bangla/English & Device fonts"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(Modifier.width(8.dp))
                Surface(
                    shape = RoundedCornerShape(50),
                    color = if (isPremium) ext.profitGreen.copy(alpha = 0.16f) else ext.softAccentBg,
                    border = BorderStroke(1.dp, if (isPremium) ext.profitGreen.copy(alpha = 0.4f) else FleearnMagenta.copy(alpha = 0.4f))
                ) {
                    Text(
                        text = when {
                            isPremium -> "UNLOCKED"
                            profile?.activePlan == PlanTier.PREMIUM && isExpired -> "EXPIRED"
                            else -> "PREMIUM"
                        },
                        color = if (isPremium) ext.profitGreen else FleearnMagentaBright,
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.7.sp,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            Spacer(Modifier.height(14.dp))
            Text(
                text = "Default & Device",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                defaultAndSystemFonts.forEach { fontOpt ->
                    FontChoiceChipCard(
                        option = fontOpt,
                        isSelected = activeFontOption == fontOpt,
                        isLocked = fontOpt.premiumOnly && !isPremium,
                        onClick = {
                            if (fontOpt.premiumOnly && !isPremium) {
                                onUpgradeToPremiumClick()
                            } else {
                                onSetCustomFont(fontOpt.key)
                            }
                        },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            Spacer(Modifier.height(14.dp))
            Text(
                text = "English Fonts (5)",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                englishFonts.forEach { fontOpt ->
                    FontChoiceChipCard(
                        option = fontOpt,
                        isSelected = activeFontOption == fontOpt,
                        isLocked = fontOpt.premiumOnly && !isPremium,
                        onClick = {
                            if (fontOpt.premiumOnly && !isPremium) {
                                onUpgradeToPremiumClick()
                            } else {
                                onSetCustomFont(fontOpt.key)
                            }
                        },
                        modifier = Modifier.width(126.dp)
                    )
                }
            }

            Spacer(Modifier.height(14.dp))
            Text(
                text = "Bangla Fonts (5)",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                banglaFonts.forEach { fontOpt ->
                    FontChoiceChipCard(
                        option = fontOpt,
                        isSelected = activeFontOption == fontOpt,
                        isLocked = fontOpt.premiumOnly && !isPremium,
                        onClick = {
                            if (fontOpt.premiumOnly && !isPremium) {
                                onUpgradeToPremiumClick()
                            } else {
                                onSetCustomFont(fontOpt.key)
                            }
                        },
                        modifier = Modifier.width(134.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun FontChoiceChipCard(
    option: AppFontOption,
    isSelected: Boolean,
    isLocked: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = LocalFleearnColors.current
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = if (isSelected) ext.softAccentBg else MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            width = if (isSelected) 2.dp else 1.dp,
            color = if (isSelected) FleearnMagentaBright else ext.glassBorder
        ),
        modifier = modifier
            .heightIn(min = 78.dp)
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .testTag("font_option_${option.key.lowercase().replace(" ", "_")}")
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = option.sampleText,
                    fontFamily = option.fontFamily,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (isSelected) FleearnMagentaBright else MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.width(4.dp))
                when {
                    isSelected -> Icon(
                        imageVector = Icons.Filled.Check,
                        contentDescription = "Selected Font",
                        tint = FleearnMagentaBright,
                        modifier = Modifier.size(15.dp)
                    )
                    isLocked -> Icon(
                        imageVector = Icons.Outlined.Lock,
                        contentDescription = "Premium Locked",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(14.dp)
                    )
                }
            }
            Spacer(Modifier.height(6.dp))
            Text(
                text = option.label,
                fontFamily = option.fontFamily,
                fontSize = 11.5.sp,
                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                color = if (isSelected) FleearnMagentaBright else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun ThemeChoiceBox(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = LocalFleearnColors.current
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = if (selected) ext.softAccentBg else if (ext.isDark) Color(0xFF191115) else MaterialTheme.colorScheme.surface,
        tonalElevation = 0.dp,
        border = BorderStroke(1.dp, if (selected) FleearnMagenta else ext.glassBorder),
        modifier = modifier
            .heightIn(min = 52.dp)
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (selected) FleearnMagentaBright else MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.width(10.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.titleMedium,
                color = if (selected) FleearnMagentaBright else MaterialTheme.colorScheme.onSurface,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
            )
        }
    }
}

@Composable
private fun AccessibilityFeatureRowCard(
    title: String,
    subtitle: String,
    isLocked: Boolean,
    onClick: () -> Unit
) {
    FleearnLuxuryCard(
        cornerRadius = 22.dp,
        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 16.dp),
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Outlined.Palette,
                contentDescription = title,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(21.dp)
            )
            Spacer(Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (isLocked) {
                Icon(
                    imageVector = Icons.Outlined.Lock,
                    contentDescription = "Locked",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
private fun EnableBiometricDialog(
    onDismiss: () -> Unit,
    onShowError: (String) -> Unit,
    onConfirm: (pin: String) -> Unit
) {
    val context = LocalContext.current
    var pin by remember { mutableStateOf("") }
    var isPinKeypadActive by remember { mutableStateOf(true) }

    val launchFingerprintPrompt: () -> Unit = {
        isPinKeypadActive = false
        BiometricAuthManager.authenticate(
            context = context,
            title = "Enable Biometric Login",
            subtitle = "Scan your fingerprint to verify and enable biometric login",
            onSuccess = { onConfirm(pin) },
            onError = onShowError
        )
    }

    FleearnPinCapableDialog(
        onDismissRequest = onDismiss,
        pinKeyboardVisible = isPinKeypadActive,
        onDismissPinKeyboard = { isPinKeypadActive = false },
        onPinDigit = { digit -> if (pin.length < 6) pin += digit },
        onPinDelete = { if (pin.isNotEmpty()) pin = pin.dropLast(1) },
        onPinNext = {
            if (pin.length == 6) {
                launchFingerprintPrompt()
            } else {
                isPinKeypadActive = false
            }
        },
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Outlined.Fingerprint, contentDescription = null, tint = FleearnMagentaBright)
                Text("Enable Biometric Login")
            }
        },
        confirmButton = {
            FleearnPrimaryButton(
                text = "Scan Fingerprint",
                enabled = pin.length == 6,
                onClick = launchFingerprintPrompt,
                testTag = "enable_biometric_confirm_btn"
            )
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    ) {
        Text(
            text = "Enter your current 6-digit PIN and scan your fingerprint to enable Premium Biometric Login & PIN Bypass.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        FleearnPinInputField(
            value = pin,
            placeholder = "6-digit PIN",
            label = "Current 6-Digit PIN",
            outlinedStyle = true,
            isActive = isPinKeypadActive,
            onActivate = { isPinKeypadActive = true },
            testTag = "enable_biometric_pin_input"
        )
    }
}

@Composable
private fun ChangePinDialog(
    isBiometricEnabled: Boolean = false,
    onRequestBiometricPin: () -> String? = { null },
    onShowError: (String) -> Unit = {},
    onDismiss: () -> Unit,
    onConfirm: (String, String) -> Unit
) {
    val context = LocalContext.current
    var oldPin by remember { mutableStateOf("") }
    var newPin by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf("") }
    var activeField by remember { mutableIntStateOf(1) } // 1 = old, 2 = new, 3 = confirm, 0 = hidden
    val canSubmit = oldPin.length == 6 && newPin.length == 6 && newPin == confirm
    val canUseBiometric = isBiometricEnabled && BiometricAuthManager.isAvailable(context)

    FleearnPinCapableDialog(
        onDismissRequest = onDismiss,
        pinKeyboardVisible = activeField != 0,
        onDismissPinKeyboard = { activeField = 0 },
        onPinDigit = { digit ->
            when (activeField) {
                1 -> if (oldPin.length < 6) oldPin += digit
                2 -> if (newPin.length < 6) newPin += digit
                3 -> if (confirm.length < 6) confirm += digit
            }
        },
        onPinDelete = {
            when (activeField) {
                1 -> if (oldPin.isNotEmpty()) oldPin = oldPin.dropLast(1)
                2 -> if (newPin.isNotEmpty()) newPin = newPin.dropLast(1)
                3 -> if (confirm.isNotEmpty()) confirm = confirm.dropLast(1)
            }
        },
        onPinNext = {
            when (activeField) {
                1 -> activeField = 2
                2 -> activeField = 3
                3 -> {
                    activeField = 0
                    if (canSubmit) onConfirm(oldPin, newPin)
                }
            }
        },
        title = { Text("Update 6-Digit PIN") },
        confirmButton = {
            FleearnPrimaryButton("Update", enabled = canSubmit, onClick = { onConfirm(oldPin, newPin) })
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    ) {
        FleearnPinInputField(
            value = oldPin,
            placeholder = "Old 6-digit PIN",
            label = "Old PIN",
            outlinedStyle = true,
            isActive = activeField == 1,
            onActivate = { activeField = 1 },
            testTag = "change_pin_old_input"
        )
        if (canUseBiometric) {
            OutlinedButton(
                onClick = {
                    activeField = 0
                    BiometricAuthManager.authenticate(
                        context = context,
                        title = "Verify Old PIN",
                        subtitle = "Scan your fingerprint to auto-fill your old PIN",
                        onSuccess = {
                            val unlocked = onRequestBiometricPin()
                            if (unlocked != null) {
                                oldPin = unlocked
                                activeField = 2
                            }
                        },
                        onError = onShowError
                    )
                },
                border = BorderStroke(1.dp, FleearnMagenta.copy(alpha = 0.65f)),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("change_pin_biometric_btn")
            ) {
                Icon(Icons.Outlined.Fingerprint, contentDescription = null, tint = FleearnMagentaBright, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Fill Old PIN via Fingerprint", color = FleearnMagentaBright, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
            }
        }
        FleearnPinInputField(
            value = newPin,
            placeholder = "New 6-digit PIN",
            label = "New PIN",
            outlinedStyle = true,
            isActive = activeField == 2,
            onActivate = { activeField = 2 },
            testTag = "change_pin_new_input"
        )
        FleearnPinInputField(
            value = confirm,
            placeholder = "Confirm new PIN",
            label = "Confirm New PIN",
            outlinedStyle = true,
            isError = confirm.length == 6 && confirm != newPin,
            isActive = activeField == 3,
            onActivate = { activeField = 3 },
            testTag = "change_pin_confirm_input"
        )
    }
}

@Composable
private fun UserTwoFactorDialog(
    currentlyEnabled: Boolean,
    accountLabel: String,
    onDismiss: () -> Unit,
    onEnable: (secretBase32: String, code: String) -> Unit,
    onDisable: () -> Unit
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val ext = LocalFleearnColors.current
    val secretBase32 = remember { TotpManager.generateBase32Secret() }
    val otpAuthUri = remember(secretBase32, accountLabel) {
        TotpManager.buildOtpAuthUri(uid = accountLabel, secretBase32 = secretBase32)
    }
    var code by remember { mutableStateOf("") }
    var copiedNotice by remember { mutableStateOf(false) }
    var localError by remember { mutableStateOf<String?>(null) }
    var remainingSecs by remember { mutableIntStateOf(TotpManager.remainingSecondsInStep()) }

    LaunchedEffect(currentlyEnabled) {
        while (!currentlyEnabled) {
            remainingSecs = TotpManager.remainingSecondsInStep()
            delay(1000L)
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                if (currentlyEnabled) "Google Authenticator 2FA" else "Enable Google Authenticator",
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            if (currentlyEnabled) {
                Text(
                    "Two-factor authentication is currently active on your account. Turn it off if you prefer signing in with your UID and PIN only.",
                    style = MaterialTheme.typography.bodyMedium
                )
            } else {
                Column(
                    modifier = Modifier
                        .verticalScroll(rememberScrollState())
                        .imePadding(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        "Scan the QR code or copy the setup key into Google Authenticator, then enter the 6-digit code to enable 2FA.",
                        style = MaterialTheme.typography.bodySmall,
                        textAlign = TextAlign.Center
                    )
                    TotpQrCodeCanvas(otpAuthUri = otpAuthUri)
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        border = BorderStroke(1.dp, ext.glassBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            Text("SETUP KEY", style = MaterialTheme.typography.labelSmall, color = FleearnMagentaBright)
                            Text(secretBase32, fontFamily = LocalFleearnFontFamily.current, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                            Spacer(Modifier.height(6.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(
                                    onClick = {
                                        clipboard.setText(AnnotatedString(secretBase32))
                                        copiedNotice = true
                                    },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text(if (copiedNotice) "Copied" else "Copy Key", fontSize = 12.sp)
                                }
                                OutlinedButton(
                                    onClick = {
                                        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, otpAuthUri.toUri())) }
                                    },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("Open App", fontSize = 12.sp)
                                }
                            }
                        }
                    }
                    LinearProgressIndicator(
                        progress = { remainingSecs / 30f },
                        color = FleearnMagentaBright,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = code,
                        onValueChange = {
                            if (it.length <= 6) {
                                code = it.filter(Char::isDigit)
                                localError = null
                            }
                        },
                        label = { Text("6-Digit Code") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    localError?.let {
                        Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        },
        confirmButton = {
            if (currentlyEnabled) {
                FleearnPrimaryButton("Disable 2FA", onClick = onDisable)
            } else {
                FleearnPrimaryButton(
                    "Verify & Enable",
                    enabled = code.length == 6,
                    onClick = {
                        if (TotpManager.verifyTotp(secretBase32, code)) {
                            onEnable(secretBase32, code)
                        } else {
                            localError = "Code did not match. Check Google Authenticator and retry."
                        }
                    }
                )
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Close") } }
    )
}

@Composable
private fun SupportOrReportDialog(type: String, onDismiss: () -> Unit, onSubmit: (String, String, String) -> Unit) {
    var title by remember { mutableStateOf("") }
    var desc by remember { mutableStateOf("") }
    var tg by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (type == "SUPPORT") "Submit Support Ticket" else "Submit Report") },
        text = {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .imePadding(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Title") })
                OutlinedTextField(value = desc, onValueChange = { desc = it }, label = { Text("Description") })
                OutlinedTextField(value = tg, onValueChange = { tg = it }, label = { Text("Telegram Username (Optional, @username)") })
            }
        },
        confirmButton = {
            FleearnPrimaryButton("Submit Ticket", enabled = title.isNotBlank() && desc.isNotBlank(), onClick = { onSubmit(title.trim(), desc.trim(), tg.trim()) })
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun FeedbackDialog(onDismiss: () -> Unit, onSubmit: (Int, String) -> Unit) {
    var stars by remember { mutableIntStateOf(5) }
    var comment by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Rate Fleearn") },
        text = {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .imePadding(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(horizontalArrangement = Arrangement.Center, modifier = Modifier.fillMaxWidth()) {
                    (1..5).forEach { s ->
                        IconButton(onClick = { stars = s }) {
                            Icon(Icons.Filled.Star, contentDescription = "$s Stars", tint = if (s <= stars) LocalFleearnColors.current.goldAccent else MaterialTheme.colorScheme.outline)
                        }
                    }
                }
                OutlinedTextField(value = comment, onValueChange = { comment = it }, label = { Text("Comment (Optional)") })
            }
        },
        confirmButton = { FleearnPrimaryButton("Submit Rating", onClick = { onSubmit(stars, comment.trim()) }) },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun DeleteAccountConfirmDialog(
    isBiometricEnabled: Boolean = false,
    onRequestBiometricPin: () -> String? = { null },
    onShowError: (String) -> Unit = {},
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    val context = LocalContext.current
    var pin by remember { mutableStateOf("") }
    var isPinKeypadActive by remember { mutableStateOf(true) }
    val canUseBiometric = isBiometricEnabled && BiometricAuthManager.isAvailable(context)

    FleearnPinCapableDialog(
        onDismissRequest = onDismiss,
        pinKeyboardVisible = isPinKeypadActive,
        onDismissPinKeyboard = { isPinKeypadActive = false },
        onPinDigit = { digit -> if (pin.length < 6) pin += digit },
        onPinDelete = { if (pin.isNotEmpty()) pin = pin.dropLast(1) },
        onPinNext = {
            isPinKeypadActive = false
            if (pin.length == 6) onConfirm(pin)
        },
        title = { Text("Delete Account Permanently", color = MaterialTheme.colorScheme.error) },
        confirmButton = {
            FleearnPrimaryButton(
                "Confirm Delete",
                enabled = pin.length == 6,
                onClick = { onConfirm(pin) }
            )
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    ) {
        Text("Enter your 6-digit PIN to permanently delete your account:")
        FleearnPinInputField(
            value = pin,
            placeholder = "6-digit PIN",
            label = "6-Digit PIN",
            outlinedStyle = true,
            isActive = isPinKeypadActive,
            onActivate = { isPinKeypadActive = true },
            testTag = "delete_account_pin_input"
        )
        if (canUseBiometric) {
            OutlinedButton(
                onClick = {
                    isPinKeypadActive = false
                    BiometricAuthManager.authenticate(
                        context = context,
                        title = "Verify Account Deletion",
                        subtitle = "Scan your fingerprint to confirm account deletion",
                        onSuccess = {
                            val unlocked = onRequestBiometricPin()
                            if (unlocked != null) {
                                pin = unlocked
                                onConfirm(unlocked)
                            }
                        },
                        onError = onShowError
                    )
                },
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.65f)),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("delete_account_biometric_btn")
            ) {
                Icon(Icons.Outlined.Fingerprint, contentDescription = null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Verify Delete with Fingerprint", color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
private fun SwitchAccountDialog(
    currentUid: String?,
    savedAccounts: List<SavedAccountEntry>,
    onDismiss: () -> Unit,
    onSwitch: (SavedAccountEntry) -> Unit,
    onRemove: (String) -> Unit,
    onAddAccount: () -> Unit
) {
    val ext = LocalFleearnColors.current
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Switch Account", fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (savedAccounts.isEmpty()) {
                    Text(
                        text = "No saved accounts found on this device. Please sign in to add an account.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    savedAccounts.forEach { acc ->
                        val isCurrent = acc.uid == currentUid
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = if (isCurrent) ext.softAccentBg else MaterialTheme.colorScheme.surfaceVariant,
                            border = BorderStroke(1.dp, if (isCurrent) FleearnMagenta else ext.glassBorder),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .clickable(enabled = !isCurrent) { onSwitch(acc) }
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                AsyncImage(
                                    model = acc.photoUrl ?: R.drawable.ic_fleearn_brand_logo,
                                    contentDescription = acc.name,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.size(38.dp).clip(CircleShape)
                                )
                                Spacer(Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = acc.name.ifBlank { acc.uid },
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${acc.uid} • ${acc.role.name}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (isCurrent) {
                                    Text("Active", color = FleearnMagentaBright, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                                } else {
                                    IconButton(onClick = { onRemove(acc.uid) }) {
                                        Icon(Icons.Outlined.Close, contentDescription = "Remove saved account", modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(4.dp))
                OutlinedButton(
                    onClick = onAddAccount,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                ) {
                    Icon(Icons.Outlined.PersonAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Add / Login Another Account")
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
}


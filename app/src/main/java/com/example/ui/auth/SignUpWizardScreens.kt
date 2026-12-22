package com.example.ui.auth

import android.Manifest
import android.content.Intent
import android.net.Uri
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
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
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
import androidx.core.net.toUri
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import coil.compose.AsyncImage
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import com.example.core.crypto.TotpManager
import com.example.core.location.CapturedUserLocation
import com.example.core.location.UserLocationManager
import com.example.domain.model.TeamInfo
import com.example.ui.components.TotpQrCodeCanvas
import com.example.ui.components.FleearnCustomPinKeyboard
import com.example.ui.components.FleearnDarkInputField
import com.example.ui.components.FleearnLuxuryCard
import com.example.ui.components.FleearnPinInputField
import com.example.ui.components.FleearnPrimaryButton
import com.example.ui.components.FleearnTrackedLabel
import com.example.ui.components.dashedRoundedBorder
import com.example.ui.theme.FleearnMagenta
import com.example.ui.theme.FleearnMagentaBright
import com.example.ui.theme.LocalFleearnColors
import com.example.ui.theme.LocalFleearnFontFamily
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale

@Composable
fun SignUpWizardScreen(
    isPublisher: Boolean,
    availableTeams: List<TeamInfo>,
    isLoading: Boolean,
    generatedUid: String?,
    errorBanner: String?,
    onLoadTeams: () -> Unit,
    onBack: () -> Unit,
    onSubmitUser: (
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
        mfaEnabled: Boolean,
        mfaSecretBase32: String?
    ) -> Unit,
    onSubmitPublisher: (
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
        mfaEnabled: Boolean,
        mfaSecretBase32: String?,
        latitude: Double,
        longitude: Double,
        locationAddress: String
    ) -> Unit,
    onProceedToLogin: () -> Unit,
    onClearError: () -> Unit = {}
) {
    LaunchedEffect(Unit) {
        onClearError()
        if (!isPublisher) onLoadTeams()
    }

    val ext = LocalFleearnColors.current
    var page by remember { mutableIntStateOf(1) }

    // Page 1
    var name by remember { mutableStateOf("") }
    var fatherName by remember { mutableStateOf("") }
    var profilePhotoUri by remember { mutableStateOf<Uri?>(null) }

    // Page 2
    var mobile by remember { mutableStateOf("") }
    var address by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }

    // Page 3
    var gender by remember { mutableStateOf("Male") }
    var ageText by remember { mutableStateOf("") }
    var country by remember { mutableStateOf("Bangladesh") }
    var nidOptional by remember { mutableStateOf("") }

    // Page 4 (User vs Publisher)
    var referralCode by remember { mutableStateOf("") }
    var selectedTeam by remember { mutableStateOf("") }
    var orgName by remember { mutableStateOf("") }
    var orgEmailOrWeb by remember { mutableStateOf("") }
    var orgPhotoUri by remember { mutableStateOf<Uri?>(null) }

    // Page 5 (PIN)
    var pin by remember { mutableStateOf("") }
    var confirmPin by remember { mutableStateOf("") }
    var activeSignUpPinField by remember { mutableIntStateOf(0) } // 0 = none, 1 = pin, 2 = confirmPin
    LaunchedEffect(page) {
        if (page != 5) activeSignUpPinField = 0
    }

    // Page 6 (Optional Google Authenticator 2FA)
    var enableTwoFactor by remember { mutableStateOf(false) }
    val totpSecret = remember { TotpManager.generateBase32Secret() }
    var totpCodeInput by remember { mutableStateOf("") }
    var totpVerified by remember { mutableStateOf(false) }
    var totpVerifyError by remember { mutableStateOf<String?>(null) }
    var copiedTotpKey by remember { mutableStateOf(false) }
    var remainingTotpSecs by remember { mutableIntStateOf(TotpManager.remainingSecondsInStep()) }

    LaunchedEffect(enableTwoFactor) {
        while (enableTwoFactor) {
            remainingTotpSecs = TotpManager.remainingSecondsInStep()
            delay(1000L)
        }
    }

    // Page 7 (Terms, Privacy & Cookies)
    var termsAccepted by remember { mutableStateOf(false) }

    // Page 8 (10s UID Reveal Countdown)
    var countdownSec by remember { mutableIntStateOf(10) }
    LaunchedEffect(page, generatedUid) {
        if (page == 8 && generatedUid != null) {
            countdownSec = 10
            while (countdownSec > 0) {
                delay(1000)
                countdownSec--
            }
        } else {
            countdownSec = 10
        }
    }

    val handleBack: () -> Unit = {
        if (page == 5 && activeSignUpPinField != 0) {
            activeSignUpPinField = 0
        } else if (page > 1 && page < 8) {
            page--
        } else {
            onBack()
        }
    }
    BackHandler { handleBack() }

    val pickProfilePhoto = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri -> if (uri != null) profilePhotoUri = uri }

    val pickOrgPhoto = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri -> if (uri != null) orgPhotoUri = uri }

    val clipboard = LocalClipboardManager.current
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val coroutineScope = rememberCoroutineScope()

    var hasPubLocPerm by remember { mutableStateOf(UserLocationManager.hasLocationPermission(context)) }
    var isPubGpsEnabled by remember { mutableStateOf(UserLocationManager.isDeviceLocationEnabled(context)) }
    var capturedPubLocation by remember { mutableStateOf<CapturedUserLocation?>(null) }
    var isCapturingPubLocation by remember { mutableStateOf(false) }
    var pubLocationError by remember { mutableStateOf<String?>(null) }

    val triggerPubLocationCapture: () -> Unit = {
        if (!isCapturingPubLocation) {
            coroutineScope.launch {
                isCapturingPubLocation = true
                pubLocationError = null
                hasPubLocPerm = UserLocationManager.hasLocationPermission(context)
                isPubGpsEnabled = UserLocationManager.isDeviceLocationEnabled(context)
                if (!hasPubLocPerm || !isPubGpsEnabled) {
                    isCapturingPubLocation = false
                    pubLocationError = if (!hasPubLocPerm) {
                        "Location permission was not granted."
                    } else {
                        "Phone GPS location is OFF. Turn it ON and try again."
                    }
                } else {
                    val loc = UserLocationManager.fetchCurrentLocation(context, forceFresh = true)
                    isCapturingPubLocation = false
                    if (loc != null) {
                        capturedPubLocation = loc
                    } else {
                        pubLocationError = "Unable to detect GPS location. Keep Location ON and tap 'Capture Location'."
                    }
                }
            }
        }
    }

    val pubLocationPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        hasPubLocPerm = grants[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            grants[Manifest.permission.ACCESS_COARSE_LOCATION] == true ||
            UserLocationManager.hasLocationPermission(context)
        isPubGpsEnabled = UserLocationManager.isDeviceLocationEnabled(context)
        if (hasPubLocPerm && isPubGpsEnabled) {
            triggerPubLocationCapture()
        } else if (!hasPubLocPerm) {
            pubLocationError = "Location permission is mandatory for a Publisher account."
        }
    }

    DisposableEffect(lifecycleOwner, isPublisher, page) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME && isPublisher) {
                hasPubLocPerm = UserLocationManager.hasLocationPermission(context)
                isPubGpsEnabled = UserLocationManager.isDeviceLocationEnabled(context)
                if (page == 7 && hasPubLocPerm && isPubGpsEnabled && capturedPubLocation == null) {
                    triggerPubLocationCapture()
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(page, isPublisher) {
        if (page == 7 && isPublisher) {
            hasPubLocPerm = UserLocationManager.hasLocationPermission(context)
            isPubGpsEnabled = UserLocationManager.isDeviceLocationEnabled(context)
            if (hasPubLocPerm && isPubGpsEnabled && capturedPubLocation == null) {
                triggerPubLocationCapture()
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.radialGradient(
                    colors = listOf(ext.heroGlow.copy(alpha = 0.45f), MaterialTheme.colorScheme.background),
                    radius = 900f
                )
            )
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.statusBars)
                .windowInsetsPadding(WindowInsets.navigationBars)
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(
                    start = 18.dp,
                    end = 18.dp,
                    top = 14.dp,
                    bottom = if (page == 5 && activeSignUpPinField != 0) 280.dp else 18.dp
                )
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .clickable(onClick = handleBack)
                    .padding(horizontal = 6.dp, vertical = 10.dp)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Back",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "Back",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Spacer(Modifier.height(10.dp))
            Text(
                text = if (isPublisher) "PUBLISHER SIGN UP" else "USER SIGN UP",
                color = FleearnMagentaBright,
                fontSize = 10.5.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 2.sp
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = if (page <= 7) "Step $page of 7" else "Your Fleearn ID",
                style = MaterialTheme.typography.headlineMedium,
                fontSize = 24.sp,
                fontWeight = FontWeight.ExtraBold
            )

            Spacer(Modifier.height(14.dp))
            // 7-segment horizontal progress indicator
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                val activeSegments = page.coerceAtMost(7)
                repeat(7) { idx ->
                    val filled = idx < activeSegments
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(4.dp)
                            .clip(CircleShape)
                            .background(if (filled) FleearnMagenta else ext.glassBorder)
                    )
                }
            }

            if (page != 8) {
                errorBanner?.let {
                    Spacer(Modifier.height(12.dp))
                    Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
                }
            }

            Spacer(Modifier.height(22.dp))

            FleearnLuxuryCard(
                cornerRadius = 24.dp,
                contentPadding = PaddingValues(20.dp),
                containerColor = MaterialTheme.colorScheme.surface,
                modifier = Modifier.fillMaxWidth()
            ) {
                when (page) {
                    1 -> {
                        if (!isPublisher) {
                            // Dashed circular avatar picker
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(96.dp)
                                        .clip(CircleShape)
                                        .background(Color(0xFF210E17))
                                        .dashedRoundedBorder(
                                            color = FleearnMagenta.copy(alpha = 0.72f),
                                            cornerRadius = 48.dp,
                                            strokeWidth = 1.2.dp
                                        )
                                        .clickable {
                                            pickProfilePhoto.launch(
                                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                            )
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (profilePhotoUri != null) {
                                        AsyncImage(
                                            model = profilePhotoUri,
                                            contentDescription = "Selected Profile Photo",
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize().clip(CircleShape)
                                        )
                                    } else {
                                        Icon(
                                            imageVector = Icons.Outlined.PhotoCamera,
                                            contentDescription = "Upload profile photo",
                                            tint = FleearnMagentaBright,
                                            modifier = Modifier.size(26.dp)
                                        )
                                    }
                                }
                                Spacer(Modifier.height(12.dp))
                                FleearnTrackedLabel(
                                    text = if (profilePhotoUri == null) "PROFILE PHOTO (OPTIONAL)" else "PHOTO SELECTED",
                                    modifier = Modifier.align(Alignment.CenterHorizontally)
                                )
                            }
                            Spacer(Modifier.height(12.dp))
                        }
                        FleearnTrackedLabel("FULL NAME")
                        FleearnDarkInputField(
                            value = name,
                            onValueChange = { name = it },
                            placeholder = "e.g. Rahim Uddin",
                            testTag = "signup_name_input"
                        )

                        Spacer(Modifier.height(22.dp))
                        val canNext = name.isNotBlank()
                        FleearnPrimaryButton(
                            text = "Continue",
                            onClick = { page = 2 },
                            enabled = canNext,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    2 -> {
                        Text("Contact Information", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(16.dp))
                        FleearnTrackedLabel("MOBILE NUMBER")
                        FleearnDarkInputField(
                            value = mobile,
                            onValueChange = { mobile = it.filter(Char::isDigit) },
                            placeholder = "e.g. 017XXXXXXXX",
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone)
                        )
                        Spacer(Modifier.height(16.dp))
                        FleearnTrackedLabel("FULL ADDRESS")
                        FleearnDarkInputField(
                            value = address,
                            onValueChange = { address = it },
                            placeholder = "City, District"
                        )
                        Spacer(Modifier.height(16.dp))
                        FleearnTrackedLabel("EMAIL ADDRESS")
                        FleearnDarkInputField(
                            value = email,
                            onValueChange = { email = it },
                            placeholder = "name@example.com",
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email)
                        )
                        Spacer(Modifier.height(22.dp))
                        val canNext = mobile.length >= 6 && address.isNotBlank() && email.contains("@")
                        FleearnPrimaryButton(
                            text = "Continue",
                            onClick = { page = 3 },
                            enabled = canNext,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    3 -> {
                        Text("Demographics & ID", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(16.dp))
                        FleearnTrackedLabel("GENDER")
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            listOf("Male", "Female", "Other").forEach { g ->
                                val selected = gender == g
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = if (selected) ext.softAccentBg else Color(0xFF191115),
                                    tonalElevation = 0.dp,
                                    border = BorderStroke(1.dp, if (selected) FleearnMagenta else ext.glassBorder),
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(14.dp))
                                        .clickable { gender = g }
                                ) {
                                    Box(
                                        modifier = Modifier.padding(vertical = 12.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = g,
                                            color = if (selected) FleearnMagentaBright else MaterialTheme.colorScheme.onSurface,
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                            fontSize = 13.sp
                                        )
                                    }
                                }
                            }
                        }
                        Spacer(Modifier.height(16.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.weight(0.9f)) {
                                FleearnTrackedLabel("AGE")
                                FleearnDarkInputField(
                                    value = ageText,
                                    onValueChange = { ageText = it.filter(Char::isDigit) },
                                    placeholder = "18+",
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                                )
                            }
                            Column(modifier = Modifier.weight(1.3f)) {
                                FleearnTrackedLabel("COUNTRY")
                                var showCountryDialog by remember { mutableStateOf(false) }
                                val countryList = remember {
                                    (java.util.Locale.getISOCountries().map { code ->
                                        java.util.Locale("", code).getDisplayCountry(java.util.Locale.ENGLISH)
                                    }.filter { it.isNotBlank() }.distinct().sorted() - "Bangladesh").let { rest ->
                                        listOf("Bangladesh") + rest
                                    }
                                }
                                OutlinedCard(
                                    onClick = { showCountryDialog = true },
                                    modifier = Modifier.fillMaxWidth().height(56.dp),
                                    shape = RoundedCornerShape(12.dp),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                                ) {
                                    Box(modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp), contentAlignment = Alignment.CenterStart) {
                                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                            Text(text = country.ifBlank { "Select Country" }, color = MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                                            Icon(Icons.Filled.ArrowDropDown, contentDescription = null, tint = FleearnMagentaBright)
                                        }
                                    }
                                }

                                if (showCountryDialog) {
                                    var countryQuery by remember { mutableStateOf("") }
                                    val filteredCountries = remember(countryQuery, countryList) {
                                        if (countryQuery.isBlank()) countryList
                                        else countryList.filter { it.contains(countryQuery, ignoreCase = true) }
                                    }
                                    AlertDialog(
                                        onDismissRequest = { showCountryDialog = false },
                                        title = { Text("Select Country") },
                                        text = {
                                            Column(modifier = Modifier.fillMaxWidth()) {
                                                OutlinedTextField(
                                                    value = countryQuery,
                                                    onValueChange = { countryQuery = it },
                                                    placeholder = { Text("Search country...") },
                                                    singleLine = true,
                                                    modifier = Modifier.fillMaxWidth()
                                                )
                                                Spacer(Modifier.height(8.dp))
                                                Column(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .height(280.dp)
                                                        .verticalScroll(rememberScrollState())
                                                ) {
                                                    filteredCountries.forEach { c ->
                                                        TextButton(
                                                            onClick = {
                                                                country = c
                                                                showCountryDialog = false
                                                            },
                                                            modifier = Modifier.fillMaxWidth()
                                                        ) {
                                                            Text(
                                                                text = c,
                                                                color = if (country == c) FleearnMagentaBright else MaterialTheme.colorScheme.onSurface,
                                                                modifier = Modifier.fillMaxWidth(),
                                                                textAlign = TextAlign.Start
                                                            )
                                                        }
                                                    }
                                                }
                                            }
                                        },
                                        confirmButton = {
                                            TextButton(onClick = { showCountryDialog = false }) {
                                                Text("Close")
                                            }
                                        }
                                    )
                                }
                            }
                        }
                        Spacer(Modifier.height(16.dp))
                        FleearnTrackedLabel("NID / BIRTH REGISTRATION (OPTIONAL)")
                        FleearnDarkInputField(
                            value = nidOptional,
                            onValueChange = { nidOptional = it },
                            placeholder = "Optional"
                        )
                        Spacer(Modifier.height(22.dp))
                        val canNext = (ageText.toIntOrNull() ?: 0) >= 13 && country.isNotBlank()
                        FleearnPrimaryButton(
                            text = "Continue",
                            onClick = { page = 4 },
                            enabled = canNext,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    4 -> {
                        if (!isPublisher) {
                            Text("Referral & Team", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                            Spacer(Modifier.height(16.dp))
                            FleearnTrackedLabel("REFERRAL CODE / UPLINE UID (OPTIONAL)")
                            FleearnDarkInputField(
                                value = referralCode,
                                onValueChange = { referralCode = it.filter(Char::isDigit) },
                                placeholder = "10-digit upline UID",
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                            )
                            Spacer(Modifier.height(16.dp))
                            FleearnTrackedLabel("SELECT A TEAM (OPTIONAL)")
                            @OptIn(ExperimentalMaterial3Api::class)
                            run {
                                var teamDropdownExpanded by remember { mutableStateOf(false) }
                                val selectedTeamInfo = availableTeams.firstOrNull { it.name == selectedTeam }
                                val displayText = when {
                                    selectedTeamInfo != null -> "${selectedTeamInfo.name} (${selectedTeamInfo.memberCount} members)"
                                    selectedTeam.isNotBlank() -> selectedTeam
                                    availableTeams.isEmpty() -> "No Team (Skip)"
                                    else -> "Select a Team (Optional)"
                                }
                                ExposedDropdownMenuBox(
                                    expanded = teamDropdownExpanded,
                                    onExpandedChange = { teamDropdownExpanded = !teamDropdownExpanded },
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    OutlinedTextField(
                                        value = displayText,
                                        onValueChange = {},
                                        readOnly = true,
                                        singleLine = true,
                                        trailingIcon = {
                                            ExposedDropdownMenuDefaults.TrailingIcon(expanded = teamDropdownExpanded)
                                        },
                                        shape = RoundedCornerShape(14.dp),
                                        modifier = Modifier
                                            .menuAnchor()
                                            .fillMaxWidth()
                                            .testTag("signup_team_dropdown")
                                    )
                                    ExposedDropdownMenu(
                                        expanded = teamDropdownExpanded,
                                        onDismissRequest = { teamDropdownExpanded = false }
                                    ) {
                                        DropdownMenuItem(
                                            text = {
                                                Text(
                                                    text = "No Team (Skip)",
                                                    fontWeight = if (selectedTeam.isBlank()) FontWeight.Bold else FontWeight.Normal,
                                                    color = if (selectedTeam.isBlank()) FleearnMagentaBright else MaterialTheme.colorScheme.onSurface
                                                )
                                            },
                                            onClick = {
                                                selectedTeam = ""
                                                teamDropdownExpanded = false
                                            }
                                        )
                                        availableTeams.forEach { team ->
                                            DropdownMenuItem(
                                                text = {
                                                    Text(
                                                        text = "${team.name} (${team.memberCount} members)",
                                                        fontWeight = if (selectedTeam == team.name) FontWeight.Bold else FontWeight.Normal,
                                                        color = if (selectedTeam == team.name) FleearnMagentaBright else MaterialTheme.colorScheme.onSurface
                                                    )
                                                },
                                                onClick = {
                                                    selectedTeam = team.name
                                                    teamDropdownExpanded = false
                                                }
                                            )
                                        }
                                    }
                                }
                            }
                            Spacer(Modifier.height(22.dp))
                            FleearnPrimaryButton(
                                text = "Continue",
                                onClick = { page = 5 },
                                modifier = Modifier.fillMaxWidth()
                            )
                        } else {
                            Text("Organization Details", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                            Spacer(Modifier.height(16.dp))
                            FleearnTrackedLabel("ORGANIZATION NAME")
                            FleearnDarkInputField(
                                value = orgName,
                                onValueChange = { orgName = it },
                                placeholder = "e.g. Studio Digital Ltd."
                            )
                            Spacer(Modifier.height(16.dp))
                            FleearnTrackedLabel("ORGANIZATION EMAIL OR WEBSITE")
                            FleearnDarkInputField(
                                value = orgEmailOrWeb,
                                onValueChange = { orgEmailOrWeb = it },
                                placeholder = "https://company.com"
                            )
                            Spacer(Modifier.height(16.dp))
                            FleearnLuxuryCard(
                                onClick = {
                                    pickOrgPhoto.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Filled.Business, contentDescription = null, tint = FleearnMagentaBright)
                                    Spacer(Modifier.width(12.dp))
                                    Text(if (orgPhotoUri == null) "Select Organization Logo" else "Organization Logo Selected")
                                }
                            }
                            Spacer(Modifier.height(22.dp))
                            FleearnPrimaryButton(
                                text = "Continue",
                                onClick = { page = 5 },
                                enabled = orgName.isNotBlank() && orgEmailOrWeb.isNotBlank(),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }

                    5 -> {
                        Text("Set 6-Digit PIN", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(16.dp))
                        FleearnTrackedLabel("6-DIGIT PIN")
                        FleearnPinInputField(
                            value = pin,
                            placeholder = "6-digit PIN",
                            isActive = activeSignUpPinField == 1,
                            onActivate = { activeSignUpPinField = 1 },
                            testTag = "signup_pin_input"
                        )
                        Spacer(Modifier.height(16.dp))
                        FleearnTrackedLabel("CONFIRM 6-DIGIT PIN")
                        FleearnPinInputField(
                            value = confirmPin,
                            placeholder = "Repeat 6-digit PIN",
                            isActive = activeSignUpPinField == 2,
                            isError = confirmPin.isNotEmpty() && pin != confirmPin,
                            supportingText = if (confirmPin.isNotEmpty() && pin != confirmPin) "PINs do not match" else null,
                            onActivate = { activeSignUpPinField = 2 },
                            testTag = "signup_confirm_pin_input"
                        )
                        Spacer(Modifier.height(22.dp))
                        val canNext = pin.length == 6 && pin == confirmPin
                        FleearnPrimaryButton(
                            text = "Continue",
                            onClick = {
                                activeSignUpPinField = 0
                                page = 6
                            },
                            enabled = canNext,
                            modifier = Modifier.fillMaxWidth(),
                            testTag = "signup_pin_continue_btn"
                        )
                    }

                    6 -> {
                        Text(
                            "Two-Factor Authentication (Optional)",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "Add Google Authenticator 2FA to protect your account on login, or skip for now.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(14.dp))

                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = if (enableTwoFactor) ext.softAccentBg else Color(0xFF191115),
                            border = BorderStroke(1.dp, if (enableTwoFactor) FleearnMagenta else ext.glassBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        enableTwoFactor = !enableTwoFactor
                                        totpVerified = false
                                        totpVerifyError = null
                                    }
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(
                                        Icons.Outlined.Security,
                                        contentDescription = "Google Authenticator 2FA",
                                        tint = FleearnMagentaBright
                                    )
                                    Spacer(Modifier.width(10.dp))
                                    Column {
                                        Text(
                                            "Enable Google Authenticator",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            if (enableTwoFactor) "6-digit code will be required at login" else "Tap to turn ON 2FA protection",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                Switch(
                                    checked = enableTwoFactor,
                                    onCheckedChange = {
                                        enableTwoFactor = it
                                        totpVerified = false
                                        totpVerifyError = null
                                    },
                                    modifier = Modifier.testTag("signup_2fa_switch")
                                )
                            }
                        }

                        if (enableTwoFactor) {
                            val accountLabel = email.ifBlank { mobile }.ifBlank { "Member" }
                            val otpAuthUri = remember(totpSecret, accountLabel) {
                                TotpManager.buildOtpAuthUri(uid = accountLabel, secretBase32 = totpSecret)
                            }
                            Spacer(Modifier.height(14.dp))
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                TotpQrCodeCanvas(otpAuthUri = otpAuthUri)

                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = Color(0xFF191115),
                                    border = BorderStroke(1.dp, ext.glassBorder),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.padding(12.dp)) {
                                        FleearnTrackedLabel("SETUP KEY (BASE32)")
                                        Text(
                                            text = totpSecret,
                                            fontFamily = LocalFleearnFontFamily.current,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 13.sp
                                        )
                                        Spacer(Modifier.height(8.dp))
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            OutlinedButton(
                                                onClick = {
                                                    clipboard.setText(AnnotatedString(totpSecret))
                                                    copiedTotpKey = true
                                                },
                                                modifier = Modifier.weight(1f).testTag("signup_2fa_copy_btn")
                                            ) {
                                                Icon(Icons.Outlined.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                                                Spacer(Modifier.width(4.dp))
                                                Text(if (copiedTotpKey) "Copied" else "Copy Key", fontSize = 12.sp)
                                            }
                                            OutlinedButton(
                                                onClick = {
                                                    runCatching {
                                                        context.startActivity(Intent(Intent.ACTION_VIEW, otpAuthUri.toUri()))
                                                    }
                                                },
                                                modifier = Modifier.weight(1f).testTag("signup_2fa_open_app_btn")
                                            ) {
                                                Icon(Icons.Outlined.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                                                Spacer(Modifier.width(4.dp))
                                                Text("Open App", fontSize = 12.sp)
                                            }
                                        }
                                    }
                                }

                                LinearProgressIndicator(
                                    progress = { remainingTotpSecs / 30f },
                                    color = FleearnMagentaBright,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Text(
                                    "Code refreshes in ${remainingTotpSecs}s",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            Spacer(Modifier.height(10.dp))
                            FleearnTrackedLabel("ENTER 6-DIGIT AUTHENTICATOR CODE")
                            FleearnDarkInputField(
                                value = totpCodeInput,
                                onValueChange = {
                                    if (it.length <= 6) {
                                        totpCodeInput = it.filter(Char::isDigit)
                                        totpVerifyError = null
                                    }
                                },
                                placeholder = "6-digit code",
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                textAlign = TextAlign.Center,
                                textStyle = MaterialTheme.typography.titleMedium.copy(
                                    fontFamily = LocalFleearnFontFamily.current,
                                    letterSpacing = 4.sp
                                ),
                                testTag = "signup_2fa_code_input"
                            )

                            totpVerifyError?.let {
                                Spacer(Modifier.height(6.dp))
                                Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                            }

                            Spacer(Modifier.height(16.dp))
                            FleearnPrimaryButton(
                                text = "Verify & Continue",
                                enabled = totpCodeInput.length == 6,
                                onClick = {
                                    if (TotpManager.verifyTotp(totpSecret, totpCodeInput)) {
                                        totpVerified = true
                                        totpVerifyError = null
                                        page = 7
                                    } else {
                                        totpVerified = false
                                        totpVerifyError = "Code did not match. Check Google Authenticator and try again."
                                    }
                                },
                                modifier = Modifier.fillMaxWidth(),
                                testTag = "signup_2fa_verify_btn"
                            )
                            Spacer(Modifier.height(8.dp))
                            OutlinedButton(
                                onClick = {
                                    enableTwoFactor = false
                                    totpVerified = false
                                    totpVerifyError = null
                                    page = 7
                                },
                                modifier = Modifier.fillMaxWidth().testTag("signup_2fa_skip_btn")
                            ) {
                                Text("Skip 2FA for Now")
                            }
                        } else {
                            Spacer(Modifier.height(22.dp))
                            FleearnPrimaryButton(
                                text = "Skip & Continue",
                                onClick = {
                                    totpVerified = false
                                    page = 7
                                },
                                modifier = Modifier.fillMaxWidth(),
                                testTag = "signup_2fa_skip_continue_btn"
                            )
                        }
                    }

                    7 -> {
                        Text("Terms & Privacy", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(12.dp))
                        Text(
                            text = "By creating a Fleearn account, you confirm that you have read and agree to our Terms & Conditions, Privacy Policy, and Community Guidelines.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            lineHeight = 20.sp
                        )
                        if (isPublisher) {
                            Spacer(Modifier.height(14.dp))
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = if (capturedPubLocation != null) ext.profitGreen.copy(alpha = 0.10f) else ext.softAccentBg,
                                border = BorderStroke(
                                    1.dp,
                                    if (capturedPubLocation != null) ext.profitGreen.copy(alpha = 0.45f) else FleearnMagenta.copy(alpha = 0.55f)
                                ),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(
                                            imageVector = if (capturedPubLocation != null) Icons.Filled.CheckCircle else Icons.Outlined.MyLocation,
                                            contentDescription = "Publisher Mandatory Location",
                                            tint = if (capturedPubLocation != null) ext.profitGreen else FleearnMagentaBright
                                        )
                                        Text(
                                            text = "Publisher Mandatory Location Verification",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                    Text(
                                        text = "Location permission and GPS must be turned ON to open a Publisher account. This is stored for security verification in the Admin Panel.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = "Permission: ${if (hasPubLocPerm) "Granted" else "Required"} • GPS: ${if (isPubGpsEnabled) "ON" else "OFF"}",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (hasPubLocPerm && isPubGpsEnabled) ext.profitGreen else MaterialTheme.colorScheme.error
                                    )
                                    capturedPubLocation?.let { loc ->
                                        val coords = String.format(Locale.US, "%.5f, %.5f", loc.latitude, loc.longitude)
                                        Text(
                                            text = "Captured: ${loc.address} ($coords)",
                                            style = MaterialTheme.typography.bodySmall,
                                            fontWeight = FontWeight.Medium,
                                            color = ext.profitGreen
                                        )
                                    }
                                    pubLocationError?.let { msg ->
                                        Text(
                                            text = msg,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.error
                                        )
                                    }
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        if (!hasPubLocPerm) {
                                            Button(
                                                onClick = {
                                                    pubLocationPermLauncher.launch(
                                                        arrayOf(
                                                            Manifest.permission.ACCESS_FINE_LOCATION,
                                                            Manifest.permission.ACCESS_COARSE_LOCATION
                                                        )
                                                    )
                                                },
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .heightIn(min = 48.dp)
                                                    .testTag("signup_pub_grant_loc_btn")
                                            ) {
                                                Text("Grant Permission")
                                            }
                                            OutlinedButton(
                                                onClick = { UserLocationManager.openAppSettings(context) },
                                                modifier = Modifier.heightIn(min = 48.dp)
                                            ) {
                                                Text("Settings")
                                            }
                                        } else if (!isPubGpsEnabled) {
                                            Button(
                                                onClick = { UserLocationManager.openLocationSettings(context) },
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .heightIn(min = 48.dp)
                                                    .testTag("signup_pub_enable_gps_btn")
                                            ) {
                                                Text("Turn On Phone Location (GPS)")
                                            }
                                        } else {
                                            OutlinedButton(
                                                enabled = !isCapturingPubLocation,
                                                onClick = triggerPubLocationCapture,
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .heightIn(min = 48.dp)
                                                    .testTag("signup_pub_capture_loc_btn")
                                            ) {
                                                if (isCapturingPubLocation) {
                                                    CircularProgressIndicator(
                                                        modifier = Modifier.size(16.dp),
                                                        strokeWidth = 2.dp
                                                    )
                                                    Spacer(Modifier.width(8.dp))
                                                    Text("Capturing GPS Location...")
                                                } else {
                                                    Text(if (capturedPubLocation == null) "Capture Live Location" else "Refresh Live Location")
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        Spacer(Modifier.height(14.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp)
                        ) {
                            Checkbox(checked = termsAccepted, onCheckedChange = { termsAccepted = it })
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = "I agree and accept all terms and policies.",
                                modifier = Modifier.clickable { termsAccepted = !termsAccepted }
                            )
                        }
                        Spacer(Modifier.height(18.dp))
                        val use2fa = enableTwoFactor && totpVerified
                        val publisherLocReady = !isPublisher || (hasPubLocPerm && isPubGpsEnabled && capturedPubLocation != null && !isCapturingPubLocation)
                        FleearnPrimaryButton(
                            text = if (isLoading) "Creating Account..." else "Generate My 10-Digit UID",
                            enabled = termsAccepted && !isLoading && publisherLocReady,
                            onClick = {
                                if (!isPublisher) {
                                    onSubmitUser(
                                        name.trim(),
                                        fatherName.trim(),
                                        profilePhotoUri,
                                        mobile.trim(),
                                        address.trim(),
                                        email.trim(),
                                        gender,
                                        ageText.toIntOrNull() ?: 18,
                                        country.trim(),
                                        nidOptional.trim().takeIf { it.isNotEmpty() },
                                        referralCode.trim().takeIf { it.isNotEmpty() },
                                        selectedTeam.takeIf { it.isNotEmpty() },
                                        pin,
                                        use2fa,
                                        if (use2fa) totpSecret else null
                                    )
                                    page = 8
                                } else {
                                    val loc = capturedPubLocation
                                    if (loc == null || !UserLocationManager.isLocationReady(context)) {
                                        pubLocationError = "Turning ON location is mandatory to open a Publisher account."
                                    } else {
                                        onSubmitPublisher(
                                            name.trim(),
                                            profilePhotoUri,
                                            mobile.trim(),
                                            address.trim(),
                                            email.trim(),
                                            gender,
                                            ageText.toIntOrNull() ?: 18,
                                            country.trim(),
                                            nidOptional.trim().takeIf { it.isNotEmpty() },
                                            orgName.trim(),
                                            orgEmailOrWeb.trim(),
                                            orgPhotoUri,
                                            pin,
                                            use2fa,
                                            if (use2fa) totpSecret else null,
                                            loc.latitude,
                                            loc.longitude,
                                            loc.address
                                        )
                                        page = 8
                                    }
                                }
                            },
                            modifier = Modifier.fillMaxWidth(),
                            testTag = "signup_finish_btn"
                        )
                    }

                    8 -> {
                        Text("Your Unique 10-Digit UID", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(16.dp))
                        if (isLoading) {
                            CircularProgressIndicator(modifier = Modifier.align(Alignment.CenterHorizontally))
                            Spacer(Modifier.height(10.dp))
                            Text(
                                text = "Creating your account...",
                                modifier = Modifier.align(Alignment.CenterHorizontally),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else if (generatedUid != null) {
                            Text(
                                text = generatedUid,
                                style = MaterialTheme.typography.displayMedium.copy(
                                    fontFamily = LocalFleearnFontFamily.current,
                                    color = FleearnMagentaBright,
                                    letterSpacing = 2.sp
                                ),
                                modifier = Modifier.align(Alignment.CenterHorizontally).testTag("generated_uid_text")
                            )
                            Spacer(Modifier.height(14.dp))
                            FleearnPrimaryButton(
                                text = "Copy UID",
                                icon = Icons.Filled.ContentCopy,
                                onClick = { clipboard.setText(AnnotatedString(generatedUid)) },
                                modifier = Modifier.fillMaxWidth(),
                                testTag = "copy_uid_btn"
                            )
                            Spacer(Modifier.height(14.dp))
                            Text(
                                text = if (countdownSec > 0) "Please copy your UID ($countdownSec s remaining before Continue unlocks)" else "Ready! Use this 10-digit UID and your 6-digit PIN to log in.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(Modifier.height(18.dp))
                            FleearnPrimaryButton(
                                text = if (countdownSec > 0) "Wait ($countdownSec s)" else "Continue to Login",
                                enabled = countdownSec == 0,
                                onClick = onProceedToLogin,
                                modifier = Modifier.fillMaxWidth(),
                                testTag = "uid_continue_login_btn"
                            )
                        } else {
                            Text(
                                text = errorBanner ?: "Could not generate your UID right now. Please check your connection and try again.",
                                color = MaterialTheme.colorScheme.error,
                                style = MaterialTheme.typography.bodyMedium
                            )
                            Spacer(Modifier.height(18.dp))
                            FleearnPrimaryButton(
                                text = "Back to Edit",
                                onClick = {
                                    onClearError()
                                    page = 7
                                },
                                modifier = Modifier.fillMaxWidth(),
                                testTag = "uid_retry_edit_btn"
                            )
                            Spacer(Modifier.height(10.dp))
                            OutlinedButton(
                                onClick = onProceedToLogin,
                                modifier = Modifier.fillMaxWidth().testTag("uid_error_go_login_btn")
                            ) {
                                Text("Go to Login")
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(18.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Outlined.VerifiedUser,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "Your PIN is stored hashed and never shown to anyone.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(Modifier.height(20.dp))
        }

        AnimatedVisibility(
            visible = page == 5 && activeSignUpPinField != 0,
            enter = slideInVertically { it },
            exit = slideOutVertically { it },
            modifier = Modifier.align(Alignment.BottomCenter)
        ) {
            FleearnCustomPinKeyboard(
                onDigit = { d ->
                    when (activeSignUpPinField) {
                        1 -> if (pin.length < 6) pin += d
                        2 -> if (confirmPin.length < 6) confirmPin += d
                    }
                },
                onDelete = {
                    when (activeSignUpPinField) {
                        1 -> if (pin.isNotEmpty()) pin = pin.dropLast(1)
                        2 -> if (confirmPin.isNotEmpty()) confirmPin = confirmPin.dropLast(1)
                    }
                },
                onNext = {
                    when (activeSignUpPinField) {
                        1 -> activeSignUpPinField = 2
                        2 -> {
                            activeSignUpPinField = 0
                            if (pin.length == 6 && pin == confirmPin) {
                                page = 6
                            }
                        }
                    }
                }
            )
        }
    }
}

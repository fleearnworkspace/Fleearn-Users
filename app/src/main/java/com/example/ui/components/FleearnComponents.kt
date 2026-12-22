package com.example.ui.components

import com.example.core.localization.LocalFleearnStrings
import android.annotation.SuppressLint
import android.content.Intent
import android.graphics.Bitmap
import android.os.Build
import android.view.View
import android.view.ViewGroup
import android.webkit.RenderProcessGoneDetail
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.core.net.toUri
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.example.R
import com.example.core.localization.LocalAppCurrency
import com.example.core.localization.formatMoney
import com.example.data.remote.DepositCreateResponse
import com.example.domain.model.AdBannerItem
import com.example.domain.model.CompanyConfig
import com.example.domain.model.PlanTier
import com.example.domain.model.UserProfile
import com.example.ui.theme.*
import kotlinx.coroutines.delay

import androidx.compose.ui.semantics.Role
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

const val FLEEARN_LOGO_URL =
    "https://cdn.phototourl.com/anon/2026-11-16-a7a4c629-46e4-41fd-8d1c-ecdd7d9f9a2a.png"

fun brandGradientBrush110(width: Float, height: Float): Brush {
    val w = width.coerceAtLeast(1f)
    val h = height.coerceAtLeast(1f)
    val rad = Math.toRadians(110.0)
    val ux = sin(rad).toFloat()
    val uy = (-cos(rad)).toFloat()
    val halfLength = (abs(w * ux) + abs(h * uy)) / 2f
    val cx = w / 2f
    val cy = h / 2f
    return Brush.linearGradient(
        colorStops = arrayOf(
            0.0f to BrandGradientMagenta,
            0.5f to BrandGradientRed,
            1.0f to BrandGradientOrange
        ),
        start = Offset(cx - ux * halfLength, cy - uy * halfLength),
        end = Offset(cx + ux * halfLength, cy + uy * halfLength)
    )
}

fun Modifier.brandGradientBackground(enabled: Boolean = true): Modifier = this.drawBehind {
    drawRect(
        brush = brandGradientBrush110(size.width, size.height),
        alpha = if (enabled) 1f else 0.48f
    )
}

fun Modifier.dashedRoundedBorder(
    color: Color,
    cornerRadius: Dp = 20.dp,
    strokeWidth: Dp = 1.dp,
    dashLength: Dp = 5.dp,
    gapLength: Dp = 4.dp
): Modifier = this.drawBehind {
    val stroke = Stroke(
        width = strokeWidth.toPx(),
        pathEffect = PathEffect.dashPathEffect(floatArrayOf(dashLength.toPx(), gapLength.toPx()), 0f)
    )
    drawRoundRect(
        color = color,
        cornerRadius = CornerRadius(cornerRadius.toPx(), cornerRadius.toPx()),
        style = stroke
    )
}

@Composable
fun FleearnPrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    icon: ImageVector? = null,
    testTag: String? = null
) {
    val shape = RoundedCornerShape(12.dp)
    Box(
        modifier = modifier
            .let { if (testTag != null) it.testTag(testTag) else it }
            .minimumInteractiveComponentSize()
            .widthIn(min = 64.dp)
            .heightIn(min = 50.dp)
            .clip(shape)
            .brandGradientBackground(enabled = enabled)
            .clickable(
                enabled = enabled,
                role = Role.Button,
                onClick = onClick
            )
            .padding(horizontal = 20.dp, vertical = 14.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
            }
            Text(
                text = text,
                color = Color.White,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun FleearnLuxuryCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 20.dp,
    contentPadding: PaddingValues = PaddingValues(16.dp),
    borderColor: Color? = null,
    containerColor: Color? = null,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val ext = LocalFleearnColors.current
    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(cornerRadius))
            .let { if (onClick != null) it.clickable(onClick = onClick) else it },
        shape = RoundedCornerShape(cornerRadius),
        color = containerColor ?: MaterialTheme.colorScheme.surfaceVariant,
        tonalElevation = 0.dp,
        border = BorderStroke(1.dp, borderColor ?: ext.glassBorder)
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(contentPadding), content = content)
    }
}

@Composable
fun FleearnBackHeader(
    title: String,
    subtitle: String? = null,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = LocalFleearnColors.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.surfaceVariant,
            tonalElevation = 0.dp,
            border = BorderStroke(1.dp, ext.glassBorder),
            modifier = Modifier
                .size(44.dp)
                .clip(CircleShape)
                .clickable(onClick = onBack)
                .testTag("subscreen_back_btn")
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Outlined.ChevronLeft,
                    contentDescription = "Back",
                    tint = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(22.dp)
                )
            }
        }
        Spacer(Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.headlineSmall,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (!subtitle.isNullOrBlank()) {
                Spacer(Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    fontSize = 12.5.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
fun FleearnTrackedLabel(
    text: String,
    modifier: Modifier = Modifier
) {
    Text(
        text = text.uppercase(),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        fontSize = 10.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 1.8.sp,
        modifier = modifier.padding(bottom = 7.dp)
    )
}

@Composable
fun FleearnDarkInputField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    singleLine: Boolean = true,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    textAlign: TextAlign = TextAlign.Start,
    textStyle: TextStyle? = null,
    trailingContent: (@Composable () -> Unit)? = null,
    testTag: String? = null
) {
    val ext = LocalFleearnColors.current
    val activeBg = if (ext.isDark) Color(0xFF191115) else MaterialTheme.colorScheme.surface
    val disabledBg = if (ext.isDark) Color(0xFF140D11) else MaterialTheme.colorScheme.surfaceVariant
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = if (enabled) activeBg else disabledBg,
        tonalElevation = 0.dp,
        border = BorderStroke(1.dp, ext.glassBorder),
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .let { if (testTag != null) it.testTag(testTag) else it }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier.weight(1f),
                contentAlignment = if (textAlign == TextAlign.Center) Alignment.Center else Alignment.CenterStart
            ) {
                if (value.isEmpty()) {
                    Text(
                        text = placeholder,
                        style = textStyle ?: MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f),
                        textAlign = textAlign,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                BasicTextField(
                    value = value,
                    onValueChange = onValueChange,
                    enabled = enabled,
                    singleLine = singleLine,
                    keyboardOptions = keyboardOptions,
                    visualTransformation = visualTransformation,
                    cursorBrush = SolidColor(FleearnMagentaBright),
                    textStyle = (textStyle ?: MaterialTheme.typography.bodyLarge).copy(
                        color = if (enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.85f),
                        textAlign = textAlign
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
            }
            if (trailingContent != null) {
                Spacer(Modifier.width(8.dp))
                trailingContent()
            }
        }
    }
}

@Composable
fun FleearnCompactSearchField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    testTag: String? = null
) {
    val ext = LocalFleearnColors.current
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        tonalElevation = 0.dp,
        border = BorderStroke(1.dp, ext.glassBorder),
        modifier = modifier
            .height(48.dp)
            .let { if (testTag != null) it.testTag(testTag) else it }
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Outlined.Search,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp)
            )
            Spacer(Modifier.width(10.dp))
            Box(
                modifier = Modifier.weight(1f),
                contentAlignment = Alignment.CenterStart
            ) {
                if (value.isEmpty()) {
                    Text(
                        text = placeholder,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                BasicTextField(
                    value = value,
                    onValueChange = onValueChange,
                    singleLine = true,
                    keyboardOptions = keyboardOptions,
                    cursorBrush = SolidColor(FleearnMagentaBright),
                    textStyle = MaterialTheme.typography.bodyLarge.copy(
                        color = MaterialTheme.colorScheme.onSurface
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

@Composable
fun DashedEmptyStateCard(
    icon: ImageVector,
    title: String,
    subtitle: String? = null,
    modifier: Modifier = Modifier
) {
    val ext = LocalFleearnColors.current
    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f))
            .dashedRoundedBorder(color = ext.dashedBorder, cornerRadius = 22.dp)
            .padding(horizontal = 24.dp, vertical = 34.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(28.dp)
            )
            Spacer(Modifier.height(10.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            if (!subtitle.isNullOrBlank()) {
                Spacer(Modifier.height(4.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

@Composable
fun FleearnTopUserHeader(
    profile: UserProfile?,
    onNotificationsClick: () -> Unit,
    onDepositClick: () -> Unit,
    modifier: Modifier = Modifier,
    unreadNotificationCount: Int = 0
) {
    val ext = LocalFleearnColors.current
    val activePlan = profile?.activePlan ?: PlanTier.NONE
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        AsyncImage(
            model = profile?.profilePhotoUrl ?: R.drawable.ic_fleearn_brand_logo,
            contentDescription = "User profile photo",
            placeholder = painterResource(id = R.drawable.ic_fleearn_brand_logo),
            error = painterResource(id = R.drawable.ic_fleearn_brand_logo),
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .size(46.dp)
                .clip(CircleShape)
                .border(1.5.dp, FleearnMagenta, CircleShape)
        )
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = profile?.name ?: "Fleearn Member",
                    style = MaterialTheme.typography.titleMedium,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (profile?.hasBlueVerifyBadge == true || activePlan.hasBlueVerifyBadge) {
                    Spacer(modifier = Modifier.width(6.dp))
                    Icon(
                        imageVector = Icons.Outlined.Verified,
                        contentDescription = "Verified Badge",
                        tint = FleearnMagentaBright,
                        modifier = Modifier.size(17.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.height(3.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = profile?.uid ?: "0000000000",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = LocalFleearnFontFamily.current,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 11.5.sp
                    )
                )
                Spacer(modifier = Modifier.width(8.dp))
                Surface(
                    shape = RoundedCornerShape(50),
                    color = ext.softAccentBg,
                    tonalElevation = 0.dp
                ) {
                    Text(
                        text = activePlan.displayName.uppercase(),
                        color = FleearnMagentaBright,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.7.sp,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                    )
                }
            }
        }
        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.surfaceVariant,
            tonalElevation = 0.dp,
            border = BorderStroke(1.dp, ext.glassBorder),
            modifier = Modifier
                .size(44.dp)
                .clip(CircleShape)
                .clickable(onClick = onNotificationsClick)
                .testTag("header_notifications_btn")
        ) {
            Box(contentAlignment = Alignment.Center) {
                BadgedBox(
                    badge = {
                        if (unreadNotificationCount > 0) {
                            Badge(
                                containerColor = FleearnMagenta,
                                contentColor = Color.White
                            ) {
                                Text(
                                    text = if (unreadNotificationCount > 9) "9+" else unreadNotificationCount.toString(),
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Notifications,
                        contentDescription = "Notifications",
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
        Spacer(modifier = Modifier.width(8.dp))
        Box(
            modifier = Modifier
                .size(42.dp)
                .clip(CircleShape)
                .brandGradientBackground()
                .clickable(onClick = onDepositClick)
                .testTag("header_deposit_plus_btn"),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Outlined.Add,
                contentDescription = "Deposit Money",
                tint = Color.White,
                modifier = Modifier.size(22.dp)
            )
        }
    }
}

data class NavTabSpec(
    val route: String,
    val label: String,
    val icon: ImageVector,
    val isBoldCenter: Boolean = false
)

@Composable
fun FloatingGlassBottomNavBar(
    tabs: List<NavTabSpec>,
    selectedRoute: String,
    onSelect: (String) -> Unit,
    lastInteractionTick: Long = 0L,
    modifier: Modifier = Modifier
) {
    val ext = LocalFleearnColors.current
    var isFrozen by remember { mutableStateOf(false) }

    LaunchedEffect(lastInteractionTick) {
        isFrozen = false
        kotlinx.coroutines.delay(8000L)
        isFrozen = true
    }

    val frostAlpha by animateFloatAsState(
        targetValue = if (isFrozen) 1f else 0f,
        animationSpec = tween(durationMillis = if (isFrozen) 1250 else 280),
        label = "nav_frost_alpha"
    )

    val baseSurface = if (ext.isDark) Color(0xFF14111A).copy(alpha = 0.64f) else Color(0xFFFFFFFF).copy(alpha = 0.78f)
    val iceTint = if (ext.isDark) Color(0xFF9BE7FF).copy(alpha = 0.14f) else Color(0xFFCDEEFF).copy(alpha = 0.34f)
    val frostedBg = lerp(baseSurface, iceTint, frostAlpha * 0.45f)
    val borderColor = lerp(
        if (ext.isDark) Color.White.copy(alpha = 0.16f) else Color(0xFFCBD5E1).copy(alpha = 0.75f),
        Color(0xFFB5ECFF).copy(alpha = 0.85f),
        frostAlpha
    )
    val activeColor = MaterialTheme.colorScheme.primary
    val inactiveColor = if (ext.isDark) Color(0xFFC4C4CE) else Color(0xFF525866)
    val capsuleShape = RoundedCornerShape(28.dp)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.navigationBars)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = capsuleShape,
            color = frostedBg,
            border = BorderStroke(1.1.dp, borderColor),
            tonalElevation = 0.dp,
            shadowElevation = if (ext.isDark) 14.dp else 10.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                if (ext.isDark) Color.White.copy(alpha = 0.08f + 0.08f * frostAlpha)
                                else Color.White.copy(alpha = 0.36f + 0.16f * frostAlpha),
                                Color.Transparent
                            )
                        )
                    )
                    .drawWithContent {
                        drawContent()
                        if (frostAlpha > 0.01f) {
                            val w = size.width
                            val h = size.height
                            val crackColor = Color(0xFFD8F6FF).copy(alpha = 0.58f * frostAlpha)
                            val rimFrost = Color(0xFFEAFBFF).copy(alpha = 0.32f * frostAlpha)

                            // Crystalline frost sheen along top & bottom edges
                            drawLine(
                                brush = Brush.horizontalGradient(
                                    listOf(Color.Transparent, rimFrost, Color.Transparent)
                                ),
                                start = Offset(w * 0.06f, 2.dp.toPx()),
                                end = Offset(w * 0.94f, 2.dp.toPx()),
                                strokeWidth = 2.dp.toPx(),
                                cap = StrokeCap.Round
                            )

                            // Left corner frost cracks
                            val leftCrack = Path().apply {
                                moveTo(0f, h * 0.28f)
                                lineTo(w * 0.045f, h * 0.36f)
                                lineTo(w * 0.07f, h * 0.18f)
                                moveTo(w * 0.045f, h * 0.36f)
                                lineTo(w * 0.095f, h * 0.48f)
                                moveTo(w * 0.015f, h * 0.72f)
                                lineTo(w * 0.062f, h * 0.62f)
                            }
                            drawPath(
                                path = leftCrack,
                                color = crackColor,
                                style = Stroke(width = 1.25.dp.toPx(), cap = StrokeCap.Round)
                            )

                            // Right corner frost cracks
                            val rightCrack = Path().apply {
                                moveTo(w, h * 0.30f)
                                lineTo(w * 0.955f, h * 0.40f)
                                lineTo(w * 0.925f, h * 0.20f)
                                moveTo(w * 0.955f, h * 0.40f)
                                lineTo(w * 0.905f, h * 0.54f)
                                moveTo(w * 0.985f, h * 0.75f)
                                lineTo(w * 0.935f, h * 0.65f)
                            }
                            drawPath(
                                path = rightCrack,
                                color = crackColor,
                                style = Stroke(width = 1.25.dp.toPx(), cap = StrokeCap.Round)
                            )

                            // Delicate top-center & bottom-center ice crystal veins
                            val crystalVeins = Path().apply {
                                moveTo(w * 0.22f, 0f)
                                lineTo(w * 0.24f, h * 0.16f)
                                lineTo(w * 0.21f, h * 0.25f)
                                moveTo(w * 0.76f, h)
                                lineTo(w * 0.74f, h * 0.84f)
                                lineTo(w * 0.78f, h * 0.74f)
                            }
                            drawPath(
                                path = crystalVeins,
                                color = crackColor.copy(alpha = 0.42f * frostAlpha),
                                style = Stroke(width = 1.05.dp.toPx(), cap = StrokeCap.Round)
                            )
                        }
                    }
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 6.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    tabs.forEach { tab ->
                        val selected = tab.route == selectedRoute
                        val fgColor = if (selected) activeColor else inactiveColor
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(20.dp))
                                .clickable { onSelect(tab.route) }
                                .testTag("nav_tab_${tab.route}")
                        ) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(
                                        if (selected) activeColor.copy(alpha = if (ext.isDark) 0.16f else 0.12f)
                                        else Color.Transparent
                                    )
                                    .padding(horizontal = 12.dp, vertical = 3.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = tab.icon,
                                    contentDescription = tab.label,
                                    tint = fgColor,
                                    modifier = Modifier.size(21.dp)
                                )
                            }
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = tab.label,
                                color = fgColor,
                                fontSize = 10.5.sp,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun RotatingPublisherAdBox(
    ads: List<AdBannerItem>,
    intervalMs: Long = 5000L,
    onAdClick: (AdBannerItem) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val ext = LocalFleearnColors.current
    if (ads.isEmpty()) {
        Surface(
            modifier = modifier
                .fillMaxWidth()
                .height(142.dp),
            shape = RoundedCornerShape(22.dp),
            tonalElevation = 0.dp,
            border = BorderStroke(1.dp, ext.glassBorder),
            color = MaterialTheme.colorScheme.surfaceVariant
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.radialGradient(
                            colors = listOf(ext.heroGlow.copy(alpha = 0.45f), MaterialTheme.colorScheme.surfaceVariant),
                            radius = 650f
                        )
                    ),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "S P O N S O R E D   S P A C E",
                    style = MaterialTheme.typography.labelLarge,
                    fontSize = 12.sp,
                    letterSpacing = 2.8.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        return
    }
    var index by remember(ads) { mutableIntStateOf(0) }
    LaunchedEffect(ads) {
        while (true) {
            delay(intervalMs)
            index = (index + 1) % ads.size
        }
    }
    val ad = ads[index % ads.size]
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .height(142.dp)
            .clip(RoundedCornerShape(22.dp))
            .clickable { onAdClick(ad) },
        shape = RoundedCornerShape(22.dp),
        tonalElevation = 0.dp,
        border = BorderStroke(1.dp, ext.glassBorder),
        color = MaterialTheme.colorScheme.surfaceVariant
    ) {
        AnimatedContent(targetState = ad, label = "ad_rotate") { current ->
            Box(modifier = Modifier.fillMaxSize()) {
                AsyncImage(
                    model = current.mediaUrl,
                    contentDescription = current.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.horizontalGradient(
                                listOf(Color.Black.copy(alpha = 0.72f), Color.Transparent)
                            )
                        )
                        .padding(16.dp),
                    contentAlignment = Alignment.BottomStart
                ) {
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = if (current.isVideo) "SPONSORED VIDEO" else "SPONSORED",
                                color = FleearnMagentaBright,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 1.sp
                            )
                            if (!current.targetUrl.isNullOrBlank()) {
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = "Tap to open ↗",
                                    color = Color.White.copy(alpha = 0.85f),
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        }
                        Text(
                            text = current.title,
                            color = Color.White,
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

val LocalCompanyConfig = staticCompositionLocalOf { CompanyConfig() }

@Composable
fun FleearnCompanyFooter(modifier: Modifier = Modifier) {
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            nowMs = System.currentTimeMillis()
            delay(1000L)
        }
    }
    val localClock = remember(nowMs) {
        val sdf = java.text.SimpleDateFormat("EEE, dd MMM yyyy • HH:mm:ss", java.util.Locale.ENGLISH)
        sdf.format(java.util.Date(nowMs))
    }
    val utcClock = remember(nowMs) {
        val sdf = java.text.SimpleDateFormat("HH:mm:ss 'UTC'", java.util.Locale.ENGLISH)
        sdf.timeZone = java.util.TimeZone.getTimeZone("UTC")
        sdf.format(java.util.Date(nowMs))
    }
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 18.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = localClock,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.primary,
            textAlign = TextAlign.Center,
            modifier = Modifier.testTag("home_live_international_clock")
        )
        Text(
            text = "International Time: $utcClock",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
fun DepositScreen(
    currentBalanceBdt: Double,
    isLoading: Boolean,
    onBack: () -> Unit,
    onViewHistory: () -> Unit,
    onInitiateDeposit: (Double) -> Unit
) {
    BackHandler(onBack = onBack)
    val currency = LocalAppCurrency.current
    val ext = LocalFleearnColors.current
    var amountText by remember { mutableStateOf("") }
    val amountVal = amountText.toDoubleOrNull() ?: 0.0
    val presetAmounts = listOf(100, 250, 500, 1000, 2000)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(bottom = 118.dp)
    ) {
        FleearnBackHeader(
            title = "Deposit",
            subtitle = "Current balance ${formatMoney(currentBalanceBdt, currency)}",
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
            FleearnTrackedLabel("AMOUNT (${currency.code})")
            FleearnDarkInputField(
                value = amountText,
                onValueChange = { amountText = it.filter { ch -> ch.isDigit() || ch == '.' } },
                placeholder = "Minimum 50",
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                textAlign = TextAlign.Center,
                textStyle = MaterialTheme.typography.titleLarge.copy(fontSize = 18.sp, fontWeight = FontWeight.Bold),
                testTag = "deposit_amount_input"
            )

            Spacer(Modifier.height(14.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                presetAmounts.forEach { preset ->
                    val selected = amountText == preset.toString()
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = if (selected) ext.softAccentBg else Color(0xFF191115),
                        tonalElevation = 0.dp,
                        border = BorderStroke(1.dp, if (selected) FleearnMagenta else ext.glassBorder),
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(50))
                            .clickable { amountText = preset.toString() }
                    ) {
                        Box(
                            modifier = Modifier.padding(vertical = 10.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "$preset",
                                color = if (selected) FleearnMagentaBright else MaterialTheme.colorScheme.onSurface,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(18.dp))
            FleearnPrimaryButton(
                text = if (isLoading) "Connecting..." else "Deposit",
                enabled = !isLoading && amountVal >= 50.0,
                onClick = { onInitiateDeposit(amountVal) },
                modifier = Modifier.fillMaxWidth(),
                testTag = "deposit_submit_btn"
            )

            Spacer(Modifier.height(14.dp))
            Row(
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .clip(RoundedCornerShape(12.dp))
                    .clickable(onClick = onViewHistory)
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Outlined.VerifiedUser,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = "View deposit history",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
fun FleearnDepositPreparingDialog() {
    val ext = LocalFleearnColors.current
    Dialog(
        onDismissRequest = {},
        properties = DialogProperties(dismissOnBackPress = false, dismissOnClickOutside = false)
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, ext.glassBorder),
            tonalElevation = 8.dp
        ) {
            Column(
                modifier = Modifier
                    .padding(horizontal = 28.dp, vertical = 24.dp)
                    .widthIn(min = 220.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                CircularProgressIndicator(color = FleearnMagenta)
                Text(
                    text = "Loading deposit page...",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = LocalFleearnStrings.current.preparingPaymentText,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun InAppWebPortalDialog(
    title: String,
    url: String,
    checkoutRef: DepositCreateResponse? = null,
    onPaymentCompleted: (String, String?) -> Unit = { _, _ -> },
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val ext = LocalFleearnColors.current
    fun extractTxnId(rawUrl: String): String? {
        val normalized = if (rawUrl.indexOf('?') != -1) {
            val first = rawUrl.indexOf('?')
            rawUrl.substring(0, first + 1) + rawUrl.substring(first + 1).replace('?', '&')
        } else rawUrl
        val uri = runCatching { normalized.toUri() }.getOrNull()
        val keys = listOf("transactionId", "transaction_id", "txnId", "trx_id", "payment_id", "val_id")
        val fromUri = uri?.let { u ->
            keys.firstNotNullOfOrNull { k -> u.getQueryParameter(k)?.trim()?.takeIf { it.isNotEmpty() } }
        }
        if (!fromUri.isNullOrBlank()) return fromUri
        val regex = Regex("(?:transactionId|transaction_id|txnId|trx_id|payment_id|val_id)=([^&#?]+)", RegexOption.IGNORE_CASE)
        val fromRegex = regex.find(rawUrl)?.groupValues?.getOrNull(1)?.trim()?.takeIf { it.isNotEmpty() }
        if (!fromRegex.isNullOrBlank()) return fromRegex
        val seg = uri?.lastPathSegment?.trim().orEmpty()
        if (seg.length >= 6 && uri?.host?.contains("nagorikpay", ignoreCase = true) == true &&
            seg.lowercase() !in setOf("execute", "checkout", "payment", "pay", "success", "cancel")
        ) {
            return seg
        }
        return null
    }

    var currentWebUrl by remember(url) { mutableStateOf(url) }
    var capturedTxnId by remember(url) { mutableStateOf(extractTxnId(url)) }
    var hasCompleted by remember(url) { mutableStateOf(false) }
    var showMenu by remember { mutableStateOf(false) }
    var rendererCrashed by remember(url) { mutableStateOf(false) }
    var crashRetryCount by remember(url) { mutableIntStateOf(0) }
    var webReloadKey by remember(url) { mutableIntStateOf(0) }
    var isWebPageLoaded by remember(url, webReloadKey) { mutableStateOf(checkoutRef == null) }

    LaunchedEffect(url, webReloadKey) {
        if (checkoutRef != null && !isWebPageLoaded) {
            kotlinx.coroutines.delay(12000L)
            isWebPageLoaded = true
        }
    }

    val useSoftwareLayer = remember(crashRetryCount) {
        crashRetryCount > 0 ||
            Build.FINGERPRINT.contains("generic", ignoreCase = true) ||
            Build.FINGERPRINT.contains("emulator", ignoreCase = true) ||
            Build.MODEL.contains("Emulator", ignoreCase = true) ||
            Build.MODEL.contains("Android SDK built for", ignoreCase = true) ||
            Build.HARDWARE.contains("ranchu", ignoreCase = true) ||
            Build.HARDWARE.contains("goldfish", ignoreCase = true)
    }

    fun inspectUrl(rawUrl: String) {
        if (rawUrl.isNotBlank() && !rawUrl.startsWith("nagorik-preview://")) {
            currentWebUrl = rawUrl
        }
        val txn = extractTxnId(rawUrl)
        if (!txn.isNullOrBlank()) {
            capturedTxnId = txn
        }
        if (checkoutRef != null && !hasCompleted) {
            val isSuccessUrl = rawUrl.contains("nagorikpay/success", ignoreCase = true) ||
                rawUrl.contains("status=completed", ignoreCase = true) ||
                rawUrl.contains("status=success", ignoreCase = true) ||
                rawUrl.contains("payment_status=paid", ignoreCase = true) ||
                rawUrl.contains("/success", ignoreCase = true) ||
                rawUrl.contains("completed", ignoreCase = true)
            if (isSuccessUrl) {
                hasCompleted = true
                onPaymentCompleted(checkoutRef.transactionRef, capturedTxnId ?: txn)
            } else if (rawUrl.contains("nagorikpay/cancel", ignoreCase = true) || rawUrl.contains("/cancel", ignoreCase = true)) {
                hasCompleted = true
                onDismiss()
            }
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            topBar = {
                @OptIn(ExperimentalMaterial3Api::class)
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background,
                        titleContentColor = MaterialTheme.colorScheme.onBackground,
                        navigationIconContentColor = MaterialTheme.colorScheme.onBackground
                    ),
                    title = { Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    navigationIcon = {
                        IconButton(onClick = onDismiss) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Close")
                        }
                    },
                    actions = {
                        Box {
                            IconButton(
                                onClick = { showMenu = true },
                                modifier = Modifier.testTag("web_portal_more_btn")
                            ) {
                                Icon(Icons.Filled.MoreVert, contentDescription = "Browser Options")
                            }
                            DropdownMenu(
                                expanded = showMenu,
                                onDismissRequest = { showMenu = false }
                            ) {
                                DropdownMenuItem(
                                    text = { Text("Open in External Browser") },
                                    leadingIcon = { Icon(Icons.Outlined.OpenInNew, contentDescription = null) },
                                    onClick = {
                                        showMenu = false
                                        runCatching {
                                            context.startActivity(Intent(Intent.ACTION_VIEW, currentWebUrl.toUri()))
                                        }
                                    }
                                )
                            }
                        }
                    }
                )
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
                        text = "Web page renderer stopped",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "The embedded browser process was interrupted. Reload the page or open it in your external browser.",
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
                                    context.startActivity(Intent(Intent.ACTION_VIEW, currentWebUrl.toUri()))
                                }
                            }
                        ) {
                            Text("External Browser")
                        }
                    }
                }
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(inner)
                ) {
                    key(url, webReloadKey) {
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
                                            val wasCompleted = hasCompleted
                                            inspectUrl(nextUrl)
                                            if (checkoutRef != null && !wasCompleted && hasCompleted) {
                                                return true
                                            }
                                            val scheme = request?.url?.scheme?.lowercase().orEmpty()
                                            if (scheme.isNotEmpty() && scheme !in setOf("http", "https", "about", "data", "blob", "nagorik-preview")) {
                                                runCatching {
                                                    ctx.startActivity(Intent(Intent.ACTION_VIEW, nextUrl.toUri()))
                                                }
                                                return true
                                            }
                                            return false
                                        }

                                        override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                                            super.onPageStarted(view, url, favicon)
                                            if (!url.isNullOrBlank()) inspectUrl(url)
                                        }

                                        override fun onPageFinished(view: WebView?, url: String?) {
                                            super.onPageFinished(view, url)
                                            isWebPageLoaded = true
                                            if (!url.isNullOrBlank()) inspectUrl(url)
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
                                    if (url.startsWith("nagorik-preview://") && checkoutRef != null) {
                                        val parsedName = url.toUri().getQueryParameter("name")?.takeIf { it.isNotBlank() } ?: "Fleearn Member"
                                        val html = com.example.data.remote.NagorikPayGateway.buildPreviewCheckoutHtml(
                                            transactionRef = checkoutRef.transactionRef,
                                            amountBdt = checkoutRef.amountBdt,
                                            userName = parsedName
                                        )
                                        loadDataWithBaseURL("https://fleearn.site/", html, "text/html", "UTF-8", null)
                                    } else if (url.isNotBlank()) {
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
                            modifier = Modifier.fillMaxSize()
                        )
                    }

                    if (checkoutRef != null && !isWebPageLoaded) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(MaterialTheme.colorScheme.background.copy(alpha = 0.94f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Surface(
                                shape = RoundedCornerShape(24.dp),
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, ext.glassBorder),
                                tonalElevation = 8.dp,
                                modifier = Modifier.padding(horizontal = 24.dp)
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 28.dp, vertical = 24.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(14.dp)
                                ) {
                                    CircularProgressIndicator(color = FleearnMagenta)
                                    Text(
                                        text = "Loading deposit page...",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        textAlign = TextAlign.Center
                                    )
                                    Text(
                                        text = "Preparing secure checkout. Please wait a moment...",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        textAlign = TextAlign.Center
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

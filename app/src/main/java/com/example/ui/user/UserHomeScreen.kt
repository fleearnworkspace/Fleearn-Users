package com.example.ui.user

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.TrendingUp
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.core.localization.AppCurrency
import com.example.core.localization.LocalAppCurrency
import com.example.core.localization.LocalFleearnStrings
import com.example.core.localization.convertAmountFromBdt
import com.example.core.localization.formatAmountNumber
import com.example.domain.model.BannerItem
import com.example.domain.model.PlanTier
import com.example.domain.model.UserProfile
import com.example.ui.components.FleearnCompanyFooter
import com.example.ui.components.FleearnLuxuryCard
import com.example.ui.components.FleearnTopUserHeader
import com.example.ui.components.brandGradientBackground
import com.example.ui.theme.*
import kotlinx.coroutines.delay
import java.util.Locale

enum class HomeQuickAction {
    WITHDRAW,
    TARGET_BONUS,
    REFERRAL,
    COURSE,
    POST_GIGS,
    FREELANCE_COURSE,
    VIEW_MARKETPLACE,
    POST_JOB,
    NOTICE,
    LEADERBOARD,
    TEAM,
    TYPING_JOB,
    ADS_VIEW,
    SMM,
    QUIZ_JOB,
    ROASTING_CAMPAIGN
}

@Composable
fun UserHomeScreen(
    profile: UserProfile?,
    banners: List<BannerItem>,
    unreadNotificationCount: Int = 0,
    onNotificationsClick: () -> Unit,
    onDepositClick: () -> Unit,
    onActivatePlanClick: () -> Unit,
    onQuickAction: (HomeQuickAction) -> Unit,
    onBannerClick: (BannerItem) -> Unit = {}
) {
    val strings = LocalFleearnStrings.current
    val currency = LocalAppCurrency.current
    val ext = LocalFleearnColors.current

    val actions = remember(strings) {
        listOf(
            // Row 1 — Wallet & Rewards
            Triple(HomeQuickAction.WITHDRAW, strings.withdrawTitle, Icons.Outlined.AccountBalanceWallet),
            Triple(HomeQuickAction.TARGET_BONUS, strings.targetBonusTitle, Icons.Outlined.Adjust),
            Triple(HomeQuickAction.REFERRAL, strings.referralTitle, Icons.Outlined.GroupAdd),
            Triple(HomeQuickAction.COURSE, strings.courseTitle, Icons.Outlined.DynamicFeed),
            // Row 2 — Freelancing Marketplace (Winterlands 2026)
            Triple(HomeQuickAction.POST_GIGS, "Post Gigs", Icons.Outlined.WorkOutline),
            Triple(HomeQuickAction.FREELANCE_COURSE, "Course", Icons.Outlined.School),
            Triple(HomeQuickAction.VIEW_MARKETPLACE, "Marketplace", Icons.Outlined.Storefront),
            Triple(HomeQuickAction.POST_JOB, strings.postJobTitle, Icons.Outlined.AddBox),
            // Row 3 — Daily Tasks
            Triple(HomeQuickAction.TYPING_JOB, strings.typingJobTitle, Icons.Outlined.Edit),
            Triple(HomeQuickAction.ADS_VIEW, strings.adsViewTitle, Icons.Outlined.PlayCircle),
            Triple(HomeQuickAction.SMM, strings.smmTitle, Icons.Outlined.Share),
            Triple(HomeQuickAction.QUIZ_JOB, strings.quizJobTitle, Icons.Outlined.Quiz),
            // Row 4 — Community & Campaigns
            Triple(HomeQuickAction.NOTICE, strings.noticeTitle, Icons.Outlined.Campaign),
            Triple(HomeQuickAction.LEADERBOARD, strings.leaderboardTitle, Icons.Outlined.EmojiEvents),
            Triple(HomeQuickAction.TEAM, strings.teamTitle, Icons.Outlined.Group),
            Triple(HomeQuickAction.ROASTING_CAMPAIGN, strings.roastingCampaignTitle, Icons.Outlined.Whatshot)
        )
    }

    val balanceNum = convertAmountFromBdt(profile?.balanceBdt ?: 0.0, currency)
    val balanceFormatted = formatAmountNumber(balanceNum)
    val withdrawnFormatted = formatAmountNumber(convertAmountFromBdt(profile?.totalWithdrawnBdt ?: 0.0, currency))

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 116.dp)
    ) {
        item {
            FleearnTopUserHeader(
                profile = profile,
                onNotificationsClick = onNotificationsClick,
                onDepositClick = onDepositClick,
                unreadNotificationCount = unreadNotificationCount
            )
        }

        // Hero Balance Card with subtle radial plum-burgundy highlight & 3 right-aligned metrics
        item {
            Surface(
                shape = RoundedCornerShape(24.dp),
                border = BorderStroke(1.dp, ext.glassBorder),
                color = MaterialTheme.colorScheme.surfaceVariant,
                tonalElevation = 0.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp)
            ) {
                Box(
                    modifier = Modifier
                        .background(
                            Brush.radialGradient(
                                colors = listOf(ext.heroGlow.copy(alpha = 0.7f), MaterialTheme.colorScheme.surfaceVariant),
                                center = Offset(660f, 100f),
                                radius = 780f
                            )
                        )
                        .padding(horizontal = 20.dp, vertical = 22.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1.3f)) {
                            Text(
                                text = "B A L A N C E",
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 2.4.sp
                            )
                            Spacer(Modifier.height(6.dp))
                            Row(verticalAlignment = Alignment.Bottom) {
                                Text(
                                    text = balanceFormatted,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    fontFamily = LocalFleearnFontFamily.current,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 31.sp,
                                    lineHeight = 35.sp,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier
                                        .weight(1f, fill = false)
                                        .testTag("home_authentic_balance")
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = currency.code,
                                    color = FleearnMagentaBright,
                                    fontFamily = LocalFleearnFontFamily.current,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp,
                                    maxLines = 1,
                                    softWrap = false,
                                    modifier = Modifier.padding(bottom = 5.dp)
                                )
                            }
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = "Withdraw: $withdrawnFormatted ${currency.code} • ${profile?.monthlyWithdrawalsUsed ?: 0} this month",
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                fontSize = 11.5.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Column(
                            horizontalAlignment = Alignment.End,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            HeroMetricRow(
                                icon = Icons.AutoMirrored.Outlined.TrendingUp,
                                iconTint = FleearnMagentaBright,
                                value = withdrawnFormatted,
                                label = "total"
                            )
                            HeroMetricRow(
                                icon = Icons.Outlined.LocalFireDepartment,
                                iconTint = ext.warningAmber,
                                value = "${profile?.loginStreakDays ?: 0}",
                                label = "day streak"
                            )
                            HeroMetricRow(
                                icon = Icons.Outlined.AccountBalanceWallet,
                                iconTint = ext.profitGreen,
                                value = "${profile?.accountAgeDays ?: 0}",
                                label = "days old"
                            )
                        }
                    }
                }
            }
        }

        // Sponsored Space / Banner Carousel (preserving clean dark luxury proportions)
        item {
            Spacer(Modifier.height(12.dp))
            Box(modifier = Modifier.padding(horizontal = 16.dp)) {
                HomeBannerCarousel(
                    banners = banners.take(10),
                    onBannerClick = onBannerClick
                )
            }
        }

        // Sleek dark-luxury Activate Your ID notice strip when plan is FREE/NONE
        if (profile == null || profile.activePlan == PlanTier.NONE) {
            item {
                Spacer(Modifier.height(10.dp))
                FleearnLuxuryCard(
                    onClick = onActivatePlanClick,
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .testTag("activate_id_banner")
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(ext.softAccentBg),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Outlined.LockOpen,
                                contentDescription = null,
                                tint = FleearnMagentaBright,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Text(
                            text = strings.activateIdBanner,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.weight(1f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(Modifier.width(8.dp))
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .brandGradientBackground()
                                .padding(horizontal = 14.dp, vertical = 7.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "Activate",
                                color = Color.White,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }
        }

        // Quick Action Boxes (4 columns per row — balanced 4x4 grid)
        item {
            Spacer(Modifier.height(14.dp))
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                actions.chunked(4).forEach { rowItems ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        rowItems.forEach { (action, label, icon) ->
                            QuickActionTile(
                                label = label,
                                icon = icon,
                                onClick = { onQuickAction(action) },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("quick_action_${action.name.lowercase()}")
                            )
                        }
                        repeat((4 - rowItems.size).coerceAtLeast(0)) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
        }

        // Daily Activity Progress Card
        item {
            Spacer(Modifier.height(14.dp))
            val secs = (profile?.dailyActivitySeconds ?: 0).coerceAtLeast(0)
            val pct = maxOf(
                (profile?.dailyActivityPercent ?: 0),
                ((secs * 100.0) / 7200.0).toInt()
            ).coerceIn(0, 100)
            val mins = secs / 60
            FleearnLuxuryCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .testTag("user_daily_activity_card")
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(strings.dailyActivityLabel, style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = "2h Daily Goal · ${mins}m / 120m active",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Text("$pct%", color = FleearnMagentaBright, fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.height(10.dp))
                LinearProgressIndicator(
                    progress = { pct / 100f },
                    color = FleearnMagenta,
                    trackColor = ext.softAccentBg,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(CircleShape)
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    text = if (pct >= 100) {
                        "Daily 2-hour activity target completed! Great consistency."
                    } else {
                        "Stay active in the app for 2 hours daily to hit 100%."
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // Company Footer
        item {
            FleearnCompanyFooter(modifier = Modifier.padding(horizontal = 16.dp))
        }
    }
}

@Composable
private fun HeroMetricRow(
    icon: ImageVector,
    iconTint: Color,
    value: String,
    label: String
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, contentDescription = null, tint = iconTint, modifier = Modifier.size(15.dp))
        Spacer(Modifier.width(6.dp))
        Text(
            text = value,
            color = MaterialTheme.colorScheme.onSurface,
            fontSize = 12.5.sp,
            fontWeight = FontWeight.Bold
        )
        Spacer(Modifier.width(4.dp))
        Text(
            text = label,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontSize = 11.5.sp
        )
    }
}

@Composable
private fun QuickActionTile(
    label: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = LocalFleearnColors.current
    FleearnLuxuryCard(
        cornerRadius = 18.dp,
        contentPadding = PaddingValues(horizontal = 4.dp, vertical = 8.dp),
        onClick = onClick,
        modifier = modifier.height(92.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(ext.softAccentBg),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = FleearnMagentaBright,
                    modifier = Modifier.size(19.dp)
                )
            }
            Spacer(Modifier.height(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontSize = 10.sp,
                lineHeight = 12.sp,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun HomeBannerCarousel(
    banners: List<BannerItem>,
    intervalMs: Long = 4000L,
    onBannerClick: (BannerItem) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val ext = LocalFleearnColors.current
    if (banners.isEmpty()) {
        Surface(
            shape = RoundedCornerShape(22.dp),
            border = BorderStroke(1.dp, ext.glassBorder),
            color = MaterialTheme.colorScheme.surfaceVariant,
            tonalElevation = 0.dp,
            modifier = modifier
                .fillMaxWidth()
                .aspectRatio(16f / 7f)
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
    var idx by remember(banners) { mutableIntStateOf(0) }
    LaunchedEffect(banners) {
        while (true) {
            delay(intervalMs)
            idx = (idx + 1) % banners.size
        }
    }
    val banner = banners[idx % banners.size]
    Surface(
        shape = RoundedCornerShape(22.dp),
        border = BorderStroke(1.dp, ext.glassBorder),
        tonalElevation = 0.dp,
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(16f / 7f)
            .clip(RoundedCornerShape(22.dp))
            .clickable(enabled = !banner.targetUrl.isNullOrBlank()) { onBannerClick(banner) }
    ) {
        AnimatedContent(targetState = banner, label = "home_banner") { current ->
            Box(modifier = Modifier.fillMaxSize()) {
                AsyncImage(
                    model = current.imageUrl,
                    contentDescription = current.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.65f))))
                        .padding(14.dp),
                    contentAlignment = Alignment.BottomStart
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Bottom
                    ) {
                        Text(current.title, color = Color.White, style = MaterialTheme.typography.titleMedium)
                        if (!current.targetUrl.isNullOrBlank()) {
                            Text(
                                text = "Open ↗",
                                color = FleearnMagentaBright,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }
    }
}

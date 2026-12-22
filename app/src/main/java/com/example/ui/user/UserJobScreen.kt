package com.example.ui.user

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.core.localization.LocalAppCurrency
import com.example.core.localization.LocalFleearnStrings
import com.example.core.localization.formatMoney
import com.example.data.remote.JobMarketplaceResponse
import com.example.domain.logic.FleearnDomainEngine
import com.example.domain.model.*
import com.example.ui.components.*
import com.example.ui.theme.FleearnMagentaBright
import com.example.ui.theme.LocalFleearnColors

@Composable
fun UserJobScreen(
    profile: UserProfile?,
    marketplace: JobMarketplaceResponse?,
    isLoading: Boolean,
    unreadNotificationCount: Int = 0,
    jobRegionFilter: String = "LOCAL",
    jobRateSort: String = "DEFAULT",
    onNotificationsClick: () -> Unit,
    onDepositClick: () -> Unit,
    onOpenSendMoney: () -> Unit,
    onOpenMobileRecharge: () -> Unit,
    onOpenDriveOffers: () -> Unit,
    onOpenGameTopUp: () -> Unit,
    onSetRegionFilter: (String) -> Unit = {},
    onSetRateSort: (String) -> Unit = {},
    onRefreshCategory: (String?) -> Unit,
    onAdClick: (AdBannerItem) -> Unit = {},
    onCreateMicroJob: (title: String, desc: String, catId: String, thumbs: List<Uri>, price: Double, slots: Int, regionType: String, proofFields: List<MicroJobProofField>) -> Unit,
    onSubmitJobProof: (jobId: String, proofText: String, proofUri: Uri?, proofEntries: List<MicroJobProofEntry>) -> Unit,
    onReportProblem: (title: String, desc: String, telegram: String) -> Unit = { _, _, _ -> }
) {
    val strings = LocalFleearnStrings.current
    val currency = LocalAppCurrency.current
    val ext = LocalFleearnColors.current
    val canWork = FleearnDomainEngine.canPerformWork(profile)

    var selectedCategoryId by remember { mutableStateOf<String?>(null) }
    var showCreateJob by remember { mutableStateOf(false) }
    var activeJobToSubmit by remember { mutableStateOf<MicroJob?>(null) }
    var showRateMenu by remember { mutableStateOf(false) }

    val jobs = remember(marketplace?.jobs, jobRateSort, jobRegionFilter) {
        val raw = marketplace?.jobs.orEmpty().filter {
            jobRegionFilter.isBlank() || it.regionType.equals(jobRegionFilter, ignoreCase = true)
        }
        when (jobRateSort) {
            "LOW_TO_HIGH" -> raw.sortedBy { it.pricePerSlotBdt }
            "HIGH_TO_LOW" -> raw.sortedByDescending { it.pricePerSlotBdt }
            else -> raw
        }
    }
    val publisherAds = marketplace?.publisherAds.orEmpty()

    activeJobToSubmit?.let { job ->
        MicroJobDetailScreen(
            job = job,
            isLoading = isLoading,
            canPerformWork = canWork,
            onBack = { activeJobToSubmit = null },
            onSubmitProof = { proofText, uri, entries ->
                activeJobToSubmit = null
                onSubmitJobProof(job.id, proofText, uri, entries)
            },
            onReportProblem = onReportProblem
        )
        return
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().imePadding(),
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

        // Top 4 Utility Boxes (Full-screen pages for Recharge, Drive Offers, Game TopUp)
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                JobTopBox(strings.sendMoneyTitle, Icons.AutoMirrored.Outlined.Send, onOpenSendMoney, Modifier.weight(1f))
                JobTopBox(strings.mobileRechargeTitle, Icons.Outlined.Smartphone, onOpenMobileRecharge, Modifier.weight(1f))
                JobTopBox("Drive Offer", Icons.Outlined.SimCard, onOpenDriveOffers, Modifier.weight(1f))
                JobTopBox(strings.topUpTitle, Icons.Outlined.SportsEsports, onOpenGameTopUp, Modifier.weight(1f))
            }
        }

        // Sponsored Space / Banner Ad Box
        item {
            Box(modifier = Modifier.padding(horizontal = 16.dp)) {
                RotatingPublisherAdBox(
                    ads = publisherAds,
                    intervalMs = 5000L,
                    onAdClick = onAdClick
                )
            }
        }

        // Compact header with tiny right-aligned Rate sort selector
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Micro Jobs (${jobs.size})",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                Box {
                    val rateLabel = when (jobRateSort) {
                        "LOW_TO_HIGH" -> "Rate: Low ↑"
                        "HIGH_TO_LOW" -> "Rate: High ↓"
                        else -> "Rate"
                    }
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = if (jobRateSort == "DEFAULT") MaterialTheme.colorScheme.surfaceVariant else ext.softAccentBg,
                        border = BorderStroke(
                            1.dp,
                            if (jobRateSort == "DEFAULT") ext.glassBorder else com.example.ui.theme.FleearnMagenta
                        ),
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .clickable { showRateMenu = true }
                            .testTag("job_rate_sort_btn")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        ) {
                            Icon(
                                Icons.Outlined.SwapVert,
                                contentDescription = "Sort by Rate",
                                tint = if (jobRateSort == "DEFAULT") MaterialTheme.colorScheme.onSurfaceVariant else FleearnMagentaBright,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = rateLabel,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = if (jobRateSort == "DEFAULT") MaterialTheme.colorScheme.onSurfaceVariant else FleearnMagentaBright
                            )
                        }
                    }
                    DropdownMenu(
                        expanded = showRateMenu,
                        onDismissRequest = { showRateMenu = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text("Default Rate", fontSize = 13.sp) },
                            onClick = { showRateMenu = false; onSetRateSort("DEFAULT") }
                        )
                        DropdownMenuItem(
                            text = { Text("Lowest Rate", fontSize = 13.sp) },
                            onClick = { showRateMenu = false; onSetRateSort("LOW_TO_HIGH") }
                        )
                        DropdownMenuItem(
                            text = { Text("Highest Rate", fontSize = 13.sp) },
                            onClick = { showRateMenu = false; onSetRateSort("HIGH_TO_LOW") }
                        )
                    }
                }
            }
        }

        // Local / International Region Toggle
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf("LOCAL" to "Local", "INTERNATIONAL" to "International").forEach { (code, label) ->
                    JobCategoryPill(
                        label = label,
                        selected = jobRegionFilter.equals(code, ignoreCase = true),
                        onClick = { onSetRegionFilter(code) }
                    )
                }
            }
        }

        // Categories + Sleek Create Post Pill Button
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    JobCategoryPill(
                        label = "All jobs",
                        selected = selectedCategoryId == null,
                        onClick = { selectedCategoryId = null; onRefreshCategory(null) }
                    )
                    marketplace?.categories.orEmpty().forEach { cat ->
                        JobCategoryPill(
                            label = cat.name,
                            selected = selectedCategoryId == cat.id,
                            onClick = { selectedCategoryId = cat.id; onRefreshCategory(cat.id) }
                        )
                    }
                }
                Spacer(Modifier.width(8.dp))
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .brandGradientBackground(enabled = canWork)
                        .clickable(enabled = canWork) { showCreateJob = true }
                        .testTag("job_create_post_btn")
                        .padding(horizontal = 14.dp, vertical = 9.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(Icons.Outlined.Add, contentDescription = null, tint = androidx.compose.ui.graphics.Color.White, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = "Post",
                            color = androidx.compose.ui.graphics.Color.White,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }

        if (jobs.isEmpty()) {
            item {
                Box(modifier = Modifier.padding(horizontal = 16.dp)) {
                    DashedEmptyStateCard(
                        icon = Icons.Outlined.WorkOutline,
                        title = "No micro jobs available",
                        subtitle = "Tap Post above to create a task or check back soon."
                    )
                }
            }
        } else {
            val rows = jobs.chunked(2)
            items(rows.size) { rowIndex ->
                val pair = rows[rowIndex]
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(IntrinsicSize.Max)
                        .padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    pair.forEach { job ->
                        FleearnLuxuryCard(
                            onClick = { activeJobToSubmit = job },
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                        ) {
                            AsyncImage(
                                model = job.thumbnails.firstOrNull(),
                                contentDescription = job.title,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(92.dp)
                                    .clip(RoundedCornerShape(12.dp))
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(job.title, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(
                                text = job.categoryName,
                                style = MaterialTheme.typography.labelSmall,
                                color = ext.goldAccent,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(Modifier.weight(1f))
                            Spacer(Modifier.height(4.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = formatMoney(job.pricePerSlotBdt, currency),
                                    color = ext.profitGreen,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    text = "${job.remainingSlots}/${job.totalSlots}",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontSize = 10.5.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }
                    }
                    if (pair.size == 1) Spacer(Modifier.weight(1f))
                }
                if ((rowIndex + 1) % 2 == 0) {
                    Spacer(Modifier.height(10.dp))
                    Box(modifier = Modifier.padding(horizontal = 16.dp)) {
                        RotatingPublisherAdBox(
                            ads = publisherAds,
                            intervalMs = 5000L,
                            onAdClick = onAdClick
                        )
                    }
                }
            }
        }
    }

    if (showCreateJob) {
        CreateMicroJobDialog(
            categories = marketplace?.categories.orEmpty(),
            balanceBdt = profile?.balanceBdt ?: 0.0,
            isLoading = isLoading,
            onDismiss = { showCreateJob = false },
            onConfirm = { title, desc, catId, thumbs, price, slots, regionType, proofFields ->
                showCreateJob = false
                onCreateMicroJob(title, desc, catId, thumbs, price, slots, regionType, proofFields)
            }
        )
    }
}

@Composable
private fun JobCategoryPill(label: String, selected: Boolean, onClick: () -> Unit) {
    val ext = LocalFleearnColors.current
    Surface(
        shape = RoundedCornerShape(50),
        color = if (selected) com.example.ui.theme.FleearnMagenta else MaterialTheme.colorScheme.surfaceVariant,
        tonalElevation = 0.dp,
        border = if (selected) null else BorderStroke(1.dp, ext.glassBorder),
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .clickable(onClick = onClick)
    ) {
        Text(
            text = label,
            color = if (selected) androidx.compose.ui.graphics.Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp)
        )
    }
}

@Composable
private fun JobTopBox(label: String, icon: ImageVector, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val ext = LocalFleearnColors.current
    FleearnLuxuryCard(
        cornerRadius = 20.dp,
        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 10.dp),
        onClick = onClick,
        modifier = modifier.height(102.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(ext.softAccentBg),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = label, tint = FleearnMagentaBright, modifier = Modifier.size(19.dp))
            }
            Spacer(Modifier.height(7.dp))
            Text(
                label,
                style = MaterialTheme.typography.labelSmall,
                fontSize = 10.5.sp,
                lineHeight = 13.sp,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun CreateMicroJobDialog(
    categories: List<JobCategory>,
    balanceBdt: Double,
    isLoading: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (String, String, String, List<Uri>, Double, Int, String, List<MicroJobProofField>) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var desc by remember { mutableStateOf("") }
    var catId by remember { mutableStateOf(categories.firstOrNull()?.id ?: "general") }
    var regionType by remember { mutableStateOf("LOCAL") }
    var priceText by remember { mutableStateOf("") }
    var slotsText by remember { mutableStateOf("") }
    var thumbs by remember { mutableStateOf<List<Uri>>(emptyList()) }
    val proofFields = remember {
        mutableStateListOf(MicroJobProofField(label = "Work Proof / Screenshot", type = "TEXT"))
    }

    val picker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickMultipleVisualMedia(5)
    ) { uris -> thumbs = uris.take(5) }

    val price = priceText.toDoubleOrNull() ?: 0.0
    val slots = slotsText.toIntOrNull() ?: 0
    val (base, fee) = FleearnDomainEngine.calculateMicroJobTotalWithFee(price, slots)
    val grandTotal = base + fee
    val validProofFields = proofFields.filter { it.label.isNotBlank() }.take(3)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Create Micro Job (+10% Fee)", fontWeight = FontWeight.Bold) },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState()).imePadding(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Job Title") }, singleLine = true)
                OutlinedTextField(value = desc, onValueChange = { desc = it }, label = { Text("Job Description") })
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(selected = regionType == "LOCAL", onClick = { regionType = "LOCAL" }, label = { Text("Local") })
                    FilterChip(selected = regionType == "INTERNATIONAL", onClick = { regionType = "INTERNATIONAL" }, label = { Text("International") })
                }
                if (categories.isNotEmpty()) {
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        categories.forEach { cat ->
                            FilterChip(selected = catId == cat.id, onClick = { catId = cat.id }, label = { Text(cat.name) })
                        }
                    }
                }
                OutlinedTextField(value = priceText, onValueChange = { priceText = it.filter { c -> c.isDigit() || c == '.' } }, label = { Text("Job Price / Slot (BDT/FSD)") }, singleLine = true)
                OutlinedTextField(value = slotsText, onValueChange = { slotsText = it.filter(Char::isDigit) }, label = { Text("Total Slots") }, singleLine = true)
                Text("Proof Requirement Boxes (Up to 3)", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                proofFields.forEachIndexed { idx, field ->
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            OutlinedTextField(
                                value = field.label,
                                onValueChange = { proofFields[idx] = field.copy(label = it) },
                                label = { Text("Box #${idx + 1} Label") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            if (proofFields.size > 1) {
                                IconButton(onClick = { proofFields.removeAt(idx) }) {
                                    Icon(Icons.Outlined.Delete, contentDescription = "Remove Box")
                                }
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            FilterChip(
                                selected = field.type == "TEXT",
                                onClick = { proofFields[idx] = field.copy(type = "TEXT") },
                                label = { Text("Text Proof") }
                            )
                            FilterChip(
                                selected = field.type == "SCREENSHOT",
                                onClick = { proofFields[idx] = field.copy(type = "SCREENSHOT") },
                                label = { Text("Screenshot Proof") }
                            )
                        }
                    }
                }
                if (proofFields.size < 3) {
                    TextButton(onClick = { proofFields.add(MicroJobProofField(label = "", type = "TEXT")) }) {
                        Text("+ Add Proof Box (${proofFields.size}/3)")
                    }
                }
                OutlinedButton(onClick = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }) {
                    Text("Pick Thumbnails (${thumbs.size}/5)")
                }
                if (grandTotal > 0) {
                    Text("Budget: ${com.example.core.localization.formatMoney(base)} + 10% Fee: ${com.example.core.localization.formatMoney(fee)} = ${com.example.core.localization.formatMoney(grandTotal)}", fontWeight = FontWeight.Bold)
                    if (balanceBdt < grandTotal) {
                        Text("Insufficient balance (${com.example.core.localization.formatMoney(balanceBdt)})", color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        },
        confirmButton = {
            FleearnPrimaryButton(
                "Post Job",
                enabled = !isLoading && title.isNotBlank() && desc.isNotBlank() && grandTotal > 0 && balanceBdt >= grandTotal && validProofFields.isNotEmpty(),
                onClick = { onConfirm(title.trim(), desc.trim(), catId, thumbs, price, slots, regionType, validProofFields) }
            )
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun SubmitJobProofDialog(
    job: MicroJob,
    isLoading: Boolean,
    onDismiss: () -> Unit,
    onSubmit: (String, Uri?) -> Unit
) {
    var proofText by remember { mutableStateOf("") }
    var proofUri by remember { mutableStateOf<Uri?>(null) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri -> proofUri = uri }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(job.title, fontWeight = FontWeight.Bold) },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState()).imePadding(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(job.description)
                Text("Reward: ${com.example.core.localization.formatMoney(job.pricePerSlotBdt)}", color = LocalFleearnColors.current.profitGreen, fontWeight = FontWeight.Bold)
                OutlinedTextField(value = proofText, onValueChange = { proofText = it }, label = { Text("Work Proof Details") })
                OutlinedButton(onClick = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }) {
                    Text(if (proofUri == null) "Attach Screenshot Proof" else "Screenshot Selected")
                }
            }
        },
        confirmButton = {
            FleearnPrimaryButton(
                "Submit Proof",
                enabled = !isLoading && proofText.isNotBlank(),
                onClick = { onSubmit(proofText.trim(), proofUri) }
            )
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Close") } }
    )
}

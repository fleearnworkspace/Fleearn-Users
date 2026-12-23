package com.example.ui.user

import com.example.core.localization.LocalFleearnStrings
import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.net.Uri
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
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
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.core.net.toUri
import coil.compose.AsyncImage
import com.example.core.localization.LocalAppCurrency
import com.example.core.localization.formatMoney
import com.example.domain.model.MicroJob
import com.example.domain.model.MicroJobProofEntry
import com.example.domain.model.PublisherChatMessage
import com.example.domain.model.ResellProduct
import com.example.domain.model.SmmFieldEntry
import com.example.ui.components.FleearnBackHeader
import com.example.ui.components.FleearnDarkInputField
import com.example.ui.components.FleearnLuxuryCard
import com.example.ui.components.FleearnPrimaryButton
import com.example.ui.components.FleearnTrackedLabel
import com.example.ui.components.brandGradientBackground
import com.example.ui.theme.FleearnMagenta
import com.example.ui.theme.FleearnMagentaBright
import com.example.ui.theme.LocalFleearnColors
import com.example.ui.theme.LocalFleearnFontFamily
import kotlinx.coroutines.delay
import java.io.File
import java.util.Locale

@Composable
fun MicroJobDetailScreen(
    job: MicroJob,
    isLoading: Boolean,
    canPerformWork: Boolean = true,
    onBack: () -> Unit,
    onSubmitProof: (proofText: String, proofUri: Uri?, proofEntries: List<MicroJobProofEntry>) -> Unit,
    onReportProblem: (title: String, desc: String, telegram: String) -> Unit
) {
    BackHandler(onBack = onBack)
    val currency = LocalAppCurrency.current
    val ext = LocalFleearnColors.current
    val context = LocalContext.current

    var proofText by remember(job.id) { mutableStateOf("") }
    var proofUri by remember(job.id) { mutableStateOf<Uri?>(null) }
    val dynamicTextValues = remember(job.id) { mutableStateMapOf<Int, String>() }
    val dynamicImageUris = remember(job.id) { mutableStateMapOf<Int, Uri?>() }
    var activePickerFieldIdx by remember(job.id) { mutableStateOf<Int?>(null) }
    var showReportDialog by remember { mutableStateOf(false) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        val idx = activePickerFieldIdx
        if (idx != null) {
            dynamicImageUris[idx] = uri
            if (proofUri == null && uri != null) proofUri = uri
            activePickerFieldIdx = null
        } else {
            proofUri = uri
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(bottom = 124.dp)
    ) {
        FleearnBackHeader(
            title = "Micro Job Details",
            subtitle = job.categoryName,
            onBack = onBack
        )

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Image Gallery or Visual Header
            if (job.thumbnails.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    job.thumbnails.forEachIndexed { idx, imgUrl ->
                        FleearnLuxuryCard(
                            contentPadding = PaddingValues(8.dp),
                            modifier = Modifier.width(220.dp)
                        ) {
                            AsyncImage(
                                model = imgUrl,
                                contentDescription = "${job.title} preview ${idx + 1}",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(145.dp)
                                    .clip(RoundedCornerShape(14.dp))
                            )
                            TextButton(
                                onClick = {
                                    runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, imgUrl.toUri())) }
                                },
                                modifier = Modifier.align(Alignment.End)
                            ) {
                                Icon(Icons.Outlined.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Open Image")
                            }
                        }
                    }
                }
            } else {
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    border = BorderStroke(1.dp, ext.glassBorder),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(110.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(ext.softAccentBg),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(
                                imageVector = Icons.Outlined.WorkOutline,
                                contentDescription = null,
                                tint = FleearnMagentaBright,
                                modifier = Modifier.size(34.dp)
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = job.categoryName.uppercase(),
                                color = FleearnMagentaBright,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 1.5.sp
                            )
                        }
                    }
                }
            }

            // Title, Reward & Slot Stats
            FleearnLuxuryCard(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = job.title,
                    fontFamily = LocalFleearnFontFamily.current,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = ext.profitGreen.copy(alpha = 0.14f),
                        modifier = Modifier.weight(1f)
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text("REWARD / SLOT", fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, fontWeight = FontWeight.Bold)
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = formatMoney(job.pricePerSlotBdt, currency),
                                color = ext.profitGreen,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 16.sp
                            )
                        }
                    }
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = ext.softAccentBg,
                        modifier = Modifier.weight(1f)
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text("SLOTS AVAILABLE", fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, fontWeight = FontWeight.Bold)
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = "${job.remainingSlots} / ${job.totalSlots}",
                                color = FleearnMagentaBright,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 16.sp
                            )
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
                FleearnTrackedLabel("FULL JOB DESCRIPTION & INSTRUCTIONS")
                Text(
                    text = job.description,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            // Problems & Guidelines Section
            FleearnLuxuryCard(modifier = Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Outlined.ReportProblem,
                        contentDescription = null,
                        tint = ext.warningAmber,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "Problems & Guidelines",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "• Submit clear, uncropped screenshot proof and accurate account details.\n" +
                        "• Duplicate, fake, or incomplete proofs will be rejected without reward.\n" +
                        "• Do not submit spam links or invalid handles — repeated abuse risks suspension.\n" +
                        "• Facing a broken link or unfair job instruction? Report it below.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(10.dp))
                OutlinedButton(
                    onClick = { showReportDialog = true },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Icon(Icons.Outlined.Flag, contentDescription = null, modifier = Modifier.size(17.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Report a Problem")
                }
            }

            // Submit Work Proof Section
            FleearnLuxuryCard(modifier = Modifier.fillMaxWidth()) {
                FleearnTrackedLabel("SUBMIT YOUR WORK PROOF")
                if (!canPerformWork) {
                    Text(
                        text = LocalFleearnStrings.current.roastingPlanRequired.replace("Roasting Campaign", "Micro Jobs"),
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall
                    )
                    Spacer(Modifier.height(8.dp))
                }
                if (job.proofFields.isNotEmpty()) {
                    job.proofFields.take(3).forEachIndexed { idx, field ->
                        val isScreenshot = field.type.equals("SCREENSHOT", ignoreCase = true)
                        Text(
                            text = "${field.label} (${if (isScreenshot) "Screenshot" else "Text"})",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        Spacer(Modifier.height(4.dp))
                        if (isScreenshot) {
                            val selectedUri = dynamicImageUris[idx]
                            OutlinedButton(
                                onClick = {
                                    activePickerFieldIdx = idx
                                    picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                            ) {
                                Icon(Icons.Outlined.Image, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text(if (selectedUri == null) "Attach ${field.label}" else "${field.label} Selected ✓")
                            }
                        } else {
                            FleearnDarkInputField(
                                value = dynamicTextValues[idx].orEmpty(),
                                onValueChange = { dynamicTextValues[idx] = it },
                                placeholder = "Enter ${field.label}",
                                singleLine = false,
                                modifier = Modifier.fillMaxWidth(),
                                testTag = "microjob_dynamic_proof_$idx"
                            )
                        }
                        Spacer(Modifier.height(10.dp))
                    }
                    val allCustomFilled = job.proofFields.take(3).indices.all { idx ->
                        val field = job.proofFields[idx]
                        if (field.type.equals("SCREENSHOT", ignoreCase = true)) {
                            dynamicImageUris[idx] != null
                        } else {
                            dynamicTextValues[idx].orEmpty().isNotBlank()
                        }
                    }
                    FleearnPrimaryButton(
                        text = if (isLoading) "Submitting..." else "Submit Work Proof",
                        enabled = !isLoading && canPerformWork && allCustomFilled && job.remainingSlots > 0,
                        onClick = {
                            val fields = job.proofFields.take(3)
                            val entries = fields.mapIndexed { idx, field ->
                                val isShot = field.type.equals("SCREENSHOT", ignoreCase = true)
                                MicroJobProofEntry(
                                    label = field.label,
                                    value = if (isShot) (dynamicImageUris[idx]?.toString().orEmpty()) else dynamicTextValues[idx].orEmpty().trim(),
                                    isMedia = isShot
                                )
                            }
                            val combinedText = entries.filter { !it.isMedia }.joinToString("\n") { "${it.label}: ${it.value}" }
                                .ifBlank { "Screenshot proof attached" }
                            val firstUri = fields.indices.firstNotNullOfOrNull { dynamicImageUris[it] } ?: proofUri
                            onSubmitProof(combinedText, firstUri, entries)
                        },
                        modifier = Modifier.fillMaxWidth(),
                        testTag = "microjob_detail_submit_btn"
                    )
                } else {
                    FleearnDarkInputField(
                        value = proofText,
                        onValueChange = { proofText = it },
                        placeholder = "Enter proof notes, username, or completed link...",
                        singleLine = false,
                        modifier = Modifier.fillMaxWidth(),
                        testTag = "microjob_detail_proof_input"
                    )
                    Spacer(Modifier.height(10.dp))
                    OutlinedButton(
                        onClick = {
                            activePickerFieldIdx = null
                            picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                    ) {
                        Icon(Icons.Outlined.Image, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(if (proofUri == null) "Attach Screenshot Proof" else "Screenshot Selected ✓")
                    }
                    Spacer(Modifier.height(12.dp))
                    FleearnPrimaryButton(
                        text = if (isLoading) "Submitting..." else "Submit Work Proof",
                        enabled = !isLoading && canPerformWork && proofText.isNotBlank() && job.remainingSlots > 0,
                        onClick = { onSubmitProof(proofText.trim(), proofUri, emptyList()) },
                        modifier = Modifier.fillMaxWidth(),
                        testTag = "microjob_detail_submit_btn"
                    )
                }
            }
        }
    }

    if (showReportDialog) {
        ReportProblemDialog(
            subjectPrefix = "Job Issue: ${job.title}",
            onDismiss = { showReportDialog = false },
            onSubmit = { title, desc, tg ->
                showReportDialog = false
                onReportProblem(title, desc, tg)
            }
        )
    }
}

@Composable
fun ResellProductDetailScreen(
    product: ResellProduct,
    isFavorite: Boolean,
    canPerformWork: Boolean = true,
    onBack: () -> Unit,
    onToggleFavorite: () -> Unit,
    onOrderNow: (List<SmmFieldEntry>) -> Unit,
    onChatWithPublisher: () -> Unit = {},
    onReportProblem: (title: String, desc: String, telegram: String) -> Unit
) {
    BackHandler(onBack = onBack)
    val currency = LocalAppCurrency.current
    val ext = LocalFleearnColors.current
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current

    var showReportDialog by remember { mutableStateOf(false) }
    val selectedVariants = remember(product.id) {
        mutableStateMapOf<String, String>().apply {
            product.variants.forEach { box ->
                box.options.firstOrNull()?.let { put(box.name, it) }
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(bottom = 124.dp)
    ) {
        FleearnBackHeader(
            title = "Product Details",
            subtitle = "Code: ${product.productCode} • ${product.category}",
            onBack = onBack
        )

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (product.images.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    product.images.take(7).forEachIndexed { idx, imgUrl ->
                        FleearnLuxuryCard(
                            contentPadding = PaddingValues(8.dp),
                            modifier = Modifier.width(210.dp)
                        ) {
                            AsyncImage(
                                model = imgUrl,
                                contentDescription = "${product.title} photo ${idx + 1}",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(165.dp)
                                    .clip(RoundedCornerShape(14.dp))
                            )
                            TextButton(
                                onClick = {
                                    runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, imgUrl.toUri())) }
                                },
                                modifier = Modifier.align(Alignment.End)
                            ) {
                                Icon(Icons.Outlined.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Download")
                            }
                        }
                    }
                }
            } else {
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    border = BorderStroke(1.dp, ext.glassBorder),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(120.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(ext.softAccentBg),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(
                                imageVector = Icons.Outlined.Inventory2,
                                contentDescription = null,
                                tint = FleearnMagentaBright,
                                modifier = Modifier.size(36.dp)
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = product.category.uppercase(),
                                color = FleearnMagentaBright,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 1.5.sp
                            )
                        }
                    }
                }
            }

            if (!product.publisherOrgName.isNullOrBlank() && product.publisherUid.isNotBlank()) {
                FleearnLuxuryCard(
                    onClick = onChatWithPublisher,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("resell_publisher_org_header")
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        AsyncImage(
                            model = product.publisherOrgPhotoUrl,
                            contentDescription = product.publisherOrgName,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(ext.softAccentBg)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text("PUBLISHER", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = FleearnMagentaBright)
                            Text(product.publisherOrgName, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        Icon(Icons.Outlined.Chat, contentDescription = "Message Publisher", tint = FleearnMagentaBright)
                    }
                }
            }

            FleearnLuxuryCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = product.title,
                                fontFamily = LocalFleearnFontFamily.current,
                                fontSize = 20.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(
                                onClick = { clipboard.setText(AnnotatedString(product.title)) },
                                modifier = Modifier.minimumInteractiveComponentSize()
                            ) {
                                Icon(Icons.Filled.ContentCopy, contentDescription = "Copy Title", tint = FleearnMagentaBright, modifier = Modifier.size(18.dp))
                            }
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "Code: ${product.productCode} • ${product.regionType} • Stock: ${product.stockSlots}",
                            fontFamily = LocalFleearnFontFamily.current,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(
                        onClick = onToggleFavorite,
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(
                            imageVector = if (isFavorite) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                            contentDescription = "Favorite",
                            tint = FleearnMagenta
                        )
                    }
                }

                Spacer(Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier.weight(1f)
                    ) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            Text("ADMIN PRICE", fontSize = 9.5.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, fontWeight = FontWeight.Bold)
                            Text(formatMoney(product.adminPriceBdt, currency), fontWeight = FontWeight.Bold)
                        }
                    }
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier.weight(1f)
                    ) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            Text("RESELL PRICE", fontSize = 9.5.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, fontWeight = FontWeight.Bold)
                            Text(formatMoney(product.resellPriceBdt, currency), fontWeight = FontWeight.Bold)
                        }
                    }
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = ext.profitGreen.copy(alpha = 0.14f),
                        modifier = Modifier.weight(1f)
                    ) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            Text("CASHBACK", fontSize = 9.5.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, fontWeight = FontWeight.Bold)
                            Text(
                                text = formatMoney(product.cashbackProfitBdt, currency),
                                color = ext.profitGreen,
                                fontWeight = FontWeight.ExtraBold
                            )
                        }
                    }
                }

                if (product.variants.isNotEmpty()) {
                    Spacer(Modifier.height(12.dp))
                    FleearnTrackedLabel("SELECT VARIANTS")
                    product.variants.forEach { box ->
                        if (box.options.isNotEmpty()) {
                            Text(box.name, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                            Spacer(Modifier.height(4.dp))
                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                box.options.forEach { opt ->
                                    val chosen = selectedVariants[box.name] == opt
                                    FilterChip(
                                        selected = chosen,
                                        onClick = { selectedVariants[box.name] = opt },
                                        label = { Text(opt) }
                                    )
                                }
                            }
                            Spacer(Modifier.height(6.dp))
                        }
                    }
                }

                Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FleearnTrackedLabel("FULL PRODUCT DESCRIPTION")
                    IconButton(
                        onClick = { clipboard.setText(AnnotatedString(product.description)) },
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Icon(Icons.Filled.ContentCopy, contentDescription = "Copy Description", tint = FleearnMagentaBright, modifier = Modifier.size(18.dp))
                    }
                }
                Text(
                    text = product.description,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            // Problems & Guidelines Section
            FleearnLuxuryCard(modifier = Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Outlined.ReportProblem,
                        contentDescription = null,
                        tint = ext.warningAmber,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "Problems & Guidelines",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "• Verify customer phone number and detailed delivery address before placing order.\n" +
                        "• Resell Price (${formatMoney(product.resellPriceBdt, currency)}) is held in escrow on placement; Admin Price (${formatMoney(product.adminPriceBdt, currency)}) goes to Publisher and Cashback (${formatMoney(product.cashbackProfitBdt, currency)}) is credited to you upon delivery confirmation.\n" +
                        "• Cancelled or fake customer addresses may delay delivery tracking.\n" +
                        "• Damaged stock, wrong pricing, or defective listing? Report a problem below.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(10.dp))
                OutlinedButton(
                    onClick = { showReportDialog = true },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Icon(Icons.Outlined.Flag, contentDescription = null, modifier = Modifier.size(17.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Report a Problem")
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onToggleFavorite,
                    modifier = Modifier
                        .weight(0.45f)
                        .height(52.dp)
                ) {
                    Icon(
                        imageVector = if (isFavorite) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                        contentDescription = null,
                        tint = FleearnMagenta
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(if (isFavorite) "Saved" else "Save")
                }
                FleearnPrimaryButton(
                    text = if (canPerformWork) "Order Now" else "Plan Required",
                    enabled = canPerformWork && product.stockSlots > 0,
                    onClick = {
                        val entries = product.variants.mapNotNull { box ->
                            selectedVariants[box.name]?.let { v -> SmmFieldEntry(label = box.name, value = v) }
                        }
                        onOrderNow(entries)
                    },
                    modifier = Modifier.weight(0.55f),
                    testTag = "resell_detail_order_btn"
                )
            }

            if (product.publisherUid.isNotBlank()) {
                OutlinedButton(
                    onClick = onChatWithPublisher,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("resell_chat_publisher_btn")
                ) {
                    Icon(Icons.Outlined.Chat, contentDescription = null, tint = FleearnMagentaBright)
                    Spacer(Modifier.width(8.dp))
                    Text("Chat with Publisher (All Plans)")
                }
            }
        }
    }

    if (showReportDialog) {
        ReportProblemDialog(
            subjectPrefix = "Product Issue: ${product.title} (#${product.productCode})",
            onDismiss = { showReportDialog = false },
            onSubmit = { title, desc, tg ->
                showReportDialog = false
                onReportProblem(title, desc, tg)
            }
        )
    }
}

@Composable
private fun ReportProblemDialog(
    subjectPrefix: String,
    onDismiss: () -> Unit,
    onSubmit: (title: String, desc: String, telegram: String) -> Unit
) {
    var title by remember { mutableStateOf(subjectPrefix) }
    var description by remember { mutableStateOf("") }
    var telegram by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Report a Problem", fontWeight = FontWeight.Bold) },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState()).imePadding(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Issue Title") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Describe the problem") },
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = telegram,
                    onValueChange = { telegram = it },
                    label = { Text("Telegram Username (Optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            FleearnPrimaryButton(
                text = "Submit Report",
                enabled = title.isNotBlank() && description.isNotBlank(),
                onClick = { onSubmit(title.trim(), description.trim(), telegram.trim()) }
            )
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PublisherResellChatScreen(
    title: String,
    myUid: String,
    messages: List<PublisherChatMessage>,
    peerPhotoUrl: String? = null,
    isMuted: Boolean = false,
    isBlocked: Boolean = false,
    onToggleMute: (() -> Unit)? = null,
    onToggleBlock: (() -> Unit)? = null,
    onBack: () -> Unit,
    onRefresh: () -> Unit,
    onSendText: (String) -> Unit,
    onSendVoice: (File, Int) -> Unit,
    onNotice: (String) -> Unit
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    val ext = LocalFleearnColors.current
    val listState = rememberLazyListState()
    var draft by remember { mutableStateOf("") }
    var showMoreMenu by remember { mutableStateOf(false) }

    var isRecording by remember { mutableStateOf(false) }
    var recordSeconds by remember { mutableIntStateOf(0) }
    var recorder by remember { mutableStateOf<MediaRecorder?>(null) }
    var recordingFile by remember { mutableStateOf<File?>(null) }
    var playingMessageId by remember { mutableStateOf<String?>(null) }
    var mediaPlayer by remember { mutableStateOf<MediaPlayer?>(null) }

    LaunchedEffect(Unit) {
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

    DisposableEffect(Unit) {
        onDispose {
            stopPlayback()
            runCatching { recorder?.release() }
            recorder = null
        }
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
        val outFile = File(context.cacheDir, "pub_voice_${System.currentTimeMillis()}.m4a")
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

    Scaffold(
        contentWindowInsets = WindowInsets(0),
        topBar = {
            TopAppBar(
                windowInsets = WindowInsets.statusBars,
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(ext.softAccentBg)
                                .border(1.dp, ext.glassBorder, CircleShape)
                        ) {
                            Text(
                                text = title.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "C",
                                color = FleearnMagentaBright,
                                fontWeight = FontWeight.Bold
                            )
                            if (!peerPhotoUrl.isNullOrBlank()) {
                                AsyncImage(
                                    model = peerPhotoUrl,
                                    contentDescription = title,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize().clip(CircleShape)
                                )
                            }
                        }
                        Column {
                            Text(title, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(
                                text = buildString {
                                    append("Direct & Order Chat")
                                    if (isMuted) append(" · Muted")
                                    if (isBlocked) append(" · Blocked")
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = FleearnMagentaBright
                            )
                        }
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.minimumInteractiveComponentSize()) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    if (onToggleMute != null || onToggleBlock != null) {
                        Box {
                            IconButton(
                                onClick = { showMoreMenu = true },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("pub_chat_more_btn")
                            ) {
                                Icon(Icons.Filled.MoreVert, contentDescription = "Chat Options")
                            }
                            DropdownMenu(expanded = showMoreMenu, onDismissRequest = { showMoreMenu = false }) {
                                if (onToggleMute != null) {
                                    DropdownMenuItem(
                                        text = { Text(if (isMuted) "Unmute Notifications" else "Mute Notifications") },
                                        leadingIcon = {
                                            Icon(
                                                if (isMuted) Icons.Filled.NotificationsActive else Icons.Filled.NotificationsOff,
                                                contentDescription = null
                                            )
                                        },
                                        onClick = {
                                            showMoreMenu = false
                                            onToggleMute()
                                        }
                                    )
                                }
                                if (onToggleBlock != null) {
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                if (isBlocked) "Unblock User" else "Block User",
                                                color = if (isBlocked) ext.profitGreen else MaterialTheme.colorScheme.error
                                            )
                                        },
                                        leadingIcon = {
                                            Icon(
                                                Icons.Filled.Block,
                                                contentDescription = null,
                                                tint = if (isBlocked) ext.profitGreen else MaterialTheme.colorScheme.error
                                            )
                                        },
                                        onClick = {
                                            showMoreMenu = false
                                            onToggleBlock()
                                        }
                                    )
                                }
                            }
                        }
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
                    val isMine = msg.senderUid == myUid
                    val bubbleColor = if (isMine) FleearnMagenta else MaterialTheme.colorScheme.surfaceVariant
                    val textColor = if (isMine) Color.White else MaterialTheme.colorScheme.onSurface
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = if (isMine) Arrangement.End else Arrangement.Start,
                        verticalAlignment = Alignment.Bottom
                    ) {
                        if (!isMine) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(30.dp)
                                    .clip(CircleShape)
                                    .background(ext.softAccentBg)
                                    .border(1.dp, ext.glassBorder, CircleShape)
                            ) {
                                Text(
                                    text = msg.senderName.ifBlank { title }.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "U",
                                    color = FleearnMagentaBright,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp
                                )
                                if (!peerPhotoUrl.isNullOrBlank()) {
                                    AsyncImage(
                                        model = peerPhotoUrl,
                                        contentDescription = msg.senderName,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize().clip(CircleShape)
                                    )
                                }
                            }
                            Spacer(Modifier.width(6.dp))
                        }
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = bubbleColor,
                            modifier = Modifier.widthIn(max = 270.dp)
                        ) {
                            Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                                if (!isMine && msg.senderName.isNotBlank()) {
                                    Text(msg.senderName, style = MaterialTheme.typography.labelSmall, color = FleearnMagentaBright, fontWeight = FontWeight.Bold)
                                }
                                if (msg.messageType.equals("VOICE", ignoreCase = true)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.clickable { startPlayback(msg.id, msg.content) }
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

            Surface(
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, ext.glassBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                if (isRecording) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp)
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
                            modifier = Modifier.size(48.dp).clip(CircleShape).brandGradientBackground(true)
                        ) {
                            Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Send Voice", tint = Color.White)
                        }
                    }
                } else {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 8.dp)
                    ) {
                        OutlinedTextField(
                            value = draft,
                            onValueChange = { draft = it },
                            placeholder = { Text("Message publisher/buyer...") },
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
                                modifier = Modifier.size(48.dp).clip(CircleShape).brandGradientBackground(true)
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
                                modifier = Modifier.size(48.dp).clip(CircleShape).brandGradientBackground(true)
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

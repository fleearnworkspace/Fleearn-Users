package com.example.ui.user

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Chat
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.VideoLibrary
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.net.toUri
import coil.compose.AsyncImage
import com.example.domain.model.CourseItem
import com.example.domain.model.FreelanceGig
import com.example.domain.model.FreelanceOrder
import com.example.domain.model.PlanTier
import com.example.ui.theme.LocalFleearnColors
import java.util.Locale

@Composable
fun PostGigsScreen(
    kycVerified: Boolean,
    myGigs: List<FreelanceGig>,
    myOrders: List<FreelanceOrder>,
    myUid: String,
    isBusy: Boolean,
    onBack: () -> Unit,
    onOpenKyc: () -> Unit,
    onUploadThumb: (android.net.Uri, (String) -> Unit) -> Unit,
    onCreateGig: (title: String, desc: String, category: String, priceBdt: Double, deliveryDays: Int, thumbUrl: String?) -> Unit,
    onDeleteGig: (String) -> Unit,
    onDeliverOrder: (orderId: String, note: String) -> Unit,
    onReceiveOrder: (orderId: String) -> Unit
) {
    BackHandler(onBack = onBack)
    val ext = LocalFleearnColors.current
    var tab by remember { mutableIntStateOf(0) } // 0=Create, 1=My Gigs, 2=Orders
    var title by remember { mutableStateOf("") }
    var desc by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("Design") }
    var price by remember { mutableStateOf("") }
    var deliveryDays by remember { mutableStateOf("3") }
    var thumbUrl by remember { mutableStateOf("") }
    var deliverOrderId by remember { mutableStateOf<String?>(null) }
    var deliverNote by remember { mutableStateOf("") }

    val thumbPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) onUploadThumb(uri) { thumbUrl = it }
    }

    if (deliverOrderId != null) {
        AlertDialog(
            onDismissRequest = { deliverOrderId = null },
            title = { Text("Deliver Order", fontWeight = FontWeight.Bold) },
            text = {
                OutlinedTextField(
                    value = deliverNote,
                    onValueChange = { deliverNote = it },
                    label = { Text("Delivery message / link") },
                    minLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(onClick = {
                    onDeliverOrder(deliverOrderId!!, deliverNote.ifBlank { "Order delivered" })
                    deliverOrderId = null
                    deliverNote = ""
                }) { Text("Mark Delivered") }
            },
            dismissButton = { TextButton(onClick = { deliverOrderId = null }) { Text("Cancel") } }
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .padding(bottom = 110.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        SimpleBackBar("Post Gigs", onBack)
        SegmentBar(listOf("Create Gigs", "My Gigs", "Orders (${myOrders.size})"), tab) { tab = it }

        when (tab) {
            0 -> {
                if (!kycVerified) {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.error.copy(alpha = 0.08f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("KYC Verification Required", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.error)
                            Text("Complete KYC verification before posting freelance gigs.", style = MaterialTheme.typography.bodySmall)
                            Button(onClick = onOpenKyc, modifier = Modifier.height(48.dp)) {
                                Text("Verify KYC Now")
                            }
                        }
                    }
                } else {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, ext.glassBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Gig Title") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                            OutlinedTextField(value = desc, onValueChange = { desc = it }, label = { Text("Description") }, minLines = 3, modifier = Modifier.fillMaxWidth())
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(value = category, onValueChange = { category = it }, label = { Text("Category") }, singleLine = true, modifier = Modifier.weight(1f))
                                OutlinedTextField(
                                    value = price,
                                    onValueChange = { price = it.filter { ch -> ch.isDigit() || ch == '.' } },
                                    label = { Text("Price (BDT)") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            OutlinedTextField(
                                value = deliveryDays,
                                onValueChange = { deliveryDays = it.filter { ch -> ch.isDigit() } },
                                label = { Text("Delivery Days") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedButton(
                                onClick = { thumbPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                                modifier = Modifier.fillMaxWidth().height(48.dp)
                            ) {
                                Icon(Icons.Outlined.Image, contentDescription = null)
                                Spacer(Modifier.width(8.dp))
                                Text(if (thumbUrl.isNotBlank()) "Thumbnail Uploaded" else "Upload Thumbnail (Optional)")
                            }
                            Button(
                                onClick = {
                                    onCreateGig(title.trim(), desc.trim(), category.trim(), price.toDoubleOrNull() ?: 0.0, deliveryDays.toIntOrNull() ?: 3, thumbUrl.ifBlank { null })
                                    title = ""; desc = ""; price = ""; thumbUrl = ""
                                    tab = 1
                                },
                                enabled = !isBusy && title.isNotBlank() && desc.isNotBlank() && (price.toDoubleOrNull() ?: 0.0) > 0,
                                modifier = Modifier.fillMaxWidth().height(50.dp).testTag("create_gig_submit_btn")
                            ) {
                                Text("Publish Gig", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }

            1 -> {
                if (myGigs.isEmpty()) {
                    Text("You have not posted any gigs yet.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                    myGigs.forEach { g ->
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, ext.glassBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(g.title, fontWeight = FontWeight.Bold)
                                    Text("${g.category} • ৳${String.format(Locale.US, "%.0f", g.priceBdt)} • ${g.deliveryDays}d", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                IconButton(onClick = { onDeleteGig(g.id) }, modifier = Modifier.size(48.dp)) {
                                    Icon(Icons.Outlined.Delete, contentDescription = "Delete Gig", tint = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                    }
                }
            }

            else -> {
                OrdersList(myOrders, myUid, onDeliver = { deliverOrderId = it }, onReceive = onReceiveOrder)
            }
        }
    }
}

@Composable
fun FreelanceMarketplaceScreen(
    gigs: List<FreelanceGig>,
    myOrders: List<FreelanceOrder>,
    myUid: String,
    isBusy: Boolean,
    onBack: () -> Unit,
    onSearch: (String) -> Unit,
    onOrderGig: (gigId: String, requirements: String) -> Unit,
    onMessageSeller: (sellerUid: String, sellerName: String) -> Unit,
    onDeliverOrder: (orderId: String, note: String) -> Unit,
    onReceiveOrder: (orderId: String) -> Unit
) {
    BackHandler(onBack = onBack)
    val ext = LocalFleearnColors.current
    var tab by remember { mutableIntStateOf(0) }
    var search by remember { mutableStateOf("") }
    var orderingGig by remember { mutableStateOf<FreelanceGig?>(null) }
    var requirements by remember { mutableStateOf("") }
    var deliverOrderId by remember { mutableStateOf<String?>(null) }
    var deliverNote by remember { mutableStateOf("") }

    if (orderingGig != null) {
        AlertDialog(
            onDismissRequest = { orderingGig = null },
            title = { Text("Order Gig (Escrow Protected)", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "৳${String.format(Locale.US, "%.2f", orderingGig!!.priceBdt)} will be safely locked in Escrow until you tap Order Received.",
                        style = MaterialTheme.typography.bodySmall
                    )
                    OutlinedTextField(
                        value = requirements,
                        onValueChange = { requirements = it },
                        label = { Text("Project Requirements") },
                        minLines = 3,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    onOrderGig(orderingGig!!.id, requirements.trim())
                    orderingGig = null
                    requirements = ""
                    tab = 1
                }) { Text("Lock Escrow & Order") }
            },
            dismissButton = { TextButton(onClick = { orderingGig = null }) { Text("Cancel") } }
        )
    }

    if (deliverOrderId != null) {
        AlertDialog(
            onDismissRequest = { deliverOrderId = null },
            title = { Text("Deliver Order", fontWeight = FontWeight.Bold) },
            text = {
                OutlinedTextField(value = deliverNote, onValueChange = { deliverNote = it }, label = { Text("Delivery link / details") }, minLines = 3, modifier = Modifier.fillMaxWidth())
            },
            confirmButton = {
                Button(onClick = {
                    onDeliverOrder(deliverOrderId!!, deliverNote.ifBlank { "Delivered" })
                    deliverOrderId = null
                    deliverNote = ""
                }) { Text("Deliver") }
            },
            dismissButton = { TextButton(onClick = { deliverOrderId = null }) { Text("Cancel") } }
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .padding(bottom = 110.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        SimpleBackBar("Freelance Marketplace", onBack)
        SegmentBar(listOf("Browse Gigs", "My Orders (${myOrders.size})"), tab) { tab = it }

        if (tab == 0) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = search,
                    onValueChange = { search = it },
                    placeholder = { Text("Search freelance services...") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                Button(onClick = { onSearch(search.trim()) }, modifier = Modifier.height(54.dp)) {
                    Icon(Icons.Outlined.Search, contentDescription = "Search")
                }
            }
            if (gigs.isEmpty()) {
                Text("No gigs available right now.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else {
                gigs.forEach { g ->
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, ext.glassBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (!g.thumbnailUrl.isNullOrBlank()) {
                                AsyncImage(
                                    model = g.thumbnailUrl,
                                    contentDescription = g.title,
                                    modifier = Modifier.fillMaxWidth().height(140.dp).clip(RoundedCornerShape(12.dp))
                                )
                            }
                            Text(g.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text(g.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("By ${g.sellerName} • ${g.deliveryDays}d delivery", style = MaterialTheme.typography.labelSmall)
                                Text("৳${String.format(Locale.US, "%.0f", g.priceBdt)}", fontWeight = FontWeight.ExtraBold, color = MaterialTheme.colorScheme.primary)
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(
                                    onClick = { onMessageSeller(g.sellerUid, g.sellerName) },
                                    modifier = Modifier.weight(1f).height(48.dp)
                                ) {
                                    Icon(Icons.Outlined.Chat, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Message", maxLines = 1)
                                }
                                Button(
                                    onClick = { orderingGig = g },
                                    enabled = !isBusy && g.sellerUid != myUid,
                                    modifier = Modifier.weight(1f).height(48.dp)
                                ) {
                                    Text("Order Now", maxLines = 1, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }
        } else {
            OrdersList(myOrders, myUid, onDeliver = { deliverOrderId = it }, onReceive = onReceiveOrder)
        }
    }
}

@Composable
private fun OrdersList(
    orders: List<FreelanceOrder>,
    myUid: String,
    onDeliver: (String) -> Unit,
    onReceive: (String) -> Unit
) {
    val ext = LocalFleearnColors.current
    if (orders.isEmpty()) {
        Text("No active freelance orders.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        return
    }
    orders.forEach { o ->
        val isBuyer = o.buyerUid == myUid
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, ext.glassBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(o.gigTitle, fontWeight = FontWeight.Bold)
                Text(
                    "Status: ${o.status} • Escrow: ৳${String.format(Locale.US, "%.2f", o.escrowAmountBdt)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary
                )
                if (o.requirementsNote.isNotBlank()) Text("Requirements: ${o.requirementsNote}", style = MaterialTheme.typography.labelSmall)
                if (o.deliveryNote.isNotBlank()) Text("Delivery: ${o.deliveryNote}", style = MaterialTheme.typography.labelSmall, color = ext.profitGreen)
                if (!isBuyer && o.status == "ACTIVE") {
                    Button(onClick = { onDeliver(o.id) }, modifier = Modifier.fillMaxWidth().height(48.dp)) {
                        Text("Deliver Order")
                    }
                }
                if (isBuyer && (o.status == "ACTIVE" || o.status == "DELIVERED")) {
                    Button(onClick = { onReceive(o.id) }, modifier = Modifier.fillMaxWidth().height(48.dp)) {
                        Text("Order Received (Release Escrow)")
                    }
                }
            }
        }
    }
}

@Composable
fun CoursesHubScreen(
    activePlan: PlanTier,
    kycVerified: Boolean,
    allCourses: List<CourseItem>,
    myCourses: List<CourseItem>,
    isBusy: Boolean,
    onBack: () -> Unit,
    onOpenKyc: () -> Unit,
    onSearch: (String) -> Unit,
    onUploadMedia: (android.net.Uri, folder: String, isVideo: Boolean, (String) -> Unit) -> Unit,
    onCreateCourse: (title: String, desc: String, videoUrl: String, thumbUrl: String?, priceBdt: Double) -> Unit,
    onBuyCourse: (String) -> Unit,
    onDeleteCourse: (String) -> Unit
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    val ext = LocalFleearnColors.current
    var tab by remember { mutableIntStateOf(0) } // 0=Explore, 1=Post, 2=My Courses
    var search by remember { mutableStateOf("") }

    var title by remember { mutableStateOf("") }
    var desc by remember { mutableStateOf("") }
    var price by remember { mutableStateOf("") }
    var videoUrl by remember { mutableStateOf("") }
    var thumbUrl by remember { mutableStateOf("") }
    val creatorPrice = price.toDoubleOrNull() ?: 0.0
    val buyerPricePreview = kotlin.math.round(creatorPrice * 1.10 * 100.0) / 100.0

    val videoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) onUploadMedia(uri, "courses", true) { videoUrl = it }
    }
    val thumbPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) onUploadMedia(uri, "courses", false) { thumbUrl = it }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .padding(bottom = 110.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        SimpleBackBar("Courses", onBack)
        SegmentBar(listOf("Explore Courses", "Post & Earn", "My Courses"), tab) { tab = it }

        when (tab) {
            0 -> {
                if (activePlan == PlanTier.NONE) {
                    Text("Basic Plan or higher is required to explore and purchase courses.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                } else {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = search, onValueChange = { search = it }, placeholder = { Text("Search courses...") }, singleLine = true, modifier = Modifier.weight(1f))
                        Button(onClick = { onSearch(search.trim()) }, modifier = Modifier.height(54.dp)) { Icon(Icons.Outlined.Search, contentDescription = "Search") }
                    }
                    allCourses.forEach { c ->
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, ext.glassBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                if (!c.thumbnailUrl.isNullOrBlank()) {
                                    AsyncImage(model = c.thumbnailUrl, contentDescription = c.title, modifier = Modifier.fillMaxWidth().height(140.dp).clip(RoundedCornerShape(12.dp)))
                                }
                                Text(c.title, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                                Text(c.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text("Instructor: ${c.creatorName} • Price: ৳${String.format(Locale.US, "%.2f", c.buyerPriceBdt)}", style = MaterialTheme.typography.labelSmall)
                                if (c.isPurchased && c.videoUrl.isNotBlank()) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Button(
                                            onClick = { runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, c.videoUrl.toUri())) } },
                                            modifier = Modifier.weight(1f).height(48.dp)
                                        ) {
                                            Icon(Icons.Outlined.PlayArrow, contentDescription = null)
                                            Spacer(Modifier.width(4.dp))
                                            Text("Watch")
                                        }
                                        OutlinedButton(
                                            onClick = { runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, c.videoUrl.toUri())) } },
                                            modifier = Modifier.weight(1f).height(48.dp)
                                        ) {
                                            Icon(Icons.Outlined.Download, contentDescription = null)
                                            Spacer(Modifier.width(4.dp))
                                            Text("Download")
                                        }
                                    }
                                } else {
                                    Button(
                                        onClick = { onBuyCourse(c.id) },
                                        enabled = !isBusy,
                                        modifier = Modifier.fillMaxWidth().height(48.dp)
                                    ) {
                                        Text("Buy Course (৳${String.format(Locale.US, "%.2f", c.buyerPriceBdt)})", fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            1 -> {
                val eligible = kycVerified && (activePlan == PlanTier.STANDARD || activePlan == PlanTier.PREMIUM)
                if (!eligible) {
                    Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.error.copy(alpha = 0.08f), modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Requirements to Post a Course", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.error)
                            Text("You need KYC Verification AND a Standard or Premium plan.", style = MaterialTheme.typography.bodySmall)
                            if (!kycVerified) Button(onClick = onOpenKyc, modifier = Modifier.height(48.dp)) { Text("Verify KYC") }
                        }
                    }
                } else {
                    Surface(shape = RoundedCornerShape(18.dp), color = MaterialTheme.colorScheme.surface, border = BorderStroke(1.dp, ext.glassBorder), modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Course Title") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                            OutlinedTextField(value = desc, onValueChange = { desc = it }, label = { Text("Course Description") }, minLines = 3, modifier = Modifier.fillMaxWidth())
                            OutlinedTextField(
                                value = price,
                                onValueChange = { price = it.filter { ch -> ch.isDigit() || ch == '.' } },
                                label = { Text("Your Earning Price (BDT)") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            if (creatorPrice > 0) {
                                Text(
                                    "Buyers will pay ৳${String.format(Locale.US, "%.2f", buyerPricePreview)} (+10% platform fee included).",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            OutlinedButton(
                                onClick = { videoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)) },
                                modifier = Modifier.fillMaxWidth().height(48.dp)
                            ) {
                                Icon(Icons.Outlined.VideoLibrary, contentDescription = null)
                                Spacer(Modifier.width(8.dp))
                                Text(if (videoUrl.isNotBlank()) "Course Video Uploaded" else "Upload Course Video")
                            }
                            OutlinedButton(
                                onClick = { thumbPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                                modifier = Modifier.fillMaxWidth().height(48.dp)
                            ) {
                                Icon(Icons.Outlined.Image, contentDescription = null)
                                Spacer(Modifier.width(8.dp))
                                Text(if (thumbUrl.isNotBlank()) "Thumbnail Uploaded" else "Upload Thumbnail")
                            }
                            Button(
                                onClick = {
                                    onCreateCourse(title.trim(), desc.trim(), videoUrl, thumbUrl.ifBlank { null }, creatorPrice)
                                    title = ""; desc = ""; price = ""; videoUrl = ""; thumbUrl = ""
                                    tab = 2
                                },
                                enabled = !isBusy && title.isNotBlank() && desc.isNotBlank() && videoUrl.isNotBlank() && creatorPrice > 0,
                                modifier = Modifier.fillMaxWidth().height(50.dp)
                            ) {
                                Text("Publish Course", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }

            else -> {
                if (myCourses.isEmpty()) {
                    Text("You haven't posted any courses yet.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                    myCourses.forEach { c ->
                        Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surface, border = BorderStroke(1.dp, ext.glassBorder), modifier = Modifier.fillMaxWidth()) {
                            Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(c.title, fontWeight = FontWeight.Bold)
                                    Text("Your price: ৳${String.format(Locale.US, "%.0f", c.creatorPriceBdt)} • Buyer pays: ৳${String.format(Locale.US, "%.2f", c.buyerPriceBdt)}", style = MaterialTheme.typography.labelSmall)
                                }
                                IconButton(onClick = { onDeleteCourse(c.id) }, modifier = Modifier.size(48.dp)) {
                                    Icon(Icons.Outlined.Delete, contentDescription = "Delete Course", tint = MaterialTheme.colorScheme.error)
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
private fun SegmentBar(labels: List<String>, selected: Int, onSelect: (Int) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        labels.forEachIndexed { idx, label ->
            val active = idx == selected
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = if (active) MaterialTheme.colorScheme.primary else Color.Transparent,
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 44.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .clickable { onSelect(idx) }
            ) {
                Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 4.dp)) {
                    Text(
                        text = label,
                        color = if (active) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

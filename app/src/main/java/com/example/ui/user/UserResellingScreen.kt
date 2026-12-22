package com.example.ui.user

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.LocalShipping
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.core.localization.LocalAppCurrency
import com.example.core.localization.LocalFleearnStrings
import com.example.core.localization.formatMoney
import com.example.data.local.FavoriteProductEntity
import com.example.data.remote.ResellingFeedResponse
import com.example.domain.logic.FleearnDomainEngine
import com.example.domain.model.AdBannerItem
import com.example.domain.model.BannerItem
import com.example.domain.model.ResellOrder
import com.example.domain.model.ResellProduct
import com.example.domain.model.SmmFieldEntry
import com.example.domain.model.UserProfile
import com.example.ui.components.*
import com.example.ui.theme.FleearnMagenta
import com.example.ui.theme.FleearnMagentaBright
import com.example.ui.theme.LocalFleearnColors
import com.example.ui.theme.LocalFleearnFontFamily

@Composable
fun UserResellingScreen(
    profile: UserProfile?,
    feed: ResellingFeedResponse?,
    favorites: List<FavoriteProductEntity>,
    myOrders: List<ResellOrder>,
    isLoading: Boolean,
    unreadNotificationCount: Int = 0,
    resellRegionFilter: String = "LOCAL",
    onSetRegionFilter: (String) -> Unit = {},
    onNotificationsClick: () -> Unit,
    onDepositClick: () -> Unit,
    onSearch: (category: String?, code: String?) -> Unit,
    onLoadOrders: () -> Unit,
    onToggleFavorite: (ResellProduct, Boolean) -> Unit,
    onPlaceOrder: (
        product: ResellProduct,
        name: String,
        mobile: String,
        address: String,
        email: String?,
        customerVillage: String,
        customerUpazila: String,
        customerDistrict: String,
        customerDivision: String,
        customerCountry: String,
        customerGender: String,
        selectedVariants: List<SmmFieldEntry>
    ) -> Unit,
    onBannerClick: (BannerItem) -> Unit = {},
    onAdClick: (AdBannerItem) -> Unit = {},
    onOpenPublisherChat: (buyerUid: String, publisherUid: String, title: String) -> Unit = { _, _, _ -> },
    onReportProblem: (title: String, desc: String, telegram: String) -> Unit = { _, _, _ -> }
) {
    val strings = LocalFleearnStrings.current
    val currency = LocalAppCurrency.current
    val ext = LocalFleearnColors.current
    val canWork = FleearnDomainEngine.canPerformWork(profile)

    var codeQuery by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf<String?>(null) }
    var showFavoritesOnly by remember { mutableStateOf(false) }
    var showOrdersDialog by remember { mutableStateOf(false) }
    var detailProduct by remember { mutableStateOf<ResellProduct?>(null) }
    var orderProduct by remember { mutableStateOf<Pair<ResellProduct, List<SmmFieldEntry>>?>(null) }

    val favoriteIds = remember(favorites) { favorites.map { it.productId }.toSet() }
    val products = remember(feed, showFavoritesOnly, favoriteIds, resellRegionFilter) {
        val raw = feed?.products.orEmpty().filter {
            resellRegionFilter.isBlank() || it.regionType.equals(resellRegionFilter, ignoreCase = true)
        }
        if (showFavoritesOnly) raw.filter { it.id in favoriteIds } else raw
    }

    orderProduct?.let { (product, chosenVariants) ->
        ResellOrderNowDialog(
            product = product,
            selectedVariants = chosenVariants,
            isLoading = isLoading,
            onDismiss = { orderProduct = null },
            onConfirm = { name, mobile, addr, email, village, upazila, district, division, country, gender ->
                orderProduct = null
                detailProduct = null
                onPlaceOrder(product, name, mobile, addr, email, village, upazila, district, division, country, gender, chosenVariants)
            }
        )
    }

    detailProduct?.let { product ->
        val isFav = product.id in favoriteIds
        ResellProductDetailScreen(
            product = product,
            isFavorite = isFav,
            canPerformWork = canWork,
            onBack = { detailProduct = null },
            onToggleFavorite = { onToggleFavorite(product, isFav) },
            onOrderNow = { chosen -> orderProduct = product to chosen },
            onChatWithPublisher = {
                val myUid = profile?.uid.orEmpty()
                if (myUid.isNotBlank() && product.publisherUid.isNotBlank()) {
                    onOpenPublisherChat(myUid, product.publisherUid, product.publisherOrgName ?: product.title)
                }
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

        // Top Product Code Search + Square-Rounded Favorites & Track Buttons
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FleearnCompactSearchField(
                    value = codeQuery,
                    onValueChange = {
                        codeQuery = it
                        onSearch(selectedCategory, it.trim().takeIf { q -> q.isNotEmpty() })
                    },
                    placeholder = strings.searchProductCodeHint,
                    modifier = Modifier.weight(1f),
                    testTag = "resell_search_input"
                )
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    tonalElevation = 0.dp,
                    border = BorderStroke(1.dp, if (showFavoritesOnly) FleearnMagenta else ext.glassBorder),
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .clickable { showFavoritesOnly = !showFavoritesOnly }
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (showFavoritesOnly) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                            contentDescription = strings.favoritesLabel,
                            tint = FleearnMagentaBright,
                            modifier = Modifier.size(21.dp)
                        )
                    }
                }
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    tonalElevation = 0.dp,
                    border = BorderStroke(1.dp, ext.glassBorder),
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .clickable { onLoadOrders(); showOrdersDialog = true }
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Outlined.LocalShipping,
                            contentDescription = strings.trackOrdersLabel,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(21.dp)
                        )
                    }
                }
            }
        }

        // Sponsored Space / Ad Box + 10-Banner Admin Carousel (4s switch)
        item {
            Box(modifier = Modifier.padding(horizontal = 16.dp)) {
                val banners = feed?.banners.orEmpty()
                if (banners.isNotEmpty()) {
                    HomeBannerCarousel(
                        banners = banners.take(10),
                        intervalMs = 4000L,
                        onBannerClick = onBannerClick
                    )
                } else {
                    RotatingPublisherAdBox(
                        ads = feed?.ads.orEmpty(),
                        intervalMs = 5000L,
                        onAdClick = onAdClick
                    )
                }
            }
        }

        // Local / International Toggle above Categories
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf("LOCAL" to "Local", "INTERNATIONAL" to "International").forEach { (code, label) ->
                    CategoryPillChip(
                        label = label,
                        selected = resellRegionFilter.equals(code, ignoreCase = true),
                        onClick = { onSetRegionFilter(code) }
                    )
                }
            }
        }

        // Category Pills (#BF0C57 active pill)
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                CategoryPillChip(
                    label = "All products",
                    selected = selectedCategory == null,
                    onClick = { selectedCategory = null; onSearch(null, codeQuery.trim().takeIf { it.isNotEmpty() }) }
                )
                feed?.categories.orEmpty().forEach { cat ->
                    CategoryPillChip(
                        label = cat,
                        selected = selectedCategory == cat,
                        onClick = { selectedCategory = cat; onSearch(cat, codeQuery.trim().takeIf { it.isNotEmpty() }) }
                    )
                }
            }
        }

        if (products.isEmpty()) {
            item {
                Box(modifier = Modifier.padding(horizontal = 16.dp)) {
                    DashedEmptyStateCard(
                        icon = Icons.Outlined.Inventory2,
                        title = if (showFavoritesOnly) "No saved favorites yet." else "No products found."
                    )
                }
            }
        } else {
            val rows = products.chunked(2)
            items(rows.size) { rowIndex ->
                val pair = rows[rowIndex]
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(IntrinsicSize.Max)
                        .padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    pair.forEach { product ->
                        val isFav = product.id in favoriteIds
                        FleearnLuxuryCard(
                            onClick = { detailProduct = product },
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                        ) {
                            Box {
                                AsyncImage(
                                    model = product.images.firstOrNull(),
                                    contentDescription = product.title,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxWidth().height(110.dp).clip(RoundedCornerShape(14.dp))
                                )
                                IconButton(
                                    onClick = { onToggleFavorite(product, isFav) },
                                    modifier = Modifier.align(Alignment.TopEnd)
                                ) {
                                    Icon(
                                        if (isFav) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                                        contentDescription = "Favorite",
                                        tint = FleearnMagenta
                                    )
                                }
                            }
                            Spacer(Modifier.height(6.dp))
                            Text(product.title, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(
                                text = "Code: ${product.productCode} · ${product.regionType}",
                                fontFamily = LocalFleearnFontFamily.current,
                                style = MaterialTheme.typography.labelSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "Admin: ${formatMoney(product.adminPriceBdt, currency)}",
                                style = MaterialTheme.typography.bodyMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "Resell: ${formatMoney(product.resellPriceBdt, currency)}",
                                color = ext.profitGreen,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(Modifier.weight(1f))
                            Spacer(Modifier.height(8.dp))
                            FleearnPrimaryButton(
                                text = strings.learnMoreLabel,
                                onClick = { detailProduct = product },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                    if (pair.size == 1) Spacer(Modifier.weight(1f))
                }
                if ((rowIndex + 1) % 2 == 0) {
                    Spacer(Modifier.height(10.dp))
                    Box(modifier = Modifier.padding(horizontal = 16.dp)) {
                        RotatingPublisherAdBox(
                            ads = feed?.ads.orEmpty(),
                            intervalMs = 5000L,
                            onAdClick = onAdClick
                        )
                    }
                }
            }
        }
    }

    if (showOrdersDialog) {
        AlertDialog(
            onDismissRequest = { showOrdersDialog = false },
            title = { Text("Track Reselling Orders", fontWeight = FontWeight.Bold) },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState()).imePadding(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (myOrders.isEmpty()) {
                        Text("No reselling orders placed yet.")
                    } else {
                        myOrders.forEach { order ->
                            FleearnLuxuryCard(modifier = Modifier.fillMaxWidth()) {
                                Text("${order.productTitle} (#${order.productCode})", fontWeight = FontWeight.Bold)
                                Text("Customer: ${order.customerName} (${order.customerMobile})")
                                Text(
                                    text = "Paid Escrow: ${order.paidBdt} BDT · Profit on Confirm: ${order.cashbackCreditedBdt} BDT",
                                    color = ext.profitGreen,
                                    style = MaterialTheme.typography.bodySmall
                                )
                                Text("Status: ${order.status}", fontWeight = FontWeight.SemiBold)
                                val buyerUid = profile?.uid.orEmpty()
                                if (order.publisherUid.isNotBlank() && buyerUid.isNotBlank()) {
                                    Spacer(Modifier.height(6.dp))
                                    OutlinedButton(
                                        onClick = {
                                            showOrdersDialog = false
                                            onOpenPublisherChat(buyerUid, order.publisherUid, order.productTitle)
                                        },
                                        modifier = Modifier.fillMaxWidth().heightIn(min = 44.dp)
                                    ) {
                                        Text("Chat with Publisher")
                                    }
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = { FleearnPrimaryButton("Close", onClick = { showOrdersDialog = false }) }
        )
    }
}

@Composable
private fun CategoryPillChip(label: String, selected: Boolean, onClick: () -> Unit) {
    val ext = LocalFleearnColors.current
    Surface(
        shape = RoundedCornerShape(50),
        color = if (selected) FleearnMagenta else MaterialTheme.colorScheme.surfaceVariant,
        border = if (selected) null else BorderStroke(1.dp, ext.glassBorder),
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .clickable(onClick = onClick)
    ) {
        Text(
            text = label,
            color = if (selected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp)
        )
    }
}

@Composable
private fun ResellOrderNowDialog(
    product: ResellProduct,
    selectedVariants: List<SmmFieldEntry> = emptyList(),
    isLoading: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (
        name: String,
        mobile: String,
        address: String,
        email: String?,
        village: String,
        upazila: String,
        district: String,
        division: String,
        country: String,
        gender: String
    ) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var mobile by remember { mutableStateOf("") }
    var address by remember { mutableStateOf("") }
    var village by remember { mutableStateOf("") }
    var upazila by remember { mutableStateOf("") }
    var district by remember { mutableStateOf("") }
    var division by remember { mutableStateOf("") }
    var country by remember { mutableStateOf("Bangladesh") }
    var gender by remember { mutableStateOf("Male") }
    var email by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Order ${product.title}", fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()).imePadding(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (selectedVariants.isNotEmpty()) {
                    Text(
                        text = "Selected: ${selectedVariants.joinToString(" · ") { "${it.label}: ${it.value}" }}",
                        style = MaterialTheme.typography.labelMedium,
                        color = FleearnMagentaBright,
                        fontWeight = FontWeight.Bold
                    )
                }
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Customer Name *") }, singleLine = true)
                OutlinedTextField(
                    value = mobile,
                    onValueChange = { mobile = it.filter(Char::isDigit) },
                    label = { Text("Customer Mobile *") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    singleLine = true
                )
                OutlinedTextField(value = address, onValueChange = { address = it }, label = { Text("Detailed Delivery Address *") })
                OutlinedTextField(value = village, onValueChange = { village = it }, label = { Text("Village / Road *") }, singleLine = true)
                OutlinedTextField(value = upazila, onValueChange = { upazila = it }, label = { Text("Upazila / Thana *") }, singleLine = true)
                OutlinedTextField(value = district, onValueChange = { district = it }, label = { Text("District *") }, singleLine = true)
                OutlinedTextField(value = division, onValueChange = { division = it }, label = { Text("Division / State *") }, singleLine = true)
                OutlinedTextField(value = country, onValueChange = { country = it }, label = { Text("Country *") }, singleLine = true)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("Male", "Female", "Other").forEach { g ->
                        FilterChip(selected = gender == g, onClick = { gender = g }, label = { Text(g) })
                    }
                }
                OutlinedTextField(value = email, onValueChange = { email = it }, label = { Text("Customer Email (Optional)") }, singleLine = true)
                Text(
                    "Escrow Hold: ${product.resellPriceBdt} BDT deducted now (PENDING). On delivery confirmation, Publisher receives ${product.adminPriceBdt} BDT and you receive +${product.cashbackProfitBdt} BDT cashback profit (or full refund if rejected).",
                    color = LocalFleearnColors.current.profitGreen,
                    fontWeight = FontWeight.SemiBold,
                    style = MaterialTheme.typography.bodySmall
                )
            }
        },
        confirmButton = {
            FleearnPrimaryButton(
                "Confirm Order",
                enabled = !isLoading && name.isNotBlank() && mobile.length >= 10 && address.isNotBlank() &&
                    village.isNotBlank() && upazila.isNotBlank() && district.isNotBlank() &&
                    division.isNotBlank() && country.isNotBlank(),
                onClick = {
                    onConfirm(
                        name.trim(),
                        mobile.trim(),
                        address.trim(),
                        email.trim().takeIf { it.isNotEmpty() },
                        village.trim(),
                        upazila.trim(),
                        district.trim(),
                        division.trim(),
                        country.trim(),
                        gender
                    )
                }
            )
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

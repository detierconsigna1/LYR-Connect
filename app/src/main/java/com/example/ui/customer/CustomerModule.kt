package com.example.ui.customer

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.Assignment
import androidx.compose.material.icons.outlined.CreditCard
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.Logout
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.ShoppingBag
import androidx.compose.material.icons.outlined.SupportAgent
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.AppNotification
import com.example.model.CustomerInquiry
import com.example.model.FinancingApplication
import com.example.model.PaymentAccount
import com.example.model.Product
import com.example.model.ProductCategory
import com.example.model.TransactionRecord
import com.example.model.UserProfile
import com.example.model.calculateFinancingTerms
import com.example.model.formatPhp
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.ProductVisual
import com.example.ui.components.StatusBadge
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.MediumBlueSecondary
import com.example.ui.theme.NavyPrimary
import com.example.ui.theme.SkyBlueAccent
import com.example.ui.theme.SuccessGreen

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CustomerShell(
    profile: UserProfile?,
    products: List<Product>,
    applications: List<FinancingApplication>,
    payments: List<PaymentAccount>,
    transactions: List<TransactionRecord>,
    notifications: List<AppNotification>,
    inquiries: List<CustomerInquiry>,
    isWideScreen: Boolean,
    darkModeOverride: Boolean?,
    onToggleTheme: (Boolean?) -> Unit,
    onOpenAiAssistant: () -> Unit,
    onOpenWizard: (Product, Boolean) -> Unit,
    onCancelApplication: (String) -> Unit,
    onMarkNotificationRead: (String) -> Unit,
    onSubmitInquiry: (String, String, String) -> Unit,
    onUpdateProfile: (String, String, String, String, String) -> Unit,
    onSignOut: () -> Unit,
    adminReturnBanner: (@Composable () -> Unit)? = null,
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    var searchQuery by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf("All") }
    var detailProduct by remember { mutableStateOf<Product?>(null) }
    var detailApplication by remember { mutableStateOf<FinancingApplication?>(null) }
    var showNotificationsSheet by remember { mutableStateOf(false) }
    var showInquiryDialog by remember { mutableStateOf(false) }

    val unreadCount = notifications.count { !it.read }
    val navItems = listOf(
        "Home" to Icons.Outlined.Home,
        "Products" to Icons.Outlined.ShoppingBag,
        "Applications" to Icons.Outlined.Assignment,
        "Payments" to Icons.Outlined.CreditCard,
        "Profile" to Icons.Outlined.Person,
    )

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("LYR Connect", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text(
                            text = "Customer Portal",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.78f),
                        )
                    }
                },
                actions = {
                    IconButton(
                        onClick = { showNotificationsSheet = true },
                        modifier = Modifier.testTag("notifications_button"),
                    ) {
                        BadgedBox(
                            badge = {
                                if (unreadCount > 0) {
                                    Badge { Text(unreadCount.toString()) }
                                }
                            }
                        ) {
                            Icon(Icons.Filled.Notifications, contentDescription = "Notifications")
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = NavyPrimary,
                    titleContentColor = Color.White,
                    actionIconContentColor = Color.White,
                ),
            )
        },
        bottomBar = {
            if (!isWideScreen) {
                NavigationBar {
                    navItems.forEachIndexed { idx, (label, icon) ->
                        NavigationBarItem(
                            selected = selectedTab == idx,
                            onClick = { selectedTab = idx },
                            icon = { Icon(icon, contentDescription = label) },
                            label = { Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        )
                    }
                }
            }
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = onOpenAiAssistant,
                containerColor = SkyBlueAccent,
                contentColor = Color.White,
                modifier = Modifier.testTag("ai_assistant_fab"),
            ) {
                Icon(Icons.Filled.AutoAwesome, contentDescription = "Open LYR AI Assistant")
            }
        }
    ) { innerPadding ->
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(MaterialTheme.colorScheme.background),
        ) {
            if (isWideScreen) {
                NavigationRail {
                    navItems.forEachIndexed { idx, (label, icon) ->
                        NavigationRailItem(
                            selected = selectedTab == idx,
                            onClick = { selectedTab = idx },
                            icon = { Icon(icon, contentDescription = label) },
                            label = { Text(label) },
                        )
                    }
                }
            }

            Column(modifier = Modifier.fillMaxSize()) {
                adminReturnBanner?.invoke()
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.TopCenter,
                ) {
                    when (selectedTab) {
                        0 -> CustomerHomeTab(
                            profile = profile,
                            products = products,
                            applications = applications,
                            payments = payments,
                            unreadCount = unreadCount,
                            searchQuery = searchQuery,
                            onSearchChange = {
                                searchQuery = it
                                if (it.isNotBlank()) selectedTab = 1
                            },
                            onCategoryPick = { cat ->
                                selectedCategory = cat
                                selectedTab = 1
                            },
                            onProductClick = { detailProduct = it },
                            onGoApplications = { selectedTab = 2 },
                            onGoPayments = { selectedTab = 3 },
                            onOpenNotifications = { showNotificationsSheet = true },
                            onOpenAiAssistant = onOpenAiAssistant,
                            onOpenSupport = { showInquiryDialog = true },
                        )
                        1 -> CustomerProductsTab(
                            products = products,
                            searchQuery = searchQuery,
                            onSearchChange = { searchQuery = it },
                            selectedCategory = selectedCategory,
                            onCategoryChange = { selectedCategory = it },
                            onProductClick = { detailProduct = it },
                        )
                        2 -> CustomerApplicationsTab(
                            applications = applications,
                            onOpenDetails = { detailApplication = it },
                            onBrowseProducts = { selectedTab = 1 },
                        )
                        3 -> CustomerPaymentsTab(
                            payments = payments,
                            transactions = transactions,
                        )
                        4 -> CustomerProfileTab(
                            profile = profile,
                            inquiries = inquiries,
                            darkModeOverride = darkModeOverride,
                            onToggleTheme = onToggleTheme,
                            onUpdateProfile = onUpdateProfile,
                            onOpenSupport = { showInquiryDialog = true },
                            onSignOut = onSignOut,
                        )
                    }
                }
            }
        }
    }

    detailProduct?.let { prod ->
        ModalBottomSheet(onDismissRequest = { detailProduct = null }) {
            ProductDetailSheet(
                product = prod,
                onBuyCash = {
                    detailProduct = null
                    onOpenWizard(prod, false)
                },
                onApplyFinancing = {
                    detailProduct = null
                    onOpenWizard(prod, true)
                },
            )
        }
    }

    detailApplication?.let { app ->
        AlertDialog(
            onDismissRequest = { detailApplication = null },
            title = { Text("Application ${app.referenceNumber}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    StatusBadge(app.status)
                    Spacer(Modifier.height(4.dp))
                    Text("Product: ${app.productName}", fontWeight = FontWeight.SemiBold)
                    Text("Option: ${app.purchaseOption}")
                    Text("Price: ${formatPhp(app.productPricePhp)}")
                    if (app.termMonths > 0) {
                        Text("Down Payment: ${formatPhp(app.downPaymentPhp)}")
                        Text("Monthly: ${formatPhp(app.monthlyAmortizationPhp)} x ${app.termMonths} mos")
                    }
                    Text("Uploaded Docs: ${app.uploadedDocCount} / ${app.documentChecklist.size}")
                    HorizontalDivider()
                    Text("Latest Remarks:", style = MaterialTheme.typography.labelMedium)
                    Text(app.latestRemarks, style = MaterialTheme.typography.bodySmall)
                }
            },
            confirmButton = {
                TextButton(onClick = { detailApplication = null }) { Text("Close") }
            },
            dismissButton = {
                if (!app.parsedStatus.isTerminal) {
                    TextButton(
                        onClick = {
                            onCancelApplication(app.id)
                            detailApplication = null
                        }
                    ) {
                        Text("Cancel Application", color = MaterialTheme.colorScheme.error)
                    }
                }
            },
        )
    }

    if (showNotificationsSheet) {
        ModalBottomSheet(onDismissRequest = { showNotificationsSheet = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text("Notifications", style = MaterialTheme.typography.headlineSmall)
                if (notifications.isEmpty()) {
                    EmptyStateCard("No notifications yet", "Application and payment alerts will appear here.")
                } else {
                    LazyColumn(
                        modifier = Modifier.height(340.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        items(notifications, key = { it.id }) { notif ->
                            Card(
                                colors = CardDefaults.cardColors(
                                    containerColor = if (notif.read) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.primaryContainer
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onMarkNotificationRead(notif.id) },
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                        Text(notif.title, style = MaterialTheme.typography.titleSmall)
                                        StatusBadge(notif.category)
                                    }
                                    Spacer(Modifier.height(4.dp))
                                    Text(notif.message, style = MaterialTheme.typography.bodySmall)
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(16.dp))
            }
        }
    }

    if (showInquiryDialog) {
        var subject by remember { mutableStateOf("") }
        var body by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showInquiryDialog = false },
            title = { Text("Contact LYR Branch Support") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = subject,
                        onValueChange = { subject = it },
                        label = { Text("Subject") },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = body,
                        onValueChange = { body = it },
                        label = { Text("Message / Question") },
                        minLines = 3,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (subject.isNotBlank() && body.isNotBlank()) {
                            onSubmitInquiry(profile?.fullName ?: "Customer", subject, body)
                            showInquiryDialog = false
                        }
                    }
                ) { Text("Send") }
            },
            dismissButton = {
                TextButton(onClick = { showInquiryDialog = false }) { Text("Cancel") }
            },
        )
    }
}

@Composable
private fun CustomerHomeTab(
    profile: UserProfile?,
    products: List<Product>,
    applications: List<FinancingApplication>,
    payments: List<PaymentAccount>,
    unreadCount: Int,
    searchQuery: String,
    onSearchChange: (String) -> Unit,
    onCategoryPick: (String) -> Unit,
    onProductClick: (Product) -> Unit,
    onGoApplications: () -> Unit,
    onGoPayments: () -> Unit,
    onOpenNotifications: () -> Unit,
    onOpenAiAssistant: () -> Unit,
    onOpenSupport: () -> Unit,
) {
    val firstName = profile?.fullName?.split(" ")?.firstOrNull()?.takeIf { it.isNotBlank() } ?: "Valued Customer"
    Column(
        modifier = Modifier
            .widthIn(max = 800.dp)
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        // Greeting + Search
        Text("Magandang araw, $firstName!", style = MaterialTheme.typography.headlineMedium)
        OutlinedTextField(
            value = searchQuery,
            onValueChange = onSearchChange,
            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
            placeholder = { Text("Search appliances, electronics, phones...") },
            singleLine = true,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth().testTag("home_search_input"),
        )

        // Hero Banner
        Card(
            shape = RoundedCornerShape(20.dp),
            modifier = Modifier.fillMaxWidth().height(156.dp),
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                Image(
                    painter = painterResource(id = R.drawable.img_lyr_hero_banner),
                    contentDescription = "LYR Connect Retail & Financing",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.horizontalGradient(
                                listOf(NavyPrimary.copy(alpha = 0.88f), NavyPrimary.copy(alpha = 0.40f))
                            )
                        )
                        .padding(18.dp),
                ) {
                    Column(
                        verticalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        Column {
                            Text(
                                text = "Flexible Financing Made Simple",
                                style = MaterialTheme.typography.titleLarge,
                                color = Color.White,
                            )
                            Text(
                                text = "Browse appliances, electronics & gadgets with transparent monthly terms.",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.88f),
                            )
                        }
                        Button(
                            onClick = onOpenAiAssistant,
                            colors = ButtonDefaults.buttonColors(containerColor = SkyBlueAccent, contentColor = Color.White),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                        ) {
                            Icon(Icons.Filled.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Ask LYR AI Assistant")
                        }
                    }
                }
            }
        }

        // Quick Shortcuts (minimalist, clean)
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            QuickActionCard(
                title = "My Applications",
                subtitle = "${applications.size} active",
                icon = Icons.Outlined.Assignment,
                onClick = onGoApplications,
                modifier = Modifier.weight(1f),
            )
            QuickActionCard(
                title = "Payments",
                subtitle = "${payments.size} accounts",
                icon = Icons.Outlined.CreditCard,
                onClick = onGoPayments,
                modifier = Modifier.weight(1f),
            )
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            QuickActionCard(
                title = "Notifications",
                subtitle = "$unreadCount unread",
                icon = Icons.Filled.Notifications,
                onClick = onOpenNotifications,
                modifier = Modifier.weight(1f),
            )
            QuickActionCard(
                title = "Branch Support",
                subtitle = "Ask an officer",
                icon = Icons.Outlined.SupportAgent,
                onClick = onOpenSupport,
                modifier = Modifier.weight(1f),
            )
        }

        // Product Categories
        Text("Categories", style = MaterialTheme.typography.titleMedium)
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            listOf("All", "Electronics", "Appliances", "Mobile Phones", "Furniture", "Other Products").forEach { cat ->
                FilterChip(
                    selected = false,
                    onClick = { onCategoryPick(cat) },
                    label = { Text(cat) },
                )
            }
        }

        // Featured Products
        Text("Featured Products", style = MaterialTheme.typography.titleMedium)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            items(products.filter { it.active }.take(6), key = { it.id }) { prod ->
                Card(
                    modifier = Modifier
                        .width(210.dp)
                        .clickable { onProductClick(prod) },
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                ) {
                    Column {
                        ProductVisual(
                            imageKey = prod.imageKey,
                            contentDescription = prod.name,
                            modifier = Modifier.fillMaxWidth().height(120.dp),
                        )
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(prod.category, style = MaterialTheme.typography.labelSmall, color = SkyBlueAccent)
                            Text(prod.name, style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            Text(
                                text = formatPhp(prod.pricePhp),
                                style = MaterialTheme.typography.titleMedium,
                                fontFamily = JetBrainsMonoFontFamily,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickActionCard(
    title: String,
    subtitle: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Card(
        modifier = modifier.clickable(onClick = onClick),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center,
            ) {
                Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimaryContainer, modifier = Modifier.size(20.dp))
            }
            Column {
                Text(title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun CustomerProductsTab(
    products: List<Product>,
    searchQuery: String,
    onSearchChange: (String) -> Unit,
    selectedCategory: String,
    onCategoryChange: (String) -> Unit,
    onProductClick: (Product) -> Unit,
) {
    val filtered = remember(products, searchQuery, selectedCategory) {
        products.filter { p ->
            p.active &&
                (selectedCategory == "All" || p.category.equals(selectedCategory, ignoreCase = true)) &&
                (searchQuery.isBlank() || p.name.contains(searchQuery, ignoreCase = true) ||
                    p.description.contains(searchQuery, ignoreCase = true))
        }
    }

    Column(
        modifier = Modifier
            .widthIn(max = 800.dp)
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        OutlinedTextField(
            value = searchQuery,
            onValueChange = onSearchChange,
            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
            placeholder = { Text("Search products...") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("catalog_search_input"),
        )
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            listOf("All", "Electronics", "Appliances", "Mobile Phones", "Furniture", "Other Products").forEach { cat ->
                FilterChip(
                    selected = selectedCategory == cat,
                    onClick = { onCategoryChange(cat) },
                    label = { Text(cat) },
                )
            }
        }
        if (filtered.isEmpty()) {
            EmptyStateCard("No matching products", "Try a different keyword or category filter.")
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items(filtered, key = { it.id }) { prod ->
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onProductClick(prod) },
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    ) {
                        Row(modifier = Modifier.padding(12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            ProductVisual(
                                imageKey = prod.imageKey,
                                contentDescription = prod.name,
                                modifier = Modifier.size(92.dp).clip(RoundedCornerShape(12.dp)),
                            )
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(prod.category, style = MaterialTheme.typography.labelSmall, color = SkyBlueAccent)
                                Text(prod.name, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                Text(
                                    text = formatPhp(prod.pricePhp),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                                Text(
                                    text = if (prod.isOutOfStock) "Out of stock" else "${prod.stockCount} in stock • " +
                                        if (prod.financingEligible) "Up to ${prod.maxTermMonths} mos" else "Cash only",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (prod.isOutOfStock) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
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
private fun ProductDetailSheet(
    product: Product,
    onBuyCash: () -> Unit,
    onApplyFinancing: () -> Unit,
) {
    val (dp, mo12) = calculateFinancingTerms(product.pricePhp, product.minDownPaymentPercent, 12)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        ProductVisual(
            imageKey = product.imageKey,
            contentDescription = product.name,
            modifier = Modifier.fillMaxWidth().height(190.dp).clip(RoundedCornerShape(16.dp)),
        )
        Text(product.category, style = MaterialTheme.typography.labelMedium, color = SkyBlueAccent)
        Text(product.name, style = MaterialTheme.typography.headlineSmall)
        Text(
            text = formatPhp(product.pricePhp),
            style = MaterialTheme.typography.headlineMedium,
            fontFamily = JetBrainsMonoFontFamily,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary,
        )
        Text(product.description, style = MaterialTheme.typography.bodyMedium)
        Surface(
            color = MaterialTheme.colorScheme.surfaceVariant,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = if (product.isOutOfStock) "Currently Out of Stock" else "Available: ${product.stockCount} units",
                    style = MaterialTheme.typography.titleSmall,
                    color = if (product.isOutOfStock) MaterialTheme.colorScheme.error else SuccessGreen,
                )
                if (product.financingEligible) {
                    Text(
                        text = "Financing Available: Min ${product.minDownPaymentPercent}% down (${formatPhp(dp)}) • Est. ${formatPhp(mo12)}/mo for 12 mos",
                        style = MaterialTheme.typography.bodySmall,
                    )
                } else {
                    Text("Purchase Option: Cash Purchase Only", style = MaterialTheme.typography.bodySmall)
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            OutlinedButton(
                onClick = onBuyCash,
                enabled = !product.isOutOfStock,
                modifier = Modifier.weight(1f).height(48.dp).testTag("buy_product_button"),
            ) { Text("Buy Product") }
            if (product.financingEligible) {
                Button(
                    onClick = onApplyFinancing,
                    enabled = !product.isOutOfStock,
                    modifier = Modifier.weight(1f).height(48.dp).testTag("apply_financing_button"),
                ) { Text("Apply Financing") }
            }
        }
        Spacer(Modifier.height(16.dp))
    }
}

@Composable
private fun CustomerApplicationsTab(
    applications: List<FinancingApplication>,
    onOpenDetails: (FinancingApplication) -> Unit,
    onBrowseProducts: () -> Unit,
) {
    Column(
        modifier = Modifier
            .widthIn(max = 800.dp)
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("My Applications", style = MaterialTheme.typography.headlineSmall)
        if (applications.isEmpty()) {
            EmptyStateCard("No Applications Yet", "Browse products and start a 5-step digital purchase or financing application.")
            Button(onClick = onBrowseProducts, modifier = Modifier.fillMaxWidth().height(48.dp)) {
                Text("Browse Product Catalog")
            }
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items(applications, key = { it.id }) { app ->
                    Card(
                        modifier = Modifier.fillMaxWidth().clickable { onOpenDetails(app) },
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text(app.referenceNumber, style = MaterialTheme.typography.labelLarge, fontFamily = JetBrainsMonoFontFamily)
                                StatusBadge(app.status)
                            }
                            Text(app.productName, style = MaterialTheme.typography.titleMedium)
                            Text("${app.purchaseOption} • ${formatPhp(app.productPricePhp)}", style = MaterialTheme.typography.bodySmall)
                            Text("Remarks: ${app.latestRemarks}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            TextButton(onClick = { onOpenDetails(app) }, contentPadding = PaddingValues(0.dp)) {
                                Text("View Details")
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CustomerPaymentsTab(
    payments: List<PaymentAccount>,
    transactions: List<TransactionRecord>,
) {
    Column(
        modifier = Modifier
            .widthIn(max = 800.dp)
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("Payment Information", style = MaterialTheme.typography.headlineSmall)
        if (payments.isEmpty()) {
            EmptyStateCard(
                title = "No Active Payment Schedules",
                message = "Approved financing applications will appear here with your balance, payment schedule, and next due date."
            )
        } else {
            payments.forEach { pay ->
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(pay.productName, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                            StatusBadge(pay.status)
                        }
                        Text("Ref: ${pay.referenceNumber} • ${pay.paymentScheduleLabel}", style = MaterialTheme.typography.bodySmall)
                        HorizontalDivider()
                        Text("Total Amount: ${formatPhp(pay.totalAmountPhp)}", style = MaterialTheme.typography.bodyMedium)
                        Text("Recorded Payments: ${formatPhp(pay.paidAmountPhp)}", style = MaterialTheme.typography.bodyMedium, color = SuccessGreen)
                        Text(
                            text = "Remaining Balance: ${formatPhp(pay.remainingBalancePhp)}",
                            style = MaterialTheme.typography.titleMedium,
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                        )
                        Text("Next Payment Date: ${pay.nextPaymentDate}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }

        Text("Payment History", style = MaterialTheme.typography.titleMedium)
        if (transactions.isEmpty()) {
            EmptyStateCard("No Payment History", "Branch-recorded official receipts will appear here.")
        } else {
            transactions.forEach { tx ->
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column {
                            Text(tx.productName, style = MaterialTheme.typography.titleSmall)
                            Text("${tx.receiptNumber} • ${tx.paymentMethod}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Text(formatPhp(tx.amountPhp), fontFamily = JetBrainsMonoFontFamily, fontWeight = FontWeight.Bold, color = SuccessGreen)
                    }
                }
            }
        }
    }
}

@Composable
private fun CustomerProfileTab(
    profile: UserProfile?,
    inquiries: List<CustomerInquiry>,
    darkModeOverride: Boolean?,
    onToggleTheme: (Boolean?) -> Unit,
    onUpdateProfile: (String, String, String, String, String) -> Unit,
    onOpenSupport: () -> Unit,
    onSignOut: () -> Unit,
) {
    var fullName by remember(profile) { mutableStateOf(profile?.fullName.orEmpty()) }
    var mobile by remember(profile) { mutableStateOf(profile?.mobileNumber.orEmpty()) }
    var username by remember(profile) { mutableStateOf(profile?.username.orEmpty()) }
    var address by remember(profile) { mutableStateOf(profile?.address.orEmpty()) }
    var birthDate by remember(profile) { mutableStateOf(profile?.birthDate.orEmpty()) }

    Column(
        modifier = Modifier
            .widthIn(max = 700.dp)
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(profile?.fullName ?: "Customer", style = MaterialTheme.typography.headlineSmall)
                Text(profile?.email.orEmpty(), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                StatusBadge(profile?.parsedRole?.displayName ?: "Customer")
            }
        }

        Text("Personal Information", style = MaterialTheme.typography.titleMedium)
        OutlinedTextField(value = fullName, onValueChange = { fullName = it }, label = { Text("Full Name") }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = mobile, onValueChange = { mobile = it }, label = { Text("Mobile Number") }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = username, onValueChange = { username = it }, label = { Text("Username") }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = address, onValueChange = { address = it }, label = { Text("Address") }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = birthDate, onValueChange = { birthDate = it }, label = { Text("Birth Date (YYYY-MM-DD)") }, modifier = Modifier.fillMaxWidth())

        Button(
            onClick = { onUpdateProfile(fullName, mobile, username, address, birthDate) },
            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("save_profile_button"),
        ) { Text("Save Profile Changes") }

        Text("Appearance", style = MaterialTheme.typography.titleMedium)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(
                selected = darkModeOverride == false,
                onClick = { onToggleTheme(false) },
                leadingIcon = { Icon(Icons.Outlined.LightMode, contentDescription = null, modifier = Modifier.size(16.dp)) },
                label = { Text("Light") },
            )
            FilterChip(
                selected = darkModeOverride == true,
                onClick = { onToggleTheme(true) },
                leadingIcon = { Icon(Icons.Outlined.DarkMode, contentDescription = null, modifier = Modifier.size(16.dp)) },
                label = { Text("Dark") },
            )
            FilterChip(
                selected = darkModeOverride == null,
                onClick = { onToggleTheme(null) },
                label = { Text("System") },
            )
        }

        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("My Support Inquiries (${inquiries.size})", style = MaterialTheme.typography.titleMedium)
            TextButton(onClick = onOpenSupport) { Text("New Inquiry") }
        }
        inquiries.forEach { inq ->
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(inq.subject, style = MaterialTheme.typography.titleSmall)
                        StatusBadge(inq.status)
                    }
                    Text(inq.message, style = MaterialTheme.typography.bodySmall)
                    if (inq.reply.isNotBlank()) {
                        Text("Branch Reply: ${inq.reply}", style = MaterialTheme.typography.bodySmall, color = MediumBlueSecondary)
                    }
                }
            }
        }

        Spacer(Modifier.height(6.dp))
        OutlinedButton(
            onClick = onSignOut,
            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("logout_button"),
        ) {
            Icon(Icons.Outlined.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text("Sign Out")
        }
    }
}

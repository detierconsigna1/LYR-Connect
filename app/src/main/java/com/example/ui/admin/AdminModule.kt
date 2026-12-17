package com.example.ui.admin

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Assessment
import androidx.compose.material.icons.outlined.Assignment
import androidx.compose.material.icons.outlined.AttachMoney
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Badge
import androidx.compose.material.icons.outlined.Cancel
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.Logout
import androidx.compose.material.icons.outlined.PendingActions
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Store
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.ActivityLog
import com.example.model.AiConfig
import com.example.model.ApplicationStatus
import com.example.model.Branch
import com.example.model.FinancingApplication
import com.example.model.Product
import com.example.model.ProductCategory
import com.example.model.TransactionRecord
import com.example.model.UserProfile
import com.example.model.UserRole
import com.example.model.formatPhp
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.StatTile
import com.example.ui.components.StatusBadge
import com.example.ui.theme.ErrorRed
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.NavyPrimary
import com.example.ui.theme.SkyBlueAccent
import com.example.ui.theme.SuccessGreen
import com.example.ui.theme.WarningOrange

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminShell(
    profile: UserProfile?,
    users: List<UserProfile>,
    products: List<Product>,
    branches: List<Branch>,
    applications: List<FinancingApplication>,
    transactions: List<TransactionRecord>,
    activityLogs: List<ActivityLog>,
    aiConfig: AiConfig,
    isWideScreen: Boolean,
    darkModeOverride: Boolean?,
    onToggleTheme: (Boolean?) -> Unit,
    onSwitchWorkspacePreview: (UserRole) -> Unit,
    onOpenAiAssistant: () -> Unit,
    onUpdateUserRole: (String, UserRole, String, Boolean) -> Unit,
    onSaveProduct: (Product) -> Unit,
    onSaveBranch: (Branch) -> Unit,
    onUpdateApplicationStatus: (FinancingApplication, ApplicationStatus, String) -> Unit,
    onUpdateAiConfig: (Boolean, Long) -> Unit,
    onSignOut: () -> Unit,
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    var editingUser by remember { mutableStateOf<UserProfile?>(null) }
    var editingProduct by remember { mutableStateOf<Product?>(null) }
    var editingApp by remember { mutableStateOf<FinancingApplication?>(null) }
    var showAddBranch by remember { mutableStateOf(false) }

    val navItems = listOf(
        "Dashboard" to Icons.Outlined.Dashboard,
        "Users" to Icons.Outlined.Group,
        "Products" to Icons.Outlined.Inventory2,
        "Apps" to Icons.Outlined.Assignment,
        "Reports" to Icons.Outlined.Assessment,
        "Settings" to Icons.Outlined.Settings,
    )

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("LYR Connect", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text("Administrator Console", style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.8f))
                    }
                },
                actions = {
                    IconButton(onClick = onOpenAiAssistant) {
                        Icon(Icons.Outlined.AutoAwesome, contentDescription = "Open LYR AI Assistant")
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
            if (selectedTab == 2) {
                FloatingActionButton(
                    onClick = { editingProduct = Product(active = true) },
                    containerColor = SkyBlueAccent,
                    contentColor = Color.White,
                ) {
                    Icon(Icons.Outlined.Add, contentDescription = "Add product")
                }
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
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
                when (selectedTab) {
                    0 -> AdminDashboardTab(users, products, applications, transactions, aiConfig)
                    1 -> AdminUsersTab(users, onEditUser = { editingUser = it })
                    2 -> AdminProductsTab(products, branches, onEditProduct = { editingProduct = it }, onAddBranch = { showAddBranch = true })
                    3 -> AdminApplicationsTab(applications, onReview = { editingApp = it })
                    4 -> AdminReportsTab(transactions, branches, users, activityLogs)
                    5 -> AdminSettingsTab(
                        profile = profile,
                        aiConfig = aiConfig,
                        darkModeOverride = darkModeOverride,
                        onToggleTheme = onToggleTheme,
                        onSwitchWorkspacePreview = onSwitchWorkspacePreview,
                        onUpdateAiConfig = onUpdateAiConfig,
                        onSignOut = onSignOut,
                    )
                }
            }
        }
    }

    editingUser?.let { user ->
        var chosenRole by remember(user) { mutableStateOf(user.parsedRole) }
        var branchId by remember(user) { mutableStateOf(user.branchId.ifBlank { "branch_davao" }) }
        var active by remember(user) { mutableStateOf(user.active) }
        AlertDialog(
            onDismissRequest = { editingUser = null },
            title = { Text("Manage User Role") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(user.fullName, style = MaterialTheme.typography.titleMedium)
                    Text(user.email, style = MaterialTheme.typography.bodySmall)
                    HorizontalDivider()
                    Text("Assign Role", style = MaterialTheme.typography.labelLarge)
                    UserRole.entries.forEach { r ->
                        FilterChip(
                            selected = chosenRole == r,
                            onClick = { chosenRole = r },
                            label = { Text(r.displayName) },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Account Active")
                        Switch(checked = active, onCheckedChange = { active = it })
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    onUpdateUserRole(user.userId.ifBlank { user.id }, chosenRole, branchId, active)
                    editingUser = null
                }) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { editingUser = null }) { Text("Cancel") }
            },
        )
    }

    editingProduct?.let { prod ->
        var name by remember(prod) { mutableStateOf(prod.name) }
        var category by remember(prod) { mutableStateOf(prod.category) }
        var desc by remember(prod) { mutableStateOf(prod.description) }
        var priceStr by remember(prod) { mutableStateOf(if (prod.pricePhp > 0) prod.pricePhp.toInt().toString() else "") }
        var stockStr by remember(prod) { mutableStateOf(prod.stockCount.toString()) }
        var financing by remember(prod) { mutableStateOf(prod.financingEligible) }

        AlertDialog(
            onDismissRequest = { editingProduct = null },
            title = { Text(if (prod.id.isBlank()) "Add Product" else "Edit Product") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Product Name") }, modifier = Modifier.fillMaxWidth())
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        ProductCategory.entries.forEach { cat ->
                            FilterChip(selected = category == cat.label, onClick = { category = cat.label }, label = { Text(cat.label) })
                        }
                    }
                    OutlinedTextField(value = priceStr, onValueChange = { priceStr = it }, label = { Text("Price (PHP)") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = stockStr, onValueChange = { stockStr = it }, label = { Text("Stock Count") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = desc, onValueChange = { desc = it }, label = { Text("Description") }, minLines = 2, modifier = Modifier.fillMaxWidth())
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Financing Eligible")
                        Switch(checked = financing, onCheckedChange = { financing = it })
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    val price = priceStr.toDoubleOrNull() ?: 0.0
                    val stock = stockStr.toLongOrNull() ?: 0L
                    val imgKey = when (category) {
                        "Electronics" -> "electronics"
                        "Appliances" -> "appliances"
                        "Mobile Phones" -> "mobile"
                        "Furniture" -> "furniture"
                        else -> "other"
                    }
                    if (name.isNotBlank() && price > 0) {
                        onSaveProduct(
                            prod.copy(
                                name = name,
                                category = category,
                                description = desc.ifBlank { "$name available at LYR Group." },
                                pricePhp = price,
                                stockCount = stock,
                                financingEligible = financing,
                                imageKey = imgKey,
                            )
                        )
                        editingProduct = null
                    }
                }) { Text("Save Product") }
            },
            dismissButton = {
                TextButton(onClick = { editingProduct = null }) { Text("Cancel") }
            },
        )
    }

    editingApp?.let { app ->
        var chosenStatus by remember(app) { mutableStateOf(app.parsedStatus) }
        var remarks by remember(app) { mutableStateOf(app.latestRemarks) }
        AlertDialog(
            onDismissRequest = { editingApp = null },
            title = { Text("Admin Override: ${app.referenceNumber}") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text("${app.applicantName} • ${app.productName}")
                    ApplicationStatus.entries.forEach { st ->
                        FilterChip(selected = chosenStatus == st, onClick = { chosenStatus = st }, label = { Text(st.label) }, modifier = Modifier.fillMaxWidth())
                    }
                    OutlinedTextField(value = remarks, onValueChange = { remarks = it }, label = { Text("Remarks") }, modifier = Modifier.fillMaxWidth())
                }
            },
            confirmButton = {
                Button(onClick = {
                    onUpdateApplicationStatus(app, chosenStatus, remarks)
                    editingApp = null
                }) { Text("Update") }
            },
            dismissButton = {
                TextButton(onClick = { editingApp = null }) { Text("Cancel") }
            },
        )
    }

    if (showAddBranch) {
        var name by remember { mutableStateOf("") }
        var city by remember { mutableStateOf("") }
        var address by remember { mutableStateOf("") }
        var phone by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAddBranch = false },
            title = { Text("Add LYR Branch") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Branch Name") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = city, onValueChange = { city = it }, label = { Text("City") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = address, onValueChange = { address = it }, label = { Text("Address") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text("Phone") }, modifier = Modifier.fillMaxWidth())
                }
            },
            confirmButton = {
                Button(onClick = {
                    if (name.isNotBlank() && city.isNotBlank()) {
                        onSaveBranch(Branch(name = name, city = city, address = address.ifBlank { city }, phone = phone.ifBlank { "(082) 200-0000" }))
                        showAddBranch = false
                    }
                }) { Text("Add Branch") }
            },
            dismissButton = {
                TextButton(onClick = { showAddBranch = false }) { Text("Cancel") }
            },
        )
    }
}

@Composable
private fun AdminDashboardTab(
    users: List<UserProfile>,
    products: List<Product>,
    applications: List<FinancingApplication>,
    transactions: List<TransactionRecord>,
    aiConfig: AiConfig,
) {
    val pending = applications.count { !it.parsedStatus.isTerminal && it.parsedStatus != ApplicationStatus.APPROVED }
    val approved = applications.count { it.parsedStatus == ApplicationStatus.APPROVED || it.parsedStatus == ApplicationStatus.COMPLETED }
    val rejected = applications.count { it.parsedStatus == ApplicationStatus.REJECTED }
    val totalSales = transactions.sumOf { it.amountPhp }
    val lowStock = products.count { it.isLowStock || it.isOutOfStock }
    val activeAgents = users.count { it.parsedRole == UserRole.AGENT && it.active }
    val totalEmployees = users.count { it.parsedRole == UserRole.EMPLOYEE }

    Column(
        modifier = Modifier
            .widthIn(max = 900.dp)
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text("Executive Operations Dashboard", style = MaterialTheme.typography.headlineSmall)
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            StatTile("Total Apps", applications.size.toString(), Icons.Outlined.Assignment, Modifier.weight(1f))
            StatTile("Pending", pending.toString(), Icons.Outlined.PendingActions, Modifier.weight(1f), WarningOrange)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            StatTile("Approved", approved.toString(), Icons.Outlined.CheckCircle, Modifier.weight(1f), SuccessGreen)
            StatTile("Rejected", rejected.toString(), Icons.Outlined.Cancel, Modifier.weight(1f), ErrorRed)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            StatTile("Completed Tx", transactions.size.toString(), Icons.Outlined.AttachMoney, Modifier.weight(1f))
            StatTile("Recorded Sales", formatPhp(totalSales), Icons.Outlined.AttachMoney, Modifier.weight(1f), SuccessGreen)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            StatTile("Available SKUs", products.size.toString(), Icons.Outlined.Inventory2, Modifier.weight(1f))
            StatTile("Low Stock", lowStock.toString(), Icons.Outlined.WarningAmber, Modifier.weight(1f), WarningOrange)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            StatTile("Active Agents", activeAgents.toString(), Icons.Outlined.Badge, Modifier.weight(1f))
            StatTile("Employees", totalEmployees.toString(), Icons.Outlined.Group, Modifier.weight(1f))
        }
        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Text("LYR AI Assistant Telemetry", style = MaterialTheme.typography.titleSmall)
                    Text("${aiConfig.totalRequests} queries • ${aiConfig.errorCount} errors", style = MaterialTheme.typography.bodySmall)
                }
                StatusBadge(if (aiConfig.assistantEnabled) "Enabled" else "Disabled")
            }
        }
    }
}

@Composable
private fun AdminUsersTab(
    users: List<UserProfile>,
    onEditUser: (UserProfile) -> Unit,
) {
    Column(
        modifier = Modifier
            .widthIn(max = 800.dp)
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text("User & Role Management (${users.size})", style = MaterialTheme.typography.headlineSmall)
        if (users.isEmpty()) {
            EmptyStateCard("No Users Loaded", "Registered Google accounts appear here for role assignment.")
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(users, key = { it.id }) { u ->
                    Card(
                        modifier = Modifier.fillMaxWidth().clickable { onEditUser(u) },
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(u.fullName, style = MaterialTheme.typography.titleSmall)
                                Text(u.email, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            StatusBadge(u.parsedRole.displayName)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AdminProductsTab(
    products: List<Product>,
    branches: List<Branch>,
    onEditProduct: (Product) -> Unit,
    onAddBranch: () -> Unit,
) {
    Column(
        modifier = Modifier
            .widthIn(max = 800.dp)
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text("Products & Inventory (${products.size})", style = MaterialTheme.typography.headlineSmall)
        products.forEach { prod ->
            Card(
                modifier = Modifier.fillMaxWidth().clickable { onEditProduct(prod) },
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            ) {
                Row(Modifier.fillMaxWidth().padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(prod.name, style = MaterialTheme.typography.titleSmall)
                        Text("${prod.category} • ${formatPhp(prod.pricePhp)}", style = MaterialTheme.typography.bodySmall)
                    }
                    StatusBadge("${prod.stockCount} left")
                }
            }
        }

        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("Branches (${branches.size})", style = MaterialTheme.typography.titleMedium)
            TextButton(onClick = onAddBranch) {
                Icon(Icons.Outlined.Store, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Add Branch")
            }
        }
        branches.forEach { br ->
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(modifier = Modifier.fillMaxWidth().padding(12.dp)) {
                    Text(br.name, style = MaterialTheme.typography.titleSmall)
                    Text("${br.city} • ${br.phone}", style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}

@Composable
private fun AdminApplicationsTab(
    applications: List<FinancingApplication>,
    onReview: (FinancingApplication) -> Unit,
) {
    Column(
        modifier = Modifier
            .widthIn(max = 800.dp)
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text("All Financing Applications (${applications.size})", style = MaterialTheme.typography.headlineSmall)
        if (applications.isEmpty()) {
            EmptyStateCard("No Applications", "Customer applications across all branches appear here.")
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(applications, key = { it.id }) { app ->
                    Card(
                        modifier = Modifier.fillMaxWidth().clickable { onReview(app) },
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(app.referenceNumber, fontFamily = JetBrainsMonoFontFamily, style = MaterialTheme.typography.labelLarge)
                                StatusBadge(app.status)
                            }
                            Text("${app.applicantName} • ${app.productName}", style = MaterialTheme.typography.titleSmall)
                            Text(app.latestRemarks, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AdminReportsTab(
    transactions: List<TransactionRecord>,
    branches: List<Branch>,
    users: List<UserProfile>,
    activityLogs: List<ActivityLog>,
) {
    val totalSales = transactions.sumOf { it.amountPhp }
    Column(
        modifier = Modifier
            .widthIn(max = 800.dp)
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("Sales, Branch & Activity Reports", style = MaterialTheme.typography.headlineSmall)
        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
            Column(modifier = Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Recorded Sales Summary", style = MaterialTheme.typography.titleMedium)
                Text("Total Revenue: ${formatPhp(totalSales)}", fontFamily = JetBrainsMonoFontFamily, style = MaterialTheme.typography.headlineSmall, color = SuccessGreen)
                Text("Transactions: ${transactions.size} • Branches: ${branches.size} • Registered Accounts: ${users.size}", style = MaterialTheme.typography.bodySmall)
            }
        }

        Text("System & AI Activity Trail", style = MaterialTheme.typography.titleMedium)
        if (activityLogs.isEmpty()) {
            EmptyStateCard("No Activity Recorded", "User, staff, and AI operations will stream here.")
        } else {
            activityLogs.take(20).forEach { log ->
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Column(modifier = Modifier.fillMaxWidth().padding(10.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(log.action, style = MaterialTheme.typography.titleSmall)
                            StatusBadge(log.actorRole)
                        }
                        Text(log.details, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}

@Composable
private fun AdminSettingsTab(
    profile: UserProfile?,
    aiConfig: AiConfig,
    darkModeOverride: Boolean?,
    onToggleTheme: (Boolean?) -> Unit,
    onSwitchWorkspacePreview: (UserRole) -> Unit,
    onUpdateAiConfig: (Boolean, Long) -> Unit,
    onSignOut: () -> Unit,
) {
    var aiEnabled by remember(aiConfig) { mutableStateOf(aiConfig.assistantEnabled) }
    var limitStr by remember(aiConfig) { mutableStateOf(aiConfig.dailyRequestLimit.toString()) }

    Column(
        modifier = Modifier
            .widthIn(max = 700.dp)
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Text("System & AI Configuration", style = MaterialTheme.typography.headlineSmall)
        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("LYR AI Assistant Control", style = MaterialTheme.typography.titleMedium)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Enable LYR AI Assistant")
                    Switch(checked = aiEnabled, onCheckedChange = { aiEnabled = it })
                }
                OutlinedTextField(
                    value = limitStr,
                    onValueChange = { limitStr = it },
                    label = { Text("Daily Request Limit per Session") },
                    modifier = Modifier.fillMaxWidth(),
                )
                Text("Active Model: ${aiConfig.primaryModel} (Fallback: ${aiConfig.fallbackModel})", style = MaterialTheme.typography.bodySmall)
                Text("Total Requests: ${aiConfig.totalRequests} • Errors: ${aiConfig.errorCount}", style = MaterialTheme.typography.bodySmall)
                Button(
                    onClick = { onUpdateAiConfig(aiEnabled, limitStr.toLongOrNull() ?: 100L) },
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                ) { Text("Save AI Configuration") }
            }
        }

        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Admin Workspace Preview", style = MaterialTheme.typography.titleMedium)
                Text("Inspect any role experience directly (available exclusively to Administrators):", style = MaterialTheme.typography.bodySmall)
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    UserRole.entries.forEach { role ->
                        FilterChip(
                            selected = role == UserRole.ADMIN,
                            onClick = { onSwitchWorkspacePreview(role) },
                            label = { Text(role.displayName) },
                        )
                    }
                }
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(selected = darkModeOverride == false, onClick = { onToggleTheme(false) }, label = { Text("Light") })
            FilterChip(selected = darkModeOverride == true, onClick = { onToggleTheme(true) }, label = { Text("Dark") })
            FilterChip(selected = darkModeOverride == null, onClick = { onToggleTheme(null) }, label = { Text("System") })
        }

        Text("Signed in as: ${profile?.email.orEmpty()}", style = MaterialTheme.typography.bodySmall)
        OutlinedButton(
            onClick = onSignOut,
            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("admin_logout_button"),
        ) {
            Icon(Icons.Outlined.Logout, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text("Sign Out")
        }
    }
}

package com.example.ui.staff

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Assignment
import androidx.compose.material.icons.outlined.AttachMoney
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.Logout
import androidx.compose.material.icons.outlined.PendingActions
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.TaskAlt
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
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
import com.example.model.AgentTask
import com.example.model.ApplicationStatus
import com.example.model.CustomerInquiry
import com.example.model.FinancingApplication
import com.example.model.PaymentAccount
import com.example.model.Product
import com.example.model.TransactionRecord
import com.example.model.UserProfile
import com.example.model.formatPhp
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.StatTile
import com.example.ui.components.StatusBadge
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.NavyPrimary
import com.example.ui.theme.SkyBlueAccent
import com.example.ui.theme.SuccessGreen
import com.example.ui.theme.WarningOrange

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AgentShell(
    profile: UserProfile?,
    assignedApplications: List<FinancingApplication>,
    products: List<Product>,
    transactions: List<TransactionRecord>,
    tasks: List<AgentTask>,
    isWideScreen: Boolean,
    onSaveRemarks: (String, String) -> Unit,
    onCreateTask: (String, String, String, String) -> Unit,
    onToggleTask: (AgentTask) -> Unit,
    onSignOut: () -> Unit,
    adminReturnBanner: (@Composable () -> Unit)? = null,
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    var editingApp by remember { mutableStateOf<FinancingApplication?>(null) }
    var showAddTask by remember { mutableStateOf(false) }

    val navItems = listOf(
        "Dashboard" to Icons.Outlined.Dashboard,
        "Applications" to Icons.Outlined.Assignment,
        "Sales" to Icons.Outlined.AttachMoney,
        "Tasks" to Icons.Outlined.TaskAlt,
        "Profile" to Icons.Outlined.Person,
    )

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("LYR Connect", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text("Agent Workspace", style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.8f))
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = NavyPrimary, titleContentColor = Color.White),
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
            if (selectedTab == 3) {
                FloatingActionButton(
                    onClick = { showAddTask = true },
                    containerColor = SkyBlueAccent,
                    contentColor = Color.White,
                ) {
                    Icon(Icons.Outlined.Add, contentDescription = "Add follow-up reminder")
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
            Column(modifier = Modifier.fillMaxSize()) {
                adminReturnBanner?.invoke()
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
                    when (selectedTab) {
                        0 -> AgentDashboardTab(assignedApplications, products, transactions)
                        1 -> StaffApplicationsList(
                            title = "Assigned Applications",
                            subtitle = "Agents monitor assigned progress and add follow-up remarks. Approvals require branch officers.",
                            applications = assignedApplications,
                            onSelect = { editingApp = it },
                        )
                        2 -> AgentSalesTab(transactions, products)
                        3 -> TasksTab(tasks = tasks, onToggle = onToggleTask)
                        4 -> StaffProfileTab(profile = profile, roleLabel = "Field & Retail Agent", onSignOut = onSignOut)
                    }
                }
            }
        }
    }

    editingApp?.let { app ->
        var remarks by remember(app) { mutableStateOf(app.latestRemarks) }
        AlertDialog(
            onDismissRequest = { editingApp = null },
            title = { Text("Follow Up: ${app.referenceNumber}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    StatusBadge(app.status)
                    Text("${app.applicantName} • ${app.productName}", style = MaterialTheme.typography.titleSmall)
                    Text("Documents Attached: ${app.uploadedDocCount} / ${app.documentChecklist.size}", style = MaterialTheme.typography.bodySmall)
                    OutlinedTextField(
                        value = remarks,
                        onValueChange = { remarks = it },
                        label = { Text("Agent Follow-up Remarks") },
                        minLines = 3,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    onSaveRemarks(app.id, remarks)
                    editingApp = null
                }) { Text("Save Remarks") }
            },
            dismissButton = {
                TextButton(onClick = { editingApp = null }) { Text("Close") }
            },
        )
    }

    if (showAddTask) {
        AddTaskDialog(
            role = "AGENT",
            onDismiss = { showAddTask = false },
            onCreate = { title, ref, due ->
                onCreateTask("AGENT", title, ref, due)
                showAddTask = false
            },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EmployeeShell(
    profile: UserProfile?,
    applications: List<FinancingApplication>,
    products: List<Product>,
    payments: List<PaymentAccount>,
    transactions: List<TransactionRecord>,
    inquiries: List<CustomerInquiry>,
    tasks: List<AgentTask>,
    activityLogs: List<ActivityLog>,
    isWideScreen: Boolean,
    onUpdateApplication: (FinancingApplication, ApplicationStatus, String) -> Unit,
    onRecordPayment: (PaymentAccount, Double, String) -> Unit,
    onUpdateStock: (String, Long) -> Unit,
    onReplyInquiry: (String, String, String) -> Unit,
    onCreateTask: (String, String, String, String) -> Unit,
    onToggleTask: (AgentTask) -> Unit,
    onSignOut: () -> Unit,
    adminReturnBanner: (@Composable () -> Unit)? = null,
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    var reviewingApp by remember { mutableStateOf<FinancingApplication?>(null) }
    var recordingPayment by remember { mutableStateOf<PaymentAccount?>(null) }
    var replyingInquiry by remember { mutableStateOf<CustomerInquiry?>(null) }
    var showAddTask by remember { mutableStateOf(false) }

    val navItems = listOf(
        "Dashboard" to Icons.Outlined.Dashboard,
        "Applications" to Icons.Outlined.Assignment,
        "Tasks" to Icons.Outlined.TaskAlt,
        "Transactions" to Icons.Outlined.ReceiptLong,
        "Profile" to Icons.Outlined.Person,
    )

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("LYR Connect", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text("Employee Operations", style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.8f))
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = NavyPrimary, titleContentColor = Color.White),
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
                    onClick = { showAddTask = true },
                    containerColor = SkyBlueAccent,
                    contentColor = Color.White,
                ) {
                    Icon(Icons.Outlined.Add, contentDescription = "Add operational task")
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
            Column(modifier = Modifier.fillMaxSize()) {
                adminReturnBanner?.invoke()
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
                    when (selectedTab) {
                        0 -> EmployeeDashboardTab(applications, tasks, products, inquiries, onReplyClick = { replyingInquiry = it }, onAdjustStock = onUpdateStock)
                        1 -> StaffApplicationsList(
                            title = "Application Processing Queue",
                            subtitle = "Verify documents, request missing requirements, or update status.",
                            applications = applications,
                            onSelect = { reviewingApp = it },
                        )
                        2 -> TasksTab(tasks = tasks, onToggle = onToggleTask)
                        3 -> EmployeeTransactionsTab(
                            payments = payments,
                            transactions = transactions,
                            activityLogs = activityLogs,
                            onRecordPayment = { recordingPayment = it },
                        )
                        4 -> StaffProfileTab(profile = profile, roleLabel = "Branch Operations Employee", onSignOut = onSignOut)
                    }
                }
            }
        }
    }

    reviewingApp?.let { app ->
        var chosenStatus by remember(app) { mutableStateOf(app.parsedStatus) }
        var remarks by remember(app) { mutableStateOf(app.latestRemarks) }
        AlertDialog(
            onDismissRequest = { reviewingApp = null },
            title = { Text("Process ${app.referenceNumber}") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text("${app.applicantName} • ${app.applicantPhone}", style = MaterialTheme.typography.titleSmall)
                    Text("${app.productName} (${app.purchaseOption})", style = MaterialTheme.typography.bodySmall)
                    Text("Documents: ${app.uploadedDocCount}/${app.documentChecklist.size} uploaded", style = MaterialTheme.typography.bodySmall)
                    HorizontalDivider()
                    Text("Update Status", style = MaterialTheme.typography.labelLarge)
                    listOf(
                        ApplicationStatus.UNDER_REVIEW,
                        ApplicationStatus.ADDITIONAL_REQUIREMENTS_NEEDED,
                        ApplicationStatus.APPROVED,
                        ApplicationStatus.REJECTED,
                        ApplicationStatus.COMPLETED,
                    ).forEach { st ->
                        FilterChip(
                            selected = chosenStatus == st,
                            onClick = { chosenStatus = st },
                            label = { Text(st.label) },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    OutlinedTextField(
                        value = remarks,
                        onValueChange = { remarks = it },
                        label = { Text("Processing Remarks") },
                        minLines = 2,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    onUpdateApplication(app, chosenStatus, remarks)
                    reviewingApp = null
                }) { Text("Save Update") }
            },
            dismissButton = {
                TextButton(onClick = { reviewingApp = null }) { Text("Cancel") }
            },
        )
    }

    recordingPayment?.let { pay ->
        var amountStr by remember(pay) { mutableStateOf("2500") }
        var method by remember(pay) { mutableStateOf("Cash") }
        AlertDialog(
            onDismissRequest = { recordingPayment = null },
            title = { Text("Record Authorized Payment") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("${pay.productName} (${pay.referenceNumber})", style = MaterialTheme.typography.titleSmall)
                    Text("Remaining Balance: ${formatPhp(pay.remainingBalancePhp)}", style = MaterialTheme.typography.bodySmall)
                    OutlinedTextField(
                        value = amountStr,
                        onValueChange = { amountStr = it },
                        label = { Text("Amount (PHP)") },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("Cash", "GCash", "Bank Transfer").forEach { m ->
                            FilterChip(selected = method == m, onClick = { method = m }, label = { Text(m) })
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    val amt = amountStr.toDoubleOrNull() ?: 0.0
                    if (amt > 0.0) {
                        onRecordPayment(pay, amt, method)
                        recordingPayment = null
                    }
                }) { Text("Record") }
            },
            dismissButton = {
                TextButton(onClick = { recordingPayment = null }) { Text("Cancel") }
            },
        )
    }

    replyingInquiry?.let { inq ->
        var replyText by remember(inq) { mutableStateOf(inq.reply) }
        AlertDialog(
            onDismissRequest = { replyingInquiry = null },
            title = { Text(inq.subject) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("From: ${inq.customerName}", style = MaterialTheme.typography.labelMedium)
                    Text(inq.message, style = MaterialTheme.typography.bodySmall)
                    OutlinedTextField(
                        value = replyText,
                        onValueChange = { replyText = it },
                        label = { Text("Branch Reply") },
                        minLines = 3,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    if (replyText.isNotBlank()) {
                        onReplyInquiry(inq.id, replyText, "Resolved")
                        replyingInquiry = null
                    }
                }) { Text("Send Reply") }
            },
            dismissButton = {
                TextButton(onClick = { replyingInquiry = null }) { Text("Close") }
            },
        )
    }

    if (showAddTask) {
        AddTaskDialog(
            role = "EMPLOYEE",
            onDismiss = { showAddTask = false },
            onCreate = { title, ref, due ->
                onCreateTask("EMPLOYEE", title, ref, due)
                showAddTask = false
            },
        )
    }
}

@Composable
private fun AgentDashboardTab(
    applications: List<FinancingApplication>,
    products: List<Product>,
    transactions: List<TransactionRecord>,
) {
    val pending = applications.count { !it.parsedStatus.isTerminal }
    val approved = applications.count { it.parsedStatus == ApplicationStatus.APPROVED }
    val salesTotal = transactions.sumOf { it.amountPhp }

    Column(
        modifier = Modifier
            .widthIn(max = 800.dp)
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("Agent Performance Overview", style = MaterialTheme.typography.headlineSmall)
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            StatTile("Assigned", applications.size.toString(), Icons.Outlined.Assignment, Modifier.weight(1f))
            StatTile("Pending", pending.toString(), Icons.Outlined.PendingActions, Modifier.weight(1f), WarningOrange)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            StatTile("Approved", approved.toString(), Icons.Outlined.CheckCircle, Modifier.weight(1f), SuccessGreen)
            StatTile("Sales Summary", formatPhp(salesTotal), Icons.Outlined.AttachMoney, Modifier.weight(1f))
        }

        Text("Product Availability Check", style = MaterialTheme.typography.titleMedium)
        products.forEach { prod ->
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(prod.name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(formatPhp(prod.pricePhp), style = MaterialTheme.typography.bodySmall, fontFamily = JetBrainsMonoFontFamily)
                    }
                    StatusBadge(if (prod.isOutOfStock) "Out of Stock" else "${prod.stockCount} units")
                }
            }
        }
    }
}

@Composable
private fun AgentSalesTab(
    transactions: List<TransactionRecord>,
    products: List<Product>,
) {
    val totalSales = transactions.sumOf { it.amountPhp }
    val estimatedCommission = totalSales * 0.03
    Column(
        modifier = Modifier
            .widthIn(max = 800.dp)
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("Sales & Commission Records", style = MaterialTheme.typography.headlineSmall)
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            StatTile("Assisted Sales", formatPhp(totalSales), Icons.Outlined.AttachMoney, Modifier.weight(1f))
            StatTile("Est. Commission (3%)", formatPhp(estimatedCommission), Icons.Outlined.ReceiptLong, Modifier.weight(1f), SuccessGreen)
        }
        if (transactions.isEmpty()) {
            EmptyStateCard("No Completed Transactions", "Completed sales tied to your agent ID will appear here. ${products.size} products are active in catalog.")
        } else {
            transactions.forEach { tx ->
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Row(Modifier.fillMaxWidth().padding(14.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                        Column {
                            Text(tx.productName, style = MaterialTheme.typography.titleSmall)
                            Text("OR: ${tx.receiptNumber} • ${tx.paymentMethod}", style = MaterialTheme.typography.bodySmall)
                        }
                        Text(formatPhp(tx.amountPhp), fontFamily = JetBrainsMonoFontFamily, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
private fun EmployeeDashboardTab(
    applications: List<FinancingApplication>,
    tasks: List<AgentTask>,
    products: List<Product>,
    inquiries: List<CustomerInquiry>,
    onReplyClick: (CustomerInquiry) -> Unit,
    onAdjustStock: (String, Long) -> Unit,
) {
    val pending = applications.count { it.parsedStatus == ApplicationStatus.SUBMITTED }
    val underReview = applications.count { it.parsedStatus == ApplicationStatus.UNDER_REVIEW }
    val needsDocs = applications.count { it.parsedStatus == ApplicationStatus.ADDITIONAL_REQUIREMENTS_NEEDED }
    val completed = applications.count { it.parsedStatus == ApplicationStatus.COMPLETED || it.parsedStatus == ApplicationStatus.APPROVED }

    Column(
        modifier = Modifier
            .widthIn(max = 800.dp)
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("Branch Operations", style = MaterialTheme.typography.headlineSmall)
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            StatTile("Submitted", pending.toString(), Icons.Outlined.PendingActions, Modifier.weight(1f), WarningOrange)
            StatTile("Under Review", underReview.toString(), Icons.Outlined.Assignment, Modifier.weight(1f))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            StatTile("Needs Docs", needsDocs.toString(), Icons.Outlined.Inventory2, Modifier.weight(1f), WarningOrange)
            StatTile("Processed", "$completed / ${tasks.size} tasks", Icons.Outlined.CheckCircle, Modifier.weight(1f), SuccessGreen)
        }

        Text("Inventory Monitor", style = MaterialTheme.typography.titleMedium)
        products.forEach { prod ->
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(prod.name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text("Stock: ${prod.stockCount}", style = MaterialTheme.typography.bodySmall)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        OutlinedButton(onClick = { if (prod.stockCount > 0) onAdjustStock(prod.id, prod.stockCount - 1) }) { Text("-1") }
                        OutlinedButton(onClick = { onAdjustStock(prod.id, prod.stockCount + 1) }) { Text("+1") }
                    }
                }
            }
        }

        Text("Customer Inquiries (${inquiries.size})", style = MaterialTheme.typography.titleMedium)
        if (inquiries.isEmpty()) {
            EmptyStateCard("No Open Inquiries", "Customer support inquiries will appear here for branch response.")
        } else {
            inquiries.forEach { inq ->
                Card(
                    modifier = Modifier.fillMaxWidth().clickable { onReplyClick(inq) },
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(inq.subject, style = MaterialTheme.typography.titleSmall)
                            StatusBadge(inq.status)
                        }
                        Text("${inq.customerName}: ${inq.message}", style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
    }
}

@Composable
private fun EmployeeTransactionsTab(
    payments: List<PaymentAccount>,
    transactions: List<TransactionRecord>,
    activityLogs: List<ActivityLog>,
    onRecordPayment: (PaymentAccount) -> Unit,
) {
    Column(
        modifier = Modifier
            .widthIn(max = 800.dp)
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("Active Customer Payment Accounts", style = MaterialTheme.typography.headlineSmall)
        if (payments.isEmpty()) {
            EmptyStateCard("No Active Financing Accounts", "Approved applications generate payment schedules here.")
        } else {
            payments.forEach { pay ->
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("${pay.productName} (${pay.referenceNumber})", style = MaterialTheme.typography.titleSmall)
                            Text("Remaining: ${formatPhp(pay.remainingBalancePhp)}", style = MaterialTheme.typography.bodySmall)
                        }
                        Button(onClick = { onRecordPayment(pay) }) { Text("Record Pay") }
                    }
                }
            }
        }

        Text("Recent Transactions (${transactions.size})", style = MaterialTheme.typography.titleMedium)
        transactions.take(10).forEach { tx ->
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Row(Modifier.fillMaxWidth().padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                    Column {
                        Text(tx.productName, style = MaterialTheme.typography.titleSmall)
                        Text("${tx.receiptNumber} • ${tx.paymentMethod}", style = MaterialTheme.typography.bodySmall)
                    }
                    Text(formatPhp(tx.amountPhp), fontFamily = JetBrainsMonoFontFamily, fontWeight = FontWeight.Bold)
                }
            }
        }

        Text("Daily Work Activity Log", style = MaterialTheme.typography.titleMedium)
        activityLogs.take(10).forEach { log ->
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(modifier = Modifier.fillMaxWidth().padding(10.dp)) {
                    Text(log.action, style = MaterialTheme.typography.titleSmall)
                    Text(log.details, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

@Composable
private fun StaffApplicationsList(
    title: String,
    subtitle: String,
    applications: List<FinancingApplication>,
    onSelect: (FinancingApplication) -> Unit,
) {
    Column(
        modifier = Modifier
            .widthIn(max = 800.dp)
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(title, style = MaterialTheme.typography.headlineSmall)
        Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (applications.isEmpty()) {
            EmptyStateCard("No Applications Assigned", "Applications assigned to your queue will appear here.")
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items(applications, key = { it.id }) { app ->
                    Card(
                        modifier = Modifier.fillMaxWidth().clickable { onSelect(app) },
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(app.referenceNumber, fontFamily = JetBrainsMonoFontFamily, style = MaterialTheme.typography.labelLarge)
                                StatusBadge(app.status)
                            }
                            Text(app.applicantName, style = MaterialTheme.typography.titleMedium)
                            Text("${app.productName} • ${app.purchaseOption}", style = MaterialTheme.typography.bodySmall)
                            Text("Remarks: ${app.latestRemarks}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TasksTab(
    tasks: List<AgentTask>,
    onToggle: (AgentTask) -> Unit,
) {
    Column(
        modifier = Modifier
            .widthIn(max = 800.dp)
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text("Follow-up Tasks & Reminders", style = MaterialTheme.typography.headlineSmall)
        if (tasks.isEmpty()) {
            EmptyStateCard("No Tasks Yet", "Tap + to create a follow-up reminder or operational task.")
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(tasks, key = { it.id }) { task ->
                    Card(
                        modifier = Modifier.fillMaxWidth().clickable { onToggle(task) },
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Checkbox(checked = task.completed, onCheckedChange = { onToggle(task) })
                            Spacer(Modifier.width(8.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(task.title, style = MaterialTheme.typography.titleSmall)
                                Text("Ref: ${task.relatedRef} • Due: ${task.dueDateLabel}", style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StaffProfileTab(
    profile: UserProfile?,
    roleLabel: String,
    onSignOut: () -> Unit,
) {
    Column(
        modifier = Modifier
            .widthIn(max = 600.dp)
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
            Column(modifier = Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(profile?.fullName ?: roleLabel, style = MaterialTheme.typography.headlineSmall)
                Text(profile?.email.orEmpty(), style = MaterialTheme.typography.bodySmall)
                StatusBadge(roleLabel)
            }
        }
        OutlinedButton(
            onClick = onSignOut,
            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("staff_logout_button"),
        ) {
            Icon(Icons.Outlined.Logout, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text("Sign Out")
        }
    }
}

@Composable
private fun AddTaskDialog(
    role: String,
    onDismiss: () -> Unit,
    onCreate: (String, String, String) -> Unit,
) {
    var title by remember { mutableStateOf("") }
    var ref by remember { mutableStateOf("") }
    var due by remember { mutableStateOf("Tomorrow 10:00 AM") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("New $role Task") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Task Title") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = ref, onValueChange = { ref = it }, label = { Text("Application / Ref #") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = due, onValueChange = { due = it }, label = { Text("Due Date / Time") }, modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = {
            Button(onClick = { if (title.isNotBlank()) onCreate(title, ref, due) }) { Text("Create") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}

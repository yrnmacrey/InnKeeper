package com.example.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.AddBusiness
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.PointOfSale
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.Storefront
import androidx.compose.material.icons.outlined.TrendingUp
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.AuditSeverity
import com.example.data.Business
import com.example.data.BusinessType
import com.example.data.FinancialSummary
import com.example.data.OrderStatus
import com.example.data.PosOrder
import com.example.data.PurchaseRequest
import com.example.data.StaffRole
import com.example.ui.components.InnkeeperCard
import com.example.ui.components.InnkeeperEmptyState
import com.example.ui.components.InnkeeperMetricTile
import com.example.ui.components.InnkeeperSectionHeader
import com.example.ui.components.InnkeeperStatusBadge
import com.example.ui.components.StatusTone
import com.example.ui.theme.LocalInnkeeperColors
import com.example.viewmodel.OperationalAlert
import com.example.viewmodel.UiState
import java.util.Locale

@Composable
fun CommandDashboardScreen(
    businessesState: UiState<List<Business>>,
    activeBusiness: Business?,
    activeRole: StaffRole,
    summary: FinancialSummary,
    orders: List<PosOrder>,
    purchaseRequests: List<PurchaseRequest>,
    alerts: List<OperationalAlert>,
    currentUserId: String,
    isBusy: Boolean,
    onSelectBusiness: (String) -> Unit,
    onLoadStarterProperty: () -> Unit,
    onCreateBusiness: (String, BusinessType, String, Double, String, String, String) -> Unit,
    onDecidePurchase: (PurchaseRequest, Boolean) -> Unit,
    onNavigateToPos: () -> Unit,
    onNavigateToAi: () -> Unit,
    onNavigateToClosing: () -> Unit
) {
    var showCreateBusinessDialog by remember { mutableStateOf(false) }

    when (businessesState) {
        is UiState.Loading -> {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        }
        is UiState.Error -> {
            Box(modifier = Modifier.fillMaxSize().padding(20.dp), contentAlignment = Alignment.Center) {
                InnkeeperEmptyState(
                    icon = Icons.Outlined.WarningAmber,
                    title = "Could not load portfolio",
                    description = businessesState.message,
                    action = {
                        Button(
                            onClick = onLoadStarterProperty,
                            modifier = Modifier.testTag("retry_starter_button")
                        ) {
                            Text("Initialize Starter Property")
                        }
                    }
                )
            }
        }
        is UiState.Success -> {
            val portfolio = businessesState.data
            if (portfolio.isEmpty() || activeBusiness == null) {
                Box(modifier = Modifier.fillMaxSize().padding(20.dp), contentAlignment = Alignment.Center) {
                    InnkeeperEmptyState(
                        icon = Icons.Outlined.Storefront,
                        title = "Welcome to Innkeeper Command",
                        description = "Create your first hospitality property or load the Savanna Crest Lodge & Bistro starter portfolio with live rooms, menu, stock recipes, and audit trails.",
                        action = {
                            Column(
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Button(
                                    onClick = onLoadStarterProperty,
                                    enabled = !isBusy,
                                    modifier = Modifier.fillMaxWidth().testTag("load_starter_property_button")
                                ) {
                                    Text("Load Starter Property (Savanna Crest)")
                                }
                                OutlinedButton(
                                    onClick = { showCreateBusinessDialog = true },
                                    modifier = Modifier.fillMaxWidth().testTag("create_first_business_button")
                                ) {
                                    Text("Create Custom Property")
                                }
                            }
                        }
                    )
                }
            } else {
                val cur = activeBusiness.currencyCode
                val validOrders = remember(orders) { orders.filter { it.status != OrderStatus.REVERSED.name } }
                val employeeSales = remember(validOrders) {
                    validOrders.groupBy { it.waiterName.ifBlank { "Operator" } }
                        .mapValues { (_, list) -> list.sumOf { it.totalAmount } to list.size }
                        .entries.sortedByDescending { it.value.first }
                }
                val pendingApprovals = remember(purchaseRequests) {
                    purchaseRequests.filter { it.status == "REQUESTED" }
                }

                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    item {
                        InnkeeperSectionHeader(
                            title = "Portfolio & Property Scope",
                            subtitle = "Operating Day ${activeBusiness.operatingDay} • Role: ${activeRole.displayName}",
                            trailing = {
                                TextButton(
                                    onClick = { showCreateBusinessDialog = true },
                                    modifier = Modifier.testTag("add_property_button")
                                ) {
                                    Icon(Icons.Outlined.AddBusiness, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Add")
                                }
                            }
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(portfolio, key = { it.id }) { biz ->
                                val selected = biz.id == activeBusiness.id
                                FilterChip(
                                    selected = selected,
                                    onClick = { onSelectBusiness(biz.id) },
                                    label = { Text("${biz.name} (${biz.businessType})") },
                                    modifier = Modifier.testTag("portfolio_chip_${biz.id}")
                                )
                            }
                        }
                    }

                    // Quick Action Strip
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = onNavigateToPos,
                                modifier = Modifier.weight(1f).testTag("dash_quick_pos_button")
                            ) {
                                Icon(Icons.Outlined.PointOfSale, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Open POS", maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            if (activeRole.canCloseDay) {
                                OutlinedButton(
                                    onClick = onNavigateToClosing,
                                    modifier = Modifier.weight(1f).testTag("dash_quick_close_button")
                                ) {
                                    Icon(Icons.Outlined.ReceiptLong, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Close Day", maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                            OutlinedButton(
                                onClick = onNavigateToAi,
                                modifier = Modifier.weight(1f).testTag("dash_quick_ai_button")
                            ) {
                                Icon(Icons.Outlined.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("AI Brief", maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }

                    // KPI Grid (if financial role) or Waiter Summary
                    if (activeRole.canViewCommandDashboard || activeRole.canViewFinance) {
                        item {
                            InnkeeperSectionHeader(
                                title = "Financial & Stock Indicators",
                                subtitle = "Purchases separated from COGS = Opening + Purchases - Closing"
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    InnkeeperMetricTile(
                                        label = "Revenue",
                                        value = "$cur ${fmt(summary.revenue)}",
                                        subtitle = "${validOrders.size} active orders",
                                        icon = Icons.Outlined.TrendingUp,
                                        tone = StatusTone.SUCCESS,
                                        modifier = Modifier.weight(1f)
                                    )
                                    InnkeeperMetricTile(
                                        label = "COGS (Consumed)",
                                        value = "$cur ${fmt(summary.cogs)}",
                                        subtitle = "Purchases: $cur ${fmt(summary.stockPurchases)}",
                                        icon = Icons.Outlined.Inventory2,
                                        tone = StatusTone.INFO,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    InnkeeperMetricTile(
                                        label = "Gross Profit",
                                        value = "$cur ${fmt(summary.grossProfit)}",
                                        subtitle = "Revenue - COGS",
                                        icon = Icons.Outlined.AccountBalanceWallet,
                                        tone = if (summary.grossProfit >= 0) StatusTone.GOLD else StatusTone.ALERT,
                                        modifier = Modifier.weight(1f)
                                    )
                                    InnkeeperMetricTile(
                                        label = "Net Profit",
                                        value = "$cur ${fmt(summary.netProfit)}",
                                        subtitle = "OpEx: $cur ${fmt(summary.operatingExpenses)}",
                                        icon = Icons.Outlined.AccountBalanceWallet,
                                        tone = if (summary.netProfit >= 0) StatusTone.SUCCESS else StatusTone.ALERT,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    InnkeeperMetricTile(
                                        label = "Cash Flow",
                                        value = "$cur ${fmt(summary.cashFlow)}",
                                        subtitle = "In ${fmt(summary.moneyReceived)} • Out ${fmt(summary.moneyPaid)}",
                                        icon = Icons.Outlined.ReceiptLong,
                                        tone = if (summary.cashFlow >= 0) StatusTone.SUCCESS else StatusTone.WARNING,
                                        modifier = Modifier.weight(1f)
                                    )
                                    InnkeeperMetricTile(
                                        label = "Stock Valuation",
                                        value = "$cur ${fmt(summary.closingInventoryValue)}",
                                        subtitle = "Wastage: $cur ${fmt(summary.wastageValue)}",
                                        icon = Icons.Outlined.Inventory2,
                                        tone = StatusTone.INFO,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }

                        // Revenue vs COGS / Purchases / OpEx Canvas Chart
                        item {
                            FinancialComparisonChart(
                                currency = cur,
                                summary = summary
                            )
                        }
                    }

                    // Operational Alerts & Anomalies
                    if (alerts.isNotEmpty()) {
                        item {
                            InnkeeperSectionHeader(
                                title = "Operational & Anomaly Alerts",
                                subtitle = "${alerts.size} active items requiring attention"
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                alerts.take(5).forEach { alert ->
                                    val tone = when (alert.severity) {
                                        AuditSeverity.CRITICAL -> StatusTone.ALERT
                                        AuditSeverity.WARNING -> StatusTone.WARNING
                                        AuditSeverity.INFO -> StatusTone.INFO
                                    }
                                    InnkeeperCard(modifier = Modifier.fillMaxWidth()) {
                                        Row(
                                            modifier = Modifier.padding(12.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Icon(
                                                imageVector = Icons.Outlined.NotificationsActive,
                                                contentDescription = alert.title,
                                                tint = when (tone) {
                                                    StatusTone.ALERT -> LocalInnkeeperColors.current.alert
                                                    StatusTone.WARNING -> LocalInnkeeperColors.current.warning
                                                    else -> MaterialTheme.colorScheme.primary
                                                },
                                                modifier = Modifier.size(22.dp)
                                            )
                                            Spacer(Modifier.width(10.dp))
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(alert.title, style = MaterialTheme.typography.titleSmall)
                                                Text(
                                                    alert.detail,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                            InnkeeperStatusBadge(label = alert.severity.displayName, tone = tone)
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Pending Purchase Approvals (Separation of duties enforced!)
                    if (pendingApprovals.isNotEmpty() && activeRole.canApprovePurchase) {
                        item {
                            InnkeeperSectionHeader(
                                title = "Pending Purchase Approvals",
                                subtitle = "Separation of duties: requester cannot approve their own request"
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                pendingApprovals.forEach { pr ->
                                    val isOwnRequest = pr.requestedByUid == currentUserId
                                    InnkeeperCard(modifier = Modifier.fillMaxWidth(), highlighted = true) {
                                        Column(modifier = Modifier.padding(14.dp)) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(pr.itemName, style = MaterialTheme.typography.titleSmall)
                                                InnkeeperStatusBadge(
                                                    label = "${pr.requestedQty} units @ $cur ${fmt(pr.estimatedUnitCost)}",
                                                    tone = StatusTone.GOLD
                                                )
                                            }
                                            Spacer(Modifier.height(4.dp))
                                            Text(
                                                "Requested by ${pr.requestedByName} • ${pr.storageLocation} • Supplier: ${pr.supplierName}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                            Spacer(Modifier.height(10.dp))
                                            if (isOwnRequest) {
                                                InnkeeperStatusBadge(
                                                    label = "Requires a different approver (Separation of duties)",
                                                    tone = StatusTone.WARNING,
                                                    icon = Icons.Outlined.WarningAmber
                                                )
                                            } else {
                                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                    Button(
                                                        onClick = { onDecidePurchase(pr, true) },
                                                        modifier = Modifier.weight(1f).testTag("dash_approve_pr_${pr.id}")
                                                    ) {
                                                        Icon(Icons.Outlined.CheckCircle, null, modifier = Modifier.size(16.dp))
                                                        Spacer(Modifier.width(4.dp))
                                                        Text("Approve")
                                                    }
                                                    OutlinedButton(
                                                        onClick = { onDecidePurchase(pr, false) },
                                                        modifier = Modifier.weight(1f).testTag("dash_reject_pr_${pr.id}"),
                                                        colors = ButtonDefaults.outlinedButtonColors(
                                                            contentColor = MaterialTheme.colorScheme.error
                                                        )
                                                    ) {
                                                        Icon(Icons.Outlined.Close, null, modifier = Modifier.size(16.dp))
                                                        Spacer(Modifier.width(4.dp))
                                                        Text("Reject")
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Sales per Employee Accountability
                    item {
                        InnkeeperCard(modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                InnkeeperSectionHeader(
                                    title = "Sales by Employee",
                                    subtitle = "Attributed to active role at order creation"
                                )
                                Spacer(modifier = Modifier.height(10.dp))
                                if (employeeSales.isEmpty()) {
                                    Text(
                                        "No orders recorded yet for ${activeBusiness.name}.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                } else {
                                    employeeSales.forEachIndexed { idx, (staffName, pair) ->
                                        if (idx > 0) HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column {
                                                Text(staffName, style = MaterialTheme.typography.titleSmall)
                                                Text(
                                                    "${pair.second} order(s)",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                            Text(
                                                "$cur ${fmt(pair.first)}",
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.primary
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
    }

    if (showCreateBusinessDialog) {
        CreateBusinessDialog(
            onDismiss = { showCreateBusinessDialog = false },
            onCreate = { name, type, cur, tax, branch, phone, addr ->
                showCreateBusinessDialog = false
                onCreateBusiness(name, type, cur, tax, branch, phone, addr)
            }
        )
    }
}

@Composable
private fun FinancialComparisonChart(
    currency: String,
    summary: FinancialSummary
) {
    val ext = LocalInnkeeperColors.current
    val bars = listOf(
        Triple("Revenue", summary.revenue, ext.success),
        Triple("Purchases", summary.stockPurchases, ext.champagneGold),
        Triple("COGS", summary.cogs, MaterialTheme.colorScheme.primary),
        Triple("OpEx", summary.operatingExpenses, ext.warning),
        Triple("Net", summary.netProfit.coerceAtLeast(0.0), ext.success)
    )
    val maxVal = (bars.maxOfOrNull { it.second } ?: 1.0).coerceAtLeast(1.0)

    InnkeeperCard(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = "Revenue vs Purchases, COGS & Expenses ($currency)",
                style = MaterialTheme.typography.titleMedium
            )
            Spacer(modifier = Modifier.height(14.dp))
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(140.dp)
            ) {
                val count = bars.size
                val slotWidth = size.width / count
                val barWidth = slotWidth * 0.52f
                val maxH = size.height * 0.9f
                bars.forEachIndexed { idx, (_, value, color) ->
                    val ratio = (value / maxVal).toFloat().coerceIn(0f, 1f)
                    val barH = (maxH * ratio).coerceAtLeast(if (value > 0) 6f else 2f)
                    val x = idx * slotWidth + (slotWidth - barWidth) / 2f
                    val y = size.height - barH
                    drawRoundRect(
                        color = color,
                        topLeft = Offset(x, y),
                        size = Size(barWidth, barH),
                        cornerRadius = CornerRadius(8.dp.toPx(), 8.dp.toPx())
                    )
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            Row(modifier = Modifier.fillMaxWidth()) {
                bars.forEach { (label, value, _) ->
                    Column(
                        modifier = Modifier.weight(1f),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(label, style = MaterialTheme.typography.labelSmall, maxLines = 1)
                        Text(
                            fmtCompact(value),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun CreateBusinessDialog(
    onDismiss: () -> Unit,
    onCreate: (String, BusinessType, String, Double, String, String, String) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var selectedType by remember { mutableStateOf(BusinessType.HOTEL) }
    var currency by remember { mutableStateOf("KES") }
    var tax by remember { mutableStateOf("16") }
    var branch by remember { mutableStateOf("Main Branch") }
    var phone by remember { mutableStateOf("+254 700 000 100") }
    var address by remember { mutableStateOf("Nairobi") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Create Hospitality Property") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Property Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("new_business_name_input")
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(BusinessType.entries) { type ->
                        FilterChip(
                            selected = type == selectedType,
                            onClick = { selectedType = type },
                            label = { Text(type.displayName) }
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = currency,
                        onValueChange = { currency = it.uppercase().take(4) },
                        label = { Text("Currency") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = tax,
                        onValueChange = { tax = it },
                        label = { Text("Tax %") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f)
                    )
                }
                OutlinedTextField(
                    value = branch,
                    onValueChange = { branch = it },
                    label = { Text("Primary Branch") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = phone,
                    onValueChange = { phone = it },
                    label = { Text("Receipt Phone") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = address,
                    onValueChange = { address = it },
                    label = { Text("Address") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (name.isNotBlank()) {
                        onCreate(
                            name.trim(),
                            selectedType,
                            currency.ifBlank { "KES" },
                            tax.toDoubleOrNull() ?: 16.0,
                            branch.ifBlank { "Main Branch" },
                            phone.trim(),
                            address.trim()
                        )
                    }
                },
                enabled = name.isNotBlank(),
                modifier = Modifier.testTag("confirm_create_business_button")
            ) {
                Text("Create Property")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

private fun fmt(v: Double): String = String.format(Locale.US, "%,.0f", v)

private fun fmtCompact(v: Double): String = when {
    v >= 1_000_000 -> String.format(Locale.US, "%.1fM", v / 1_000_000.0)
    v >= 1_000 -> String.format(Locale.US, "%.1fk", v / 1_000.0)
    else -> String.format(Locale.US, "%.0f", v)
}

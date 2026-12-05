package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.LocalShipping
import androidx.compose.material.icons.outlined.ShoppingCartCheckout
import androidx.compose.material.icons.outlined.SwapVert
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SecondaryTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.Business
import com.example.data.InventoryItem
import com.example.data.MovementType
import com.example.data.PurchaseRequest
import com.example.data.PurchaseStatus
import com.example.data.StaffRole
import com.example.data.StockMovement
import com.example.data.Supplier
import com.example.ui.components.InnkeeperCard
import com.example.ui.components.InnkeeperEmptyState
import com.example.ui.components.InnkeeperSectionHeader
import com.example.ui.components.InnkeeperStatusBadge
import com.example.ui.components.StatusTone
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InventoryAndProcurementScreen(
    business: Business?,
    activeRole: StaffRole,
    inventoryItems: List<InventoryItem>,
    stockMovements: List<StockMovement>,
    suppliers: List<Supplier>,
    purchaseRequests: List<PurchaseRequest>,
    currentUserId: String,
    onAddInventoryItem: (String, String, String, String, Double, Double, Double, Double, Double, String) -> Unit,
    onAdjustInventory: (InventoryItem, MovementType, Double, String) -> Unit,
    onRequestPurchase: (Supplier?, InventoryItem?, String, String, Double, Double, Double) -> Unit,
    onDecidePurchase: (PurchaseRequest, Boolean) -> Unit,
    onReceivePurchase: (PurchaseRequest, Double, Double, String, String, String) -> Unit,
    onAddSupplier: (String, String, String) -> Unit
) {
    if (business == null) {
        InnkeeperEmptyState(
            icon = Icons.Outlined.Inventory2,
            title = "No Active Property",
            description = "Select or load a property to manage stock locations, BOM deductions, and suppliers.",
            modifier = Modifier.padding(20.dp)
        )
        return
    }

    val cur = business.currencyCode
    var selectedTab by remember { mutableIntStateOf(0) }
    var showAddSkuDialog by remember { mutableStateOf(false) }
    var movementTargetItem by remember { mutableStateOf<InventoryItem?>(null) }
    var prTargetItem by remember { mutableStateOf<InventoryItem?>(null) }
    var showPrDialog by remember { mutableStateOf(false) }
    var receiveTargetPr by remember { mutableStateOf<PurchaseRequest?>(null) }
    var showAddSupplierDialog by remember { mutableStateOf(false) }

    val lowStockItems = remember(inventoryItems) { inventoryItems.filter { it.isLowStock } }

    Column(modifier = Modifier.fillMaxSize()) {
        SecondaryTabRow(selectedTabIndex = selectedTab) {
            Tab(
                selected = selectedTab == 0,
                onClick = { selectedTab = 0 },
                text = { Text("Stock & Ledger", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                modifier = Modifier.testTag("inv_tab_stock")
            )
            Tab(
                selected = selectedTab == 1,
                onClick = { selectedTab = 1 },
                text = { Text("Alerts (${lowStockItems.size})", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                modifier = Modifier.testTag("inv_tab_alerts")
            )
            Tab(
                selected = selectedTab == 2,
                onClick = { selectedTab = 2 },
                text = { Text("Purchasing", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                modifier = Modifier.testTag("inv_tab_purchasing")
            )
        }

        when (selectedTab) {
            0 -> StockLocationsTab(
                cur = cur,
                activeRole = activeRole,
                inventoryItems = inventoryItems,
                stockMovements = stockMovements,
                onOpenAddSku = { showAddSkuDialog = true },
                onOpenMovement = { movementTargetItem = it }
            )
            1 -> LowStockAlertsTab(
                cur = cur,
                activeRole = activeRole,
                lowStockItems = lowStockItems,
                onRequestReorder = { item ->
                    prTargetItem = item
                    showPrDialog = true
                }
            )
            else -> PurchasingAndSuppliersTab(
                cur = cur,
                activeRole = activeRole,
                suppliers = suppliers,
                purchaseRequests = purchaseRequests,
                currentUserId = currentUserId,
                onOpenNewPr = {
                    prTargetItem = null
                    showPrDialog = true
                },
                onOpenAddSupplier = { showAddSupplierDialog = true },
                onDecidePurchase = onDecidePurchase,
                onOpenReceive = { receiveTargetPr = it }
            )
        }
    }

    if (showAddSkuDialog) {
        AddInventoryItemDialog(
            currency = cur,
            onDismiss = { showAddSkuDialog = false },
            onCreate = { n, dept, loc, u, open, min, max, use, cost, exp ->
                showAddSkuDialog = false
                onAddInventoryItem(n, dept, loc, u, open, min, max, use, cost, exp)
            }
        )
    }

    movementTargetItem?.let { item ->
        StockMovementDialog(
            item = item,
            onDismiss = { movementTargetItem = null },
            onSubmit = { type, qty, reason ->
                movementTargetItem = null
                onAdjustInventory(item, type, qty, reason)
            }
        )
    }

    if (showPrDialog) {
        PurchaseRequestDialog(
            suppliers = suppliers,
            prefilledItem = prTargetItem,
            currency = cur,
            onDismiss = { showPrDialog = false },
            onSubmit = { sup, item, name, loc, qty, est, limit ->
                showPrDialog = false
                onRequestPurchase(sup, item, name, loc, qty, est, limit)
            }
        )
    }

    receiveTargetPr?.let { pr ->
        ReceivePurchaseDialog(
            pr = pr,
            currency = cur,
            onDismiss = { receiveTargetPr = null },
            onReceive = { qty, cost, inv, batch, exp ->
                receiveTargetPr = null
                onReceivePurchase(pr, qty, cost, inv, batch, exp)
            }
        )
    }

    if (showAddSupplierDialog) {
        AddSupplierDialog(
            onDismiss = { showAddSupplierDialog = false },
            onAdd = { name, phone, terms ->
                showAddSupplierDialog = false
                onAddSupplier(name, phone, terms)
            }
        )
    }
}

@Composable
private fun StockLocationsTab(
    cur: String,
    activeRole: StaffRole,
    inventoryItems: List<InventoryItem>,
    stockMovements: List<StockMovement>,
    onOpenAddSku: () -> Unit,
    onOpenMovement: (InventoryItem) -> Unit
) {
    val locations = remember(inventoryItems) { inventoryItems.map { it.storageLocation }.distinct().sorted() }
    var selectedLoc by remember { mutableStateOf<String?>(null) }
    val filtered = remember(inventoryItems, selectedLoc) {
        if (selectedLoc == null) inventoryItems else inventoryItems.filter { it.storageLocation == selectedLoc }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            InnkeeperSectionHeader(
                title = "Location-Scoped Stock Control",
                subtitle = "One storage location's surplus never hides another's shortage",
                trailing = {
                    if (activeRole.canManageInventory) {
                        Button(
                            onClick = onOpenAddSku,
                            modifier = Modifier.testTag("add_inventory_sku_button")
                        ) {
                            Icon(Icons.Outlined.Add, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("SKU")
                        }
                    }
                }
            )
            if (locations.isNotEmpty()) {
                Spacer(Modifier.height(8.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    item {
                        FilterChip(
                            selected = selectedLoc == null,
                            onClick = { selectedLoc = null },
                            label = { Text("All (${inventoryItems.size})") }
                        )
                    }
                    items(locations) { loc ->
                        FilterChip(
                            selected = selectedLoc == loc,
                            onClick = { selectedLoc = loc },
                            label = { Text(loc) }
                        )
                    }
                }
            }
        }

        if (filtered.isEmpty()) {
            item {
                InnkeeperEmptyState(
                    icon = Icons.Outlined.Inventory2,
                    title = "No Stock SKUs Yet",
                    description = "Add inventory items per storage location to track opening stock, BOM consumption, wastage, and variance."
                )
            }
        } else {
            items(filtered, key = { it.id }) { item ->
                val tone = when {
                    item.currentStock <= item.minimumLevel * 0.5 -> StatusTone.ALERT
                    item.isLowStock -> StatusTone.WARNING
                    else -> StatusTone.SUCCESS
                }
                InnkeeperCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(item.name, style = MaterialTheme.typography.titleSmall)
                                Text(
                                    "${item.department} • ${item.storageLocation}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            InnkeeperStatusBadge(
                                label = "${fmtInv(item.currentStock)} ${item.unit}",
                                tone = tone
                            )
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(
                                "Min: ${fmtInv(item.minimumLevel)} • Value: $cur ${fmtInv(item.currentStock * item.unitCost)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (item.expiryDate.isNotBlank()) {
                                Text("Exp: ${item.expiryDate}", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                        if (activeRole.canManageInventory) {
                            OutlinedButton(
                                onClick = { onOpenMovement(item) },
                                modifier = Modifier.fillMaxWidth().testTag("stock_movement_btn_${item.id}")
                            ) {
                                Icon(Icons.Outlined.SwapVert, null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Count / Wastage / Transfer")
                            }
                        }
                    }
                }
            }
        }

        if (stockMovements.isNotEmpty()) {
            item {
                Spacer(Modifier.height(6.dp))
                InnkeeperSectionHeader(
                    title = "Recent Stock Movements Ledger",
                    subtitle = "Movement-based traceability (last 15 entries)"
                )
            }
            items(stockMovements.take(15), key = { it.id }) { mov ->
                InnkeeperCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("${mov.itemName} (${mov.movementType})", style = MaterialTheme.typography.titleSmall)
                            Text(
                                "${mov.storageLocation} • ${mov.actorName} (${mov.activeRole}) • ${mov.reason}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(
                            text = "${if (mov.quantityDelta >= 0) "+" else ""}${fmtInv(mov.quantityDelta)}",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = if (mov.quantityDelta >= 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LowStockAlertsTab(
    cur: String,
    activeRole: StaffRole,
    lowStockItems: List<InventoryItem>,
    onRequestReorder: (InventoryItem) -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            InnkeeperSectionHeader(
                title = "Low-Stock & Replenishment Forecast",
                subtitle = "Estimated days until stockout with 1-tap purchase request"
            )
        }
        if (lowStockItems.isEmpty()) {
            item {
                InnkeeperEmptyState(
                    icon = Icons.Outlined.CheckCircle,
                    title = "All Storage Locations Healthy",
                    description = "No stock items are currently at or below their minimum reorder level."
                )
            }
        } else {
            items(lowStockItems, key = { it.id }) { item ->
                val isCritical = item.currentStock <= item.minimumLevel * 0.5
                InnkeeperCard(modifier = Modifier.fillMaxWidth(), highlighted = isCritical) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(item.name, style = MaterialTheme.typography.titleSmall)
                            InnkeeperStatusBadge(
                                label = if (isCritical) "Critical" else "Low Stock",
                                tone = if (isCritical) StatusTone.ALERT else StatusTone.WARNING,
                                icon = Icons.Outlined.WarningAmber
                            )
                        }
                        Text(
                            "Location: ${item.storageLocation} • Available: ${fmtInv(item.currentStock)} / Min ${fmtInv(item.minimumLevel)} ${item.unit}",
                            style = MaterialTheme.typography.bodySmall
                        )
                        Text(
                            "Est. ${String.format(Locale.US, "%.1f", item.estimatedDaysUntilStockout)} days until stockout (Lead: ${item.supplierLeadDays}d) • Suggested order: ${fmtInv(item.suggestedReorderQty)} ${item.unit} (~$cur ${fmtInv(item.suggestedReorderQty * item.unitCost)})",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (activeRole.canRequestPurchase) {
                            Button(
                                onClick = { onRequestReorder(item) },
                                modifier = Modifier.fillMaxWidth().testTag("reorder_alert_${item.id}")
                            ) {
                                Icon(Icons.Outlined.ShoppingCartCheckout, null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Request Reorder (${fmtInv(item.suggestedReorderQty)} ${item.unit})")
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PurchasingAndSuppliersTab(
    cur: String,
    activeRole: StaffRole,
    suppliers: List<Supplier>,
    purchaseRequests: List<PurchaseRequest>,
    currentUserId: String,
    onOpenNewPr: () -> Unit,
    onOpenAddSupplier: () -> Unit,
    onDecidePurchase: (PurchaseRequest, Boolean) -> Unit,
    onOpenReceive: (PurchaseRequest) -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            InnkeeperSectionHeader(
                title = "Procurement Workflow",
                subtitle = "Request -> Approve/Reject -> Receive Actual Qty",
                trailing = {
                    if (activeRole.canRequestPurchase) {
                        Button(
                            onClick = onOpenNewPr,
                            modifier = Modifier.testTag("new_purchase_request_button")
                        ) { Text("+ Request") }
                    }
                }
            )
        }

        if (purchaseRequests.isEmpty()) {
            item {
                InnkeeperEmptyState(
                    icon = Icons.Outlined.LocalShipping,
                    title = "No Purchase Requests",
                    description = "Submit a purchase request from here or directly from a Low-Stock Alert."
                )
            }
        } else {
            items(purchaseRequests, key = { it.id }) { pr ->
                val status = PurchaseStatus.fromRaw(pr.status)
                val tone = when (status) {
                    PurchaseStatus.RECEIVED -> StatusTone.SUCCESS
                    PurchaseStatus.APPROVED -> StatusTone.INFO
                    PurchaseStatus.REJECTED -> StatusTone.ALERT
                    PurchaseStatus.REQUESTED -> StatusTone.WARNING
                }
                val isOwnPr = pr.requestedByUid == currentUserId
                InnkeeperCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(pr.itemName, style = MaterialTheme.typography.titleSmall)
                            InnkeeperStatusBadge(label = status.displayName, tone = tone)
                        }
                        Text(
                            "Supplier: ${pr.supplierName} • Location: ${pr.storageLocation}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            "Requested: ${fmtInv(pr.requestedQty)} @ $cur ${fmtInv(pr.estimatedUnitCost)} by ${pr.requestedByName}",
                            style = MaterialTheme.typography.labelSmall
                        )
                        if (pr.budgetLimit > 0.0 && (pr.requestedQty * pr.estimatedUnitCost) > pr.budgetLimit) {
                            InnkeeperStatusBadge(
                                label = "Above Budget ($cur ${fmtInv(pr.budgetLimit)})",
                                tone = StatusTone.ALERT,
                                icon = Icons.Outlined.WarningAmber
                            )
                        }
                        if (status == PurchaseStatus.RECEIVED) {
                            Text(
                                "Received: ${fmtInv(pr.receivedQty)} @ $cur ${fmtInv(pr.actualUnitCost)} • Inv: ${pr.invoiceNumber} • Batch: ${pr.batchNumber}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }

                        if (status == PurchaseStatus.REQUESTED && activeRole.canApprovePurchase) {
                            if (isOwnPr) {
                                InnkeeperStatusBadge(
                                    label = "Separation of duties: another approver required",
                                    tone = StatusTone.WARNING
                                )
                            } else {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Button(
                                        onClick = { onDecidePurchase(pr, true) },
                                        modifier = Modifier.weight(1f).testTag("pr_approve_${pr.id}")
                                    ) {
                                        Icon(Icons.Outlined.CheckCircle, null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Approve")
                                    }
                                    OutlinedButton(
                                        onClick = { onDecidePurchase(pr, false) },
                                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                                        modifier = Modifier.weight(1f).testTag("pr_reject_${pr.id}")
                                    ) {
                                        Icon(Icons.Outlined.Close, null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Reject")
                                    }
                                }
                            }
                        }

                        if (status == PurchaseStatus.APPROVED && activeRole.canManageInventory) {
                            Button(
                                onClick = { onOpenReceive(pr) },
                                modifier = Modifier.fillMaxWidth().testTag("pr_receive_${pr.id}")
                            ) {
                                Text("Receive Goods & Confirm Actual Qty")
                            }
                        }
                    }
                }
            }
        }

        item {
            Spacer(Modifier.height(8.dp))
            InnkeeperSectionHeader(
                title = "Supplier Directory",
                subtitle = "${suppliers.size} registered vendors",
                trailing = {
                    if (activeRole.canManageInventory || activeRole.canApprovePurchase) {
                        TextButton(
                            onClick = onOpenAddSupplier,
                            modifier = Modifier.testTag("add_supplier_button")
                        ) { Text("+ Supplier") }
                    }
                }
            )
        }
        items(suppliers, key = { it.id }) { sup ->
            InnkeeperCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(sup.name, style = MaterialTheme.typography.titleSmall)
                        Text(
                            "${sup.contactPhone} • Terms: ${sup.paymentTerms}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (sup.priceIncreaseFlagged) {
                        InnkeeperStatusBadge(label = "Price Alert", tone = StatusTone.WARNING)
                    }
                }
            }
        }
    }
}

@Composable
private fun AddSupplierDialog(
    onDismiss: () -> Unit,
    onAdd: (String, String, String) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var terms by remember { mutableStateOf("Net 14") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add Supplier") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Supplier Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text("Contact Phone") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = terms, onValueChange = { terms = it }, label = { Text("Payment Terms") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = {
            Button(onClick = { if (name.isNotBlank()) onAdd(name.trim(), phone.trim(), terms.trim()) }, enabled = name.isNotBlank()) {
                Text("Save Supplier")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

private fun fmtInv(v: Double): String = String.format(Locale.US, "%,.1f", v).removeSuffix(".0")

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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.CloudSync
import androidx.compose.material.icons.outlined.LocalBar
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.outlined.Print
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material.icons.outlined.Restaurant
import androidx.compose.material.icons.outlined.ShoppingBag
import androidx.compose.material.icons.outlined.Undo
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SecondaryTabRow
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.Business
import com.example.data.InventoryItem
import com.example.data.MenuItem
import com.example.data.OfflinePosQueueEntity
import com.example.data.OrderLineItem
import com.example.data.OrderStatus
import com.example.data.PaymentMethod
import com.example.data.PaymentRecord
import com.example.data.PosOrder
import com.example.data.PrepStation
import com.example.data.PrepTicketStatus
import com.example.data.PrinterRoutingSettings
import com.example.data.RoomStatus
import com.example.data.RoomUnit
import com.example.data.StaffRole
import com.example.services.BluetoothPrinterManager
import com.example.ui.components.InnkeeperCard
import com.example.ui.components.InnkeeperEmptyState
import com.example.ui.components.InnkeeperSectionHeader
import com.example.ui.components.InnkeeperStatusBadge
import com.example.ui.components.StatusTone

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PosAndOrdersScreen(
    business: Business?,
    activeRole: StaffRole,
    menuItems: List<MenuItem>,
    inventoryItems: List<InventoryItem>,
    orders: List<PosOrder>,
    payments: List<PaymentRecord>,
    rooms: List<RoomUnit>,
    offlineMode: Boolean,
    offlineQueue: List<OfflinePosQueueEntity>,
    printerManager: BluetoothPrinterManager,
    printerRouting: PrinterRoutingSettings,
    onToggleOfflineMode: (Boolean) -> Unit,
    onSyncOfflineQueue: () -> Unit,
    onClearSyncedOfflineQueue: () -> Unit,
    onCreateMenuItem: (String, String, PrepStation, Double, Double, String?, Double) -> Unit,
    onSubmitOrder: (String, String, List<OrderLineItem>, Double, String) -> Unit,
    onUpdatePrepStatus: (PosOrder, PrepStation, PrepTicketStatus) -> Unit,
    onRecordPayment: (PosOrder, PaymentMethod, Double, String, Boolean) -> Unit,
    onReverseOrder: (PosOrder, String) -> Unit,
    onReprintReceipt: (PosOrder, (String) -> Unit) -> Unit,
    onPrintToStation: (String, String) -> Unit
) {
    if (business == null) {
        InnkeeperEmptyState(
            icon = Icons.Outlined.ShoppingBag,
            title = "No Active Property",
            description = "Select or load a property from the Dashboard to operate the POS.",
            modifier = Modifier.padding(20.dp)
        )
        return
    }

    val cur = business.currencyCode
    val defaultTab = when {
        (activeRole == StaffRole.KITCHEN_STAFF || activeRole == StaffRole.BAR_ATTENDANT) && !activeRole.canTakeOrders -> 1
        activeRole == StaffRole.CASHIER -> 2
        else -> 0
    }
    var selectedTab by remember(activeRole) { mutableIntStateOf(defaultTab) }
    var showAddMenuDialog by remember { mutableStateOf(false) }
    var paymentTargetOrder by remember { mutableStateOf<PosOrder?>(null) }
    var reverseTargetOrder by remember { mutableStateOf<PosOrder?>(null) }
    var receiptPreview by remember { mutableStateOf<Pair<String, Pair<String, String>>?>(null) } // title to (station to text)

    val pendingOffline = remember(offlineQueue) { offlineQueue.count { it.syncStatus == "PENDING" } }
    val conflictOffline = remember(offlineQueue) { offlineQueue.count { it.syncStatus == "CONFLICT" } }

    Column(modifier = Modifier.fillMaxSize()) {
        // Offline Resilience Strip
        InnkeeperCard(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            highlighted = offlineMode || pendingOffline > 0 || conflictOffline > 0
        ) {
            Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = if (offlineMode) Icons.Outlined.CloudOff else Icons.Outlined.CloudSync,
                            contentDescription = "Offline POS Mode",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Column {
                            Text(
                                text = if (offlineMode) "Offline Queue Active" else "Live Sync Active",
                                style = MaterialTheme.typography.titleSmall
                            )
                            Text(
                                text = "Pending: $pendingOffline • Conflicts: $conflictOffline",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (pendingOffline > 0) {
                            TextButton(
                                onClick = onSyncOfflineQueue,
                                modifier = Modifier.testTag("pos_sync_offline_button")
                            ) { Text("Sync") }
                        }
                        if (offlineQueue.any { it.syncStatus == "SYNCED" }) {
                            TextButton(onClick = onClearSyncedOfflineQueue) { Text("Clear") }
                        }
                        Switch(
                            checked = offlineMode,
                            onCheckedChange = onToggleOfflineMode,
                            modifier = Modifier.testTag("pos_offline_mode_switch")
                        )
                    }
                }
            }
        }

        SecondaryTabRow(selectedTabIndex = selectedTab) {
            Tab(
                selected = selectedTab == 0,
                onClick = { selectedTab = 0 },
                text = { Text("Order Entry", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                modifier = Modifier.testTag("pos_tab_entry")
            )
            Tab(
                selected = selectedTab == 1,
                onClick = { selectedTab = 1 },
                text = { Text("Kitchen & Bar", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                modifier = Modifier.testTag("pos_tab_prep")
            )
            Tab(
                selected = selectedTab == 2,
                onClick = { selectedTab = 2 },
                text = { Text("Orders & Pay", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                modifier = Modifier.testTag("pos_tab_orders")
            )
        }

        when (selectedTab) {
            0 -> OrderEntryTab(
                business = business,
                activeRole = activeRole,
                menuItems = menuItems,
                rooms = rooms,
                onOpenAddMenu = { showAddMenuDialog = true },
                onSubmitOrder = onSubmitOrder
            )
            1 -> PrepTicketsTab(
                business = business,
                activeRole = activeRole,
                orders = orders,
                printerManager = printerManager,
                paperWidthMm = printerRouting.paperWidthMm,
                onUpdatePrepStatus = onUpdatePrepStatus,
                onPreviewPrepTicket = { station, ticketText ->
                    receiptPreview = "${station.displayName} Prep Ticket" to (station.name to ticketText)
                }
            )
            else -> OrdersSettlementTab(
                business = business,
                activeRole = activeRole,
                orders = orders,
                payments = payments,
                offlineQueue = offlineQueue,
                onOpenPayDialog = { paymentTargetOrder = it },
                onOpenReverseDialog = { reverseTargetOrder = it },
                onReprint = { order ->
                    onReprintReceipt(order) { formatted ->
                        receiptPreview = "Receipt ${order.receiptNumber} (DUPLICATE)" to ("CASHIER" to formatted)
                    }
                }
            )
        }
    }

    if (showAddMenuDialog) {
        AddMenuItemDialog(
            inventoryItems = inventoryItems,
            currency = cur,
            onDismiss = { showAddMenuDialog = false },
            onAdd = { name, cat, station, price, cost, invId, qty ->
                showAddMenuDialog = false
                onCreateMenuItem(name, cat, station, price, cost, invId, qty)
            }
        )
    }

    paymentTargetOrder?.let { target ->
        SplitPaymentDialog(
            order = target,
            currency = cur,
            occupiedRooms = rooms.filter { it.status == RoomStatus.OCCUPIED.name },
            onDismiss = { paymentTargetOrder = null },
            onSubmitPayment = { method, amt, ref, verified ->
                paymentTargetOrder = null
                onRecordPayment(target, method, amt, ref, verified)
            }
        )
    }

    reverseTargetOrder?.let { target ->
        ReverseOrderDialog(
            order = target,
            onDismiss = { reverseTargetOrder = null },
            onConfirmReverse = { reason ->
                reverseTargetOrder = null
                onReverseOrder(target, reason)
            }
        )
    }

    receiptPreview?.let { (title, payload) ->
        ReceiptPreviewDialog(
            title = title,
            formattedText = payload.second,
            onDismiss = { receiptPreview = null },
            onSendToBluetooth = {
                onPrintToStation(payload.first, payload.second)
            }
        )
    }
}

@Composable
private fun OrderEntryTab(
    business: Business,
    activeRole: StaffRole,
    menuItems: List<MenuItem>,
    rooms: List<RoomUnit>,
    onOpenAddMenu: () -> Unit,
    onSubmitOrder: (String, String, List<OrderLineItem>, Double, String) -> Unit
) {
    if (!activeRole.canTakeOrders) {
        InnkeeperEmptyState(
            icon = Icons.Outlined.Restaurant,
            title = "Role Restricted (${activeRole.displayName})",
            description = "Switch to Waiter, Cashier, Receptionist, or Manager role to enter new POS orders.",
            modifier = Modifier.padding(20.dp)
        )
        return
    }

    val cur = business.currencyCode
    val cartQty = remember { mutableStateMapOf<String, Long>() }
    var stationFilter by remember { mutableStateOf<PrepStation?>(null) }
    var selectedTable by remember { mutableStateOf("Table 1") }
    var selectedRoomId by remember { mutableStateOf("") }
    var discountInput by remember { mutableStateOf("") }
    var notesInput by remember { mutableStateOf("") }

    val tablePresets = listOf("Table 1", "Table 2", "Table 4", "Terrace 3", "Bar Stool 2", "Counter")
    val occupiedRooms = remember(rooms) { rooms.filter { it.status == RoomStatus.OCCUPIED.name } }
    val filteredMenu = remember(menuItems, stationFilter) {
        menuItems.filter { it.available && (stationFilter == null || it.prepStation == stationFilter?.name) }
    }

    val cartLines = remember(cartQty.toMap(), menuItems) {
        menuItems.mapNotNull { item ->
            val q = cartQty[item.id] ?: 0L
            if (q > 0L) OrderLineItem(
                menuItemId = item.id,
                name = item.name,
                prepStation = item.prepStation,
                quantity = q,
                unitPrice = item.price,
                unitCost = item.unitCost
            ) else null
        }
    }
    val subtotal = cartLines.sumOf { it.lineTotal }
    val discount = (discountInput.toDoubleOrNull() ?: 0.0).coerceAtLeast(0.0).coerceAtMost(subtotal)
    val tax = ((subtotal - discount) * (business.taxRatePercent / 100.0)).coerceAtLeast(0.0)
    val total = (subtotal - discount + tax).coerceAtLeast(0.0)

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            InnkeeperSectionHeader(
                title = "Table or Guest Room",
                subtitle = "Selected: $selectedTable",
                trailing = {
                    if (activeRole.canManageInventory || activeRole.canConfigureBusiness || activeRole.canViewCommandDashboard) {
                        TextButton(
                            onClick = onOpenAddMenu,
                            modifier = Modifier.testTag("add_menu_item_button")
                        ) { Text("+ Menu Item") }
                    }
                }
            )
            Spacer(Modifier.height(6.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(tablePresets) { tbl ->
                    FilterChip(
                        selected = selectedTable == tbl && selectedRoomId.isEmpty(),
                        onClick = {
                            selectedTable = tbl
                            selectedRoomId = ""
                        },
                        label = { Text(tbl) }
                    )
                }
                items(occupiedRooms, key = { it.id }) { room ->
                    val label = "Room ${room.roomNumber} (${room.currentGuestName})"
                    FilterChip(
                        selected = selectedRoomId == room.id,
                        onClick = {
                            selectedTable = "Room ${room.roomNumber}"
                            selectedRoomId = room.id
                        },
                        label = { Text(label) }
                    )
                }
            }
        }

        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                item {
                    FilterChip(
                        selected = stationFilter == null,
                        onClick = { stationFilter = null },
                        label = { Text("All Stations (${menuItems.size})") }
                    )
                }
                items(PrepStation.entries) { st ->
                    FilterChip(
                        selected = stationFilter == st,
                        onClick = { stationFilter = st },
                        label = { Text(st.displayName) }
                    )
                }
            }
        }

        if (filteredMenu.isEmpty()) {
            item {
                InnkeeperEmptyState(
                    icon = Icons.Outlined.Restaurant,
                    title = "No menu items in this filter",
                    description = "Add menu dishes or drinks with optional Recipe/BOM inventory links."
                )
            }
        } else {
            items(filteredMenu, key = { it.id }) { item ->
                val qty = cartQty[item.id] ?: 0L
                InnkeeperCard(modifier = Modifier.fillMaxWidth(), highlighted = qty > 0L) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(item.name, style = MaterialTheme.typography.titleSmall)
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    "$cur ${fmtPos(item.price)}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                InnkeeperStatusBadge(
                                    label = item.prepStation,
                                    tone = if (item.prepStation == PrepStation.BAR.name) StatusTone.GOLD else StatusTone.INFO
                                )
                            }
                            if (item.recipeComponents.isNotEmpty()) {
                                Text(
                                    "BOM: ${item.recipeComponents.joinToString { "${it.quantityPerUnit} ${it.itemName}" }}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (qty > 0L) {
                                IconButton(
                                    onClick = { cartQty[item.id] = (qty - 1L).coerceAtLeast(0L) },
                                    modifier = Modifier.size(48.dp).testTag("cart_dec_${item.id}")
                                ) { Icon(Icons.Outlined.Remove, contentDescription = "Decrease ${item.name}") }
                                Text(qty.toString(), style = MaterialTheme.typography.titleMedium)
                            }
                            IconButton(
                                onClick = { cartQty[item.id] = qty + 1L },
                                modifier = Modifier.size(48.dp).testTag("cart_inc_${item.id}")
                            ) { Icon(Icons.Outlined.Add, contentDescription = "Add ${item.name}") }
                        }
                    }
                }
            }
        }

        if (cartLines.isNotEmpty()) {
            item {
                InnkeeperCard(modifier = Modifier.fillMaxWidth(), highlighted = true) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            "Active Order Ticket • $selectedTable",
                            style = MaterialTheme.typography.titleMedium
                        )
                        cartLines.forEach { line ->
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("${line.quantity}x ${line.name} (${line.prepStation})", style = MaterialTheme.typography.bodySmall)
                                Text("$cur ${fmtPos(line.lineTotal)}", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                            }
                        }
                        HorizontalDivider()
                        OutlinedTextField(
                            value = notesInput,
                            onValueChange = { notesInput = it },
                            label = { Text("Kitchen / Bar Special Instructions") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("pos_order_notes_input")
                        )
                        if (activeRole.canApproveDiscountsOrVoids) {
                            OutlinedTextField(
                                value = discountInput,
                                onValueChange = { discountInput = it },
                                label = { Text("Authorized Discount ($cur)") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth().testTag("pos_discount_input")
                            )
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Subtotal / Tax (${business.taxRatePercent.toInt()}%)", style = MaterialTheme.typography.bodySmall)
                            Text("$cur ${fmtPos(subtotal)} + $cur ${fmtPos(tax)}", style = MaterialTheme.typography.bodySmall)
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Total Due", style = MaterialTheme.typography.titleMedium)
                            Text(
                                "$cur ${fmtPos(total)}",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        Button(
                            onClick = {
                                onSubmitOrder(selectedTable, selectedRoomId, cartLines, discount, notesInput.trim())
                                cartQty.clear()
                                notesInput = ""
                                discountInput = ""
                            },
                            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("submit_pos_order_button")
                        ) {
                            Text("Route Ticket & Deduct Recipe Stock")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PrepTicketsTab(
    business: Business,
    activeRole: StaffRole,
    orders: List<PosOrder>,
    printerManager: BluetoothPrinterManager,
    paperWidthMm: Int,
    onUpdatePrepStatus: (PosOrder, PrepStation, PrepTicketStatus) -> Unit,
    onPreviewPrepTicket: (PrepStation, String) -> Unit
) {
    val activeOrders = remember(orders) {
        orders.filter {
            it.status != OrderStatus.REVERSED.name &&
                (it.kitchenStatus !in listOf("NONE", "SERVED") || it.barStatus !in listOf("NONE", "SERVED"))
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            InnkeeperSectionHeader(
                title = "Kitchen & Bar Preparation Tickets",
                subtitle = "Separate station routing • payment amounts intentionally excluded"
            )
        }
        if (activeOrders.isEmpty()) {
            item {
                InnkeeperEmptyState(
                    icon = Icons.Outlined.LocalBar,
                    title = "All Prep Tickets Clear",
                    description = "New food and bar items entered at POS will route directly here."
                )
            }
        } else {
            items(activeOrders, key = { it.id }) { order ->
                listOf(PrepStation.KITCHEN to order.kitchenStatus, PrepStation.BAR to order.barStatus).forEach { (station, statusStr) ->
                    val status = PrepTicketStatus.fromRaw(statusStr)
                    if (status != PrepTicketStatus.NONE && status != PrepTicketStatus.SERVED) {
                        val stationItems = order.items.filter { it.prepStation == station.name }
                        val nextStatus = when (status) {
                            PrepTicketStatus.PENDING -> PrepTicketStatus.PREPARING
                            PrepTicketStatus.PREPARING -> PrepTicketStatus.READY
                            PrepTicketStatus.READY -> PrepTicketStatus.SERVED
                            else -> PrepTicketStatus.SERVED
                        }
                        InnkeeperCard(modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("${station.displayName} • ${order.orderNumber} (${order.tableOrRoom})", style = MaterialTheme.typography.titleSmall)
                                    InnkeeperStatusBadge(
                                        label = status.displayName,
                                        tone = when (status) {
                                            PrepTicketStatus.PENDING -> StatusTone.WARNING
                                            PrepTicketStatus.PREPARING -> StatusTone.INFO
                                            else -> StatusTone.SUCCESS
                                        }
                                    )
                                }
                                Text(
                                    "Waiter: ${order.waiterName}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                stationItems.forEach { item ->
                                    Text("• ${item.quantity}x ${item.name}", style = MaterialTheme.typography.bodyMedium)
                                }
                                if (order.notes.isNotBlank()) {
                                    Text("Note: ${order.notes}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Button(
                                        onClick = { onUpdatePrepStatus(order, station, nextStatus) },
                                        modifier = Modifier.weight(1f).testTag("prep_advance_${order.id}_${station.name}")
                                    ) {
                                        Text("Mark ${nextStatus.displayName}")
                                    }
                                    OutlinedButton(
                                        onClick = {
                                            onPreviewPrepTicket(
                                                station,
                                                printerManager.formatPrepTicket(business, order, station, paperWidthMm)
                                            )
                                        },
                                        modifier = Modifier.testTag("prep_print_${order.id}_${station.name}")
                                    ) {
                                        Icon(Icons.Outlined.Print, null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Ticket")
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

@Composable
private fun OrdersSettlementTab(
    business: Business,
    activeRole: StaffRole,
    orders: List<PosOrder>,
    payments: List<PaymentRecord>,
    offlineQueue: List<OfflinePosQueueEntity>,
    onOpenPayDialog: (PosOrder) -> Unit,
    onOpenReverseDialog: (PosOrder) -> Unit,
    onReprint: (PosOrder) -> Unit
) {
    val cur = business.currencyCode
    var search by remember { mutableStateOf("") }
    val filtered = remember(orders, search) {
        val q = search.trim().lowercase()
        if (q.isEmpty()) orders else orders.filter {
            it.orderNumber.lowercase().contains(q) ||
                it.receiptNumber.lowercase().contains(q) ||
                it.tableOrRoom.lowercase().contains(q) ||
                it.waiterName.lowercase().contains(q)
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (offlineQueue.isNotEmpty()) {
            item {
                InnkeeperSectionHeader(title = "Offline POS Queue", subtitle = "${offlineQueue.size} local entries")
                Spacer(Modifier.height(6.dp))
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    offlineQueue.forEach { q ->
                        InnkeeperCard(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(q.summary, style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        "Key: ${q.idempotencyKey} ${if (q.errorMessage.isNotBlank()) "• ${q.errorMessage}" else ""}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                InnkeeperStatusBadge(
                                    label = q.syncStatus,
                                    tone = when (q.syncStatus) {
                                        "SYNCED" -> StatusTone.SUCCESS
                                        "CONFLICT" -> StatusTone.ALERT
                                        else -> StatusTone.WARNING
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }

        item {
            OutlinedTextField(
                value = search,
                onValueChange = { search = it },
                label = { Text("Search order #, receipt #, table or waiter") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("orders_search_input")
            )
        }

        if (filtered.isEmpty()) {
            item {
                InnkeeperEmptyState(
                    icon = Icons.Outlined.ReceiptLong,
                    title = "No matching orders",
                    description = "Orders placed through POS appear here with split tenders and auditable receipt reprints."
                )
            }
        } else {
            items(filtered, key = { it.id }) { order ->
                val orderPays = payments.filter { it.orderId == order.id }
                val tone = when (order.status) {
                    OrderStatus.PAID.name -> StatusTone.SUCCESS
                    OrderStatus.REVERSED.name -> StatusTone.ALERT
                    OrderStatus.OUTSTANDING.name -> StatusTone.WARNING
                    else -> StatusTone.INFO
                }
                InnkeeperCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text("${order.orderNumber} • ${order.receiptNumber}", style = MaterialTheme.typography.titleSmall)
                                Text(
                                    "${order.tableOrRoom} • Waiter: ${order.waiterName} (${order.activeRole})",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            InnkeeperStatusBadge(label = order.status, tone = tone)
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Total: $cur ${fmtPos(order.totalAmount)}", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
                            Text("Paid: $cur ${fmtPos(order.paidAmount)} • Due: $cur ${fmtPos(order.balanceDue)}", style = MaterialTheme.typography.bodySmall)
                        }
                        if (orderPays.isNotEmpty()) {
                            Text(
                                "Tenders: " + orderPays.joinToString { "${it.method} ${fmtPos(it.amount)}${if (it.referenceCode.isNotBlank()) " [${it.referenceCode}]" else ""}" },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (order.reversalReason.isNotBlank()) {
                            Text("Reversed: ${order.reversalReason}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (activeRole.canSettlePayments && order.balanceDue > 0.01 && order.status != OrderStatus.REVERSED.name) {
                                Button(
                                    onClick = { onOpenPayDialog(order) },
                                    modifier = Modifier.weight(1f).testTag("settle_order_${order.id}")
                                ) {
                                    Icon(Icons.Outlined.Payments, null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Pay")
                                }
                            }
                            OutlinedButton(
                                onClick = { onReprint(order) },
                                modifier = Modifier.weight(1f).testTag("reprint_order_${order.id}")
                            ) {
                                Icon(Icons.Outlined.Print, null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(if (order.reprintCount > 0) "Reprint (${order.reprintCount})" else "Receipt")
                            }
                            if (activeRole.canApproveDiscountsOrVoids && order.status != OrderStatus.REVERSED.name) {
                                OutlinedButton(
                                    onClick = { onOpenReverseDialog(order) },
                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                                    modifier = Modifier.testTag("reverse_order_${order.id}")
                                ) {
                                    Icon(Icons.Outlined.Undo, null, modifier = Modifier.size(16.dp))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

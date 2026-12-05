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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Bed
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.CleaningServices
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Forum
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.ApprovalStatus
import com.example.data.Business
import com.example.data.ChatChannel
import com.example.data.ChatMessage
import com.example.data.InventoryItem
import com.example.data.PosOrder
import com.example.data.RoomStatus
import com.example.data.RoomUnit
import com.example.data.StaffRole
import com.example.ui.components.InnkeeperCard
import com.example.ui.components.InnkeeperEmptyState
import com.example.ui.components.InnkeeperSectionHeader
import com.example.ui.components.InnkeeperStatusBadge
import com.example.ui.components.StatusTone
import java.util.Locale

@Composable
fun RoomsAndHousekeepingScreen(
    business: Business?,
    activeRole: StaffRole,
    rooms: List<RoomUnit>,
    onSaveRoom: (String?, String, String, Double, RoomStatus, String, Double, String, String) -> Unit
) {
    if (business == null) {
        InnkeeperEmptyState(
            icon = Icons.Outlined.Bed,
            title = "No Active Property",
            description = "Select a property to manage room readiness, guest folios, and housekeeping.",
            modifier = Modifier.padding(20.dp)
        )
        return
    }

    val cur = business.currencyCode
    var statusFilter by remember { mutableStateOf<RoomStatus?>(null) }
    var editingRoom by remember { mutableStateOf<RoomUnit?>(null) }
    var creatingNew by remember { mutableStateOf(false) }

    val filteredRooms = remember(rooms, statusFilter) {
        if (statusFilter == null) rooms else rooms.filter { it.status == statusFilter?.name }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            InnkeeperSectionHeader(
                title = "Accommodation & Housekeeping",
                subtitle = "${rooms.count { it.status == RoomStatus.OCCUPIED.name }} occupied • ${rooms.count { it.status == RoomStatus.AVAILABLE.name }} ready",
                trailing = {
                    if (activeRole.canManageRooms) {
                        Button(
                            onClick = { creatingNew = true },
                            modifier = Modifier.testTag("add_room_button")
                        ) {
                            Icon(Icons.Outlined.Add, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Room")
                        }
                    }
                }
            )
            Spacer(Modifier.height(8.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                item {
                    FilterChip(
                        selected = statusFilter == null,
                        onClick = { statusFilter = null },
                        label = { Text("All (${rooms.size})") }
                    )
                }
                items(RoomStatus.entries) { st ->
                    FilterChip(
                        selected = statusFilter == st,
                        onClick = { statusFilter = st },
                        label = { Text(st.displayName) }
                    )
                }
            }
        }

        if (filteredRooms.isEmpty()) {
            item {
                InnkeeperEmptyState(
                    icon = Icons.Outlined.Bed,
                    title = "No Rooms Listed",
                    description = "Add suites or rooms to track check-in/out, housekeeping readiness, and guest folios connected to POS."
                )
            }
        } else {
            items(filteredRooms, key = { it.id }) { room ->
                val status = RoomStatus.fromRaw(room.status)
                val tone = when (status) {
                    RoomStatus.AVAILABLE -> StatusTone.SUCCESS
                    RoomStatus.OCCUPIED -> StatusTone.INFO
                    RoomStatus.RESERVED -> StatusTone.GOLD
                    RoomStatus.DIRTY, RoomStatus.CLEANING -> StatusTone.WARNING
                    RoomStatus.MAINTENANCE -> StatusTone.ALERT
                }
                InnkeeperCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text("Room ${room.roomNumber} • ${room.roomType}", style = MaterialTheme.typography.titleSmall)
                                Text(
                                    "Rate: $cur ${String.format(Locale.US, "%,.0f", room.nightlyRate)} / night",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            InnkeeperStatusBadge(label = status.displayName, tone = tone)
                        }
                        if (room.currentGuestName.isNotBlank()) {
                            Text(
                                "Guest: ${room.currentGuestName} • Folio: $cur ${String.format(Locale.US, "%,.2f", room.currentFolioBalance)}",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        if (room.assignedHousekeeper.isNotBlank() || room.maintenanceNote.isNotBlank()) {
                            Text(
                                listOfNotNull(
                                    room.assignedHousekeeper.takeIf { it.isNotBlank() }?.let { "Housekeeper: $it" },
                                    room.maintenanceNote.takeIf { it.isNotBlank() }?.let { "Maint: $it" }
                                ).joinToString(" • "),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (activeRole.canManageRooms) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(
                                    onClick = { editingRoom = room },
                                    modifier = Modifier.weight(1f).testTag("edit_room_${room.id}")
                                ) {
                                    Text("Check-in / Folio / Update")
                                }
                                if (status == RoomStatus.DIRTY || status == RoomStatus.CLEANING) {
                                    Button(
                                        onClick = {
                                            onSaveRoom(
                                                room.id, room.roomNumber, room.roomType, room.nightlyRate,
                                                RoomStatus.AVAILABLE, "", 0.0, room.assignedHousekeeper, ""
                                            )
                                        },
                                        modifier = Modifier.testTag("room_ready_${room.id}")
                                    ) {
                                        Icon(Icons.Outlined.CleaningServices, null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Ready")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (creatingNew || editingRoom != null) {
        RoomEditorDialog(
            room = editingRoom,
            currency = cur,
            onDismiss = {
                creatingNew = false
                editingRoom = null
            },
            onSave = { id, num, type, rate, status, guest, folio, hk, maint ->
                creatingNew = false
                editingRoom = null
                onSaveRoom(id, num, type, rate, status, guest, folio, hk, maint)
            }
        )
    }
}

@Composable
private fun RoomEditorDialog(
    room: RoomUnit?,
    currency: String,
    onDismiss: () -> Unit,
    onSave: (String?, String, String, Double, RoomStatus, String, Double, String, String) -> Unit
) {
    var num by remember { mutableStateOf(room?.roomNumber ?: "") }
    var type by remember { mutableStateOf(room?.roomType ?: "Deluxe Suite") }
    var rate by remember { mutableStateOf((room?.nightlyRate ?: 12000.0).toString()) }
    var status by remember { mutableStateOf(RoomStatus.fromRaw(room?.status)) }
    var guest by remember { mutableStateOf(room?.currentGuestName ?: "") }
    var folio by remember { mutableStateOf((room?.currentFolioBalance ?: 0.0).toString()) }
    var hk by remember { mutableStateOf(room?.assignedHousekeeper ?: "") }
    var maint by remember { mutableStateOf(room?.maintenanceNote ?: "") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (room == null) "Add Room" else "Manage Room ${room.roomNumber}") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = num, onValueChange = { num = it }, label = { Text("Room #") }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(
                        value = rate,
                        onValueChange = { rate = it },
                        label = { Text("Rate ($currency)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                OutlinedTextField(value = type, onValueChange = { type = it }, label = { Text("Room Type") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(RoomStatus.entries) { st ->
                        FilterChip(selected = status == st, onClick = { status = st }, label = { Text(st.displayName) })
                    }
                }
                OutlinedTextField(value = guest, onValueChange = { guest = it }, label = { Text("Guest Name (if occupied/reserved)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(
                    value = folio,
                    onValueChange = { folio = it },
                    label = { Text("Guest Folio Balance ($currency)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(value = hk, onValueChange = { hk = it }, label = { Text("Assigned Housekeeper") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = maint, onValueChange = { maint = it }, label = { Text("Maintenance Note") }, modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (num.isNotBlank()) {
                        onSave(
                            room?.id, num.trim(), type.trim(),
                            rate.toDoubleOrNull() ?: 0.0, status,
                            guest.trim(), folio.toDoubleOrNull() ?: 0.0,
                            hk.trim(), maint.trim()
                        )
                    }
                },
                enabled = num.isNotBlank(),
                modifier = Modifier.testTag("confirm_save_room")
            ) { Text("Save Room") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
fun OwnerManagerChatScreen(
    business: Business?,
    activeRole: StaffRole,
    messages: List<ChatMessage>,
    lowStockItems: List<InventoryItem>,
    recentOrders: List<PosOrder>,
    onSendMessage: (ChatChannel, String, String, String, String, Boolean) -> Unit,
    onResolveApproval: (ChatMessage, Boolean) -> Unit
) {
    if (business == null) {
        InnkeeperEmptyState(
            icon = Icons.Outlined.Forum,
            title = "No Active Property",
            description = "Select a property to coordinate across Owner–Manager Direct, Branch Ops, Announcements, and Shift Handovers.",
            modifier = Modifier.padding(20.dp)
        )
        return
    }

    var selectedChannel by remember { mutableStateOf(ChatChannel.DIRECT) }
    var body by remember { mutableStateOf("") }
    var requestsApproval by remember { mutableStateOf(false) }
    var linkedTuple by remember { mutableStateOf<Triple<String, String, String>?>(null) }

    val channelMessages = remember(messages, selectedChannel) {
        messages.filter { it.channel == selectedChannel.name }
    }
    val canApproveChat = activeRole.isOwnerLevel || activeRole == StaffRole.GENERAL_MANAGER

    Column(modifier = Modifier.fillMaxSize()) {
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(ChatChannel.entries) { ch ->
                FilterChip(
                    selected = selectedChannel == ch,
                    onClick = { selectedChannel = ch },
                    label = { Text(ch.displayName) },
                    modifier = Modifier.testTag("chat_channel_${ch.name.lowercase()}")
                )
            }
        }

        LazyColumn(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (channelMessages.isEmpty()) {
                item {
                    InnkeeperEmptyState(
                        icon = Icons.Outlined.Forum,
                        title = "${selectedChannel.displayName} is empty",
                        description = "Link operational records (orders, low stock) and track formal approvals with full audit trails."
                    )
                }
            } else {
                items(channelMessages, key = { it.id }) { msg ->
                    val appStatus = ApprovalStatus.fromRaw(msg.approvalStatus)
                    InnkeeperCard(
                        modifier = Modifier.fillMaxWidth(),
                        highlighted = appStatus == ApprovalStatus.PENDING
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    "${msg.senderName} (${msg.senderRole})",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                if (appStatus != ApprovalStatus.NONE) {
                                    InnkeeperStatusBadge(
                                        label = appStatus.displayName,
                                        tone = when (appStatus) {
                                            ApprovalStatus.APPROVED -> StatusTone.SUCCESS
                                            ApprovalStatus.REJECTED -> StatusTone.ALERT
                                            else -> StatusTone.WARNING
                                        }
                                    )
                                }
                            }
                            Text(msg.body, style = MaterialTheme.typography.bodyMedium)
                            if (msg.linkedSummary.isNotBlank()) {
                                InnkeeperStatusBadge(
                                    label = "Linked: ${msg.linkedSummary}",
                                    tone = StatusTone.GOLD,
                                    icon = Icons.Outlined.Link
                                )
                            }
                            if (appStatus == ApprovalStatus.PENDING && canApproveChat) {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Button(
                                        onClick = { onResolveApproval(msg, true) },
                                        modifier = Modifier.weight(1f).testTag("chat_approve_${msg.id}")
                                    ) {
                                        Icon(Icons.Outlined.CheckCircle, null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Formal Approve")
                                    }
                                    OutlinedButton(
                                        onClick = { onResolveApproval(msg, false) },
                                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                                        modifier = Modifier.weight(1f).testTag("chat_reject_${msg.id}")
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

        // Composer with Record Linking & Formal Approval Request Toggle
        InnkeeperCard(modifier = Modifier.fillMaxWidth().padding(12.dp)) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                if (lowStockItems.isNotEmpty() || recentOrders.isNotEmpty()) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(lowStockItems.take(3), key = { "inv_${it.id}" }) { inv ->
                            val summary = "Low Stock: ${inv.name} (${inv.currentStock} ${inv.unit})"
                            FilterChip(
                                selected = linkedTuple?.second == inv.id,
                                onClick = {
                                    linkedTuple = if (linkedTuple?.second == inv.id) null else Triple("LOW_STOCK", inv.id, summary)
                                },
                                label = { Text("Link: ${inv.name}") }
                            )
                        }
                        items(recentOrders.take(3), key = { "ord_${it.id}" }) { ord ->
                            val summary = "${ord.orderNumber} (${ord.tableOrRoom})"
                            FilterChip(
                                selected = linkedTuple?.second == ord.id,
                                onClick = {
                                    linkedTuple = if (linkedTuple?.second == ord.id) null else Triple("ORDER", ord.id, summary)
                                },
                                label = { Text("Link: ${ord.orderNumber}") }
                            )
                        }
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = requestsApproval, onCheckedChange = { requestsApproval = it })
                    Text("Request Formal Audited Approval", style = MaterialTheme.typography.bodySmall)
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = body,
                        onValueChange = { body = it },
                        placeholder = { Text("Write update, price notice, or approval request...") },
                        modifier = Modifier.weight(1f).testTag("chat_message_input")
                    )
                    Spacer(Modifier.width(8.dp))
                    IconButton(
                        onClick = {
                            if (body.isNotBlank()) {
                                onSendMessage(
                                    selectedChannel,
                                    body.trim(),
                                    linkedTuple?.first ?: "",
                                    linkedTuple?.second ?: "",
                                    linkedTuple?.third ?: "",
                                    requestsApproval
                                )
                                body = ""
                                linkedTuple = null
                                requestsApproval = false
                            }
                        },
                        modifier = Modifier.size(48.dp).testTag("chat_send_button")
                    ) {
                        Icon(Icons.AutoMirrored.Outlined.Send, contentDescription = "Send Message", tint = MaterialTheme.colorScheme.primary)
                    }
                }
            }
        }
    }
}

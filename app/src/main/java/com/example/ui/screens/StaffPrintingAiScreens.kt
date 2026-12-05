package com.example.ui.screens

import android.Manifest
import android.content.Intent
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Badge
import androidx.compose.material.icons.outlined.Bluetooth
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.PersonAdd
import androidx.compose.material.icons.outlined.Print
import androidx.compose.material.icons.outlined.QrCode2
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.Business
import com.example.data.PrinterRoutingSettings
import com.example.data.ShiftRecord
import com.example.data.StaffInvite
import com.example.data.StaffMember
import com.example.data.StaffRole
import com.example.services.BluetoothPrinterManager
import com.example.services.PairedPrinterDevice
import com.example.ui.components.InnkeeperCard
import com.example.ui.components.InnkeeperEmptyState
import com.example.ui.components.InnkeeperSectionHeader
import com.example.ui.components.InnkeeperStatusBadge
import com.example.ui.components.StatusTone
import com.example.viewmodel.AiChatState
import com.example.viewmodel.AiExchange

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StaffAndRolesScreen(
    business: Business?,
    activeRole: StaffRole,
    availableRoles: List<StaffRole>,
    staffList: List<StaffMember>,
    shifts: List<ShiftRecord>,
    invites: List<StaffInvite>,
    onSwitchRole: (StaffRole) -> Unit,
    onAddStaff: (String, String, List<StaffRole>, Double, Boolean, Boolean) -> Unit,
    onToggleClock: (StaffMember, Double, String, String) -> Unit,
    onCreateInvite: (String, List<StaffRole>, (String) -> Unit) -> Unit,
    onRevokeInvite: (String) -> Unit,
    onRedeemInvite: (String) -> Unit
) {
    val context = LocalContext.current
    var tabIndex by remember { mutableIntStateOf(0) }
    var showAddStaff by remember { mutableStateOf(false) }
    var clockTarget by remember { mutableStateOf<StaffMember?>(null) }
    var showCreateInvite by remember { mutableStateOf(false) }
    var createdToken by remember { mutableStateOf<String?>(null) }
    var redeemTokenInput by remember { mutableStateOf("") }

    Column(modifier = Modifier.fillMaxSize()) {
        SecondaryTabRow(selectedTabIndex = tabIndex) {
            Tab(selected = tabIndex == 0, onClick = { tabIndex = 0 }, text = { Text("Roles & Team", maxLines = 1, overflow = TextOverflow.Ellipsis) })
            Tab(selected = tabIndex == 1, onClick = { tabIndex = 1 }, text = { Text("Shifts", maxLines = 1, overflow = TextOverflow.Ellipsis) })
            Tab(selected = tabIndex == 2, onClick = { tabIndex = 2 }, text = { Text("Invites", maxLines = 1, overflow = TextOverflow.Ellipsis) })
        }

        when (tabIndex) {
            0 -> LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    InnkeeperCard(modifier = Modifier.fillMaxWidth(), highlighted = true) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            InnkeeperSectionHeader(
                                title = "Switch Active Role (No Logout)",
                                subtitle = "Access enforces active role only (${activeRole.displayName})"
                            )
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                items(availableRoles) { role ->
                                    FilterChip(
                                        selected = role == activeRole,
                                        onClick = { onSwitchRole(role) },
                                        label = { Text(role.displayName) },
                                        leadingIcon = { Icon(Icons.Outlined.SwapHoriz, null, modifier = Modifier.size(16.dp)) },
                                        modifier = Modifier.testTag("switch_role_${role.name.lowercase()}")
                                    )
                                }
                            }
                        }
                    }
                }

                item {
                    InnkeeperSectionHeader(
                        title = "Staff Directory",
                        subtitle = "${staffList.size} team members",
                        trailing = {
                            if (activeRole.canManageStaff && business != null) {
                                Button(
                                    onClick = { showAddStaff = true },
                                    modifier = Modifier.testTag("add_staff_button")
                                ) {
                                    Icon(Icons.Outlined.PersonAdd, null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Add")
                                }
                            }
                        }
                    )
                }

                items(staffList, key = { it.id }) { member ->
                    InnkeeperCard(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(member.displayName, style = MaterialTheme.typography.titleSmall)
                                    Text(member.email, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                InnkeeperStatusBadge(
                                    label = if (member.clockedIn) "Clocked In" else "Off Shift",
                                    tone = if (member.clockedIn) StatusTone.SUCCESS else StatusTone.INFO
                                )
                            }
                            Text(
                                "Active: ${StaffRole.fromRaw(member.activeRole).displayName} • Assigned: ${member.assignedRoles.joinToString()}",
                                style = MaterialTheme.typography.bodySmall
                            )
                            Text(
                                "Max Discount: ${member.maxDiscountPercent.toInt()}% • Approve PR: ${member.canApprovePurchases} • Close Day: ${member.canCloseDay}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            OutlinedButton(
                                onClick = { clockTarget = member },
                                modifier = Modifier.fillMaxWidth().testTag("clock_toggle_${member.id}")
                            ) {
                                Text(if (member.clockedIn) "Clock Out & Handover Shift" else "Clock In to Shift")
                            }
                        }
                    }
                }
            }

            1 -> LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item {
                    InnkeeperSectionHeader(
                        title = "Shift & Cash Handover Ledger",
                        subtitle = "${shifts.size} shift records"
                    )
                }
                if (shifts.isEmpty()) {
                    item {
                        InnkeeperEmptyState(
                            icon = Icons.Outlined.Badge,
                            title = "No Shift Handovers Yet",
                            description = "Clocking in or handing over a shift logs cash responsibility and unresolved notes."
                        )
                    }
                } else {
                    items(shifts, key = { it.id }) { sh ->
                        InnkeeperCard(modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("${sh.staffName} (${sh.activeRole})", style = MaterialTheme.typography.titleSmall)
                                    InnkeeperStatusBadge(label = sh.status, tone = if (sh.status == "OPEN") StatusTone.SUCCESS else StatusTone.INFO)
                                }
                                Text("Opening Cash: ${sh.openingCash} • Closing Cash: ${sh.closingCash}", style = MaterialTheme.typography.bodySmall)
                                if (sh.handoverToName.isNotBlank() || sh.stockIssuesNote.isNotBlank()) {
                                    Text(
                                        "Handover to ${sh.handoverToName}: ${sh.stockIssuesNote}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }

            else -> LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    InnkeeperCard(modifier = Modifier.fillMaxWidth(), highlighted = true) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Redeem Staff Invitation Token", style = MaterialTheme.typography.titleSmall)
                            OutlinedTextField(
                                value = redeemTokenInput,
                                onValueChange = { redeemTokenInput = it },
                                label = { Text("Paste Invite Token ID") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth().testTag("redeem_invite_input")
                            )
                            Button(
                                onClick = {
                                    if (redeemTokenInput.isNotBlank()) {
                                        onRedeemInvite(redeemTokenInput.trim())
                                        redeemTokenInput = ""
                                    }
                                },
                                enabled = redeemTokenInput.isNotBlank(),
                                modifier = Modifier.fillMaxWidth().testTag("redeem_invite_button")
                            ) {
                                Icon(Icons.Outlined.QrCode2, null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Accept Invite & Join Property")
                            }
                        }
                    }
                }

                item {
                    InnkeeperSectionHeader(
                        title = "Issued Invitations",
                        subtitle = "Single-use, role-scoped, revocable tokens",
                        trailing = {
                            if (activeRole.canManageStaff && business != null) {
                                Button(
                                    onClick = { showCreateInvite = true },
                                    modifier = Modifier.testTag("create_invite_button")
                                ) { Text("+ Invite") }
                            }
                        }
                    )
                }

                items(invites, key = { it.id }) { inv ->
                    InnkeeperCard(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(inv.invitedEmail, style = MaterialTheme.typography.titleSmall)
                                InnkeeperStatusBadge(
                                    label = inv.status,
                                    tone = when (inv.status) {
                                        "ACCEPTED" -> StatusTone.SUCCESS
                                        "REVOKED" -> StatusTone.ALERT
                                        else -> StatusTone.WARNING
                                    }
                                )
                            }
                            Text(
                                "Token: ${inv.id} • Roles: ${inv.assignedRoles.joinToString()}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (inv.status == "PENDING") {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedButton(
                                        onClick = {
                                            val share = Intent(Intent.ACTION_SEND).apply {
                                                type = "text/plain"
                                                putExtra(Intent.EXTRA_TEXT, "Join ${inv.businessName} on Innkeeper. Sign in with Google and redeem invite token: ${inv.id}")
                                            }
                                            context.startActivity(Intent.createChooser(share, "Share Staff Invite"))
                                        },
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(Icons.Outlined.Share, null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Share")
                                    }
                                    if (activeRole.canManageStaff) {
                                        TextButton(onClick = { onRevokeInvite(inv.id) }) {
                                            Text("Revoke", color = MaterialTheme.colorScheme.error)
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

    if (showAddStaff) {
        AddStaffDialog(
            isOwner = activeRole.isOwnerLevel,
            onDismiss = { showAddStaff = false },
            onAdd = { n, e, roles, disc, app, close ->
                showAddStaff = false
                onAddStaff(n, e, roles, disc, app, close)
            }
        )
    }

    clockTarget?.let { member ->
        ShiftClockDialog(
            staff = member,
            onDismiss = { clockTarget = null },
            onSubmit = { cash, handover, note ->
                clockTarget = null
                onToggleClock(member, cash, handover, note)
            }
        )
    }

    if (showCreateInvite) {
        CreateInviteDialog(
            isOwner = activeRole.isOwnerLevel,
            onDismiss = { showCreateInvite = false },
            onCreate = { email, roles ->
                showCreateInvite = false
                onCreateInvite(email, roles) { token -> createdToken = token }
            }
        )
    }

    createdToken?.let { token ->
        AlertDialog(
            onDismissRequest = { createdToken = null },
            title = { Text("Single-Use Invite Token Created") },
            text = { Text("Share token $token with your staff member. It expires after single acceptance or revocation.") },
            confirmButton = { Button(onClick = { createdToken = null }) { Text("Done") } }
        )
    }
}

@Composable
private fun AddStaffDialog(
    isOwner: Boolean,
    onDismiss: () -> Unit,
    onAdd: (String, String, List<StaffRole>, Double, Boolean, Boolean) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    val selectedRoles = remember { mutableStateListOf(StaffRole.WAITER) }
    var maxDisc by remember { mutableStateOf("10") }
    var canApprove by remember { mutableStateOf(false) }
    var canClose by remember { mutableStateOf(false) }

    val assignable = remember(isOwner) {
        if (isOwner) StaffRole.entries.filter { it != StaffRole.OWNER }
        else StaffRole.entries.filter { !it.isOwnerLevel && it != StaffRole.GENERAL_MANAGER }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add Team Member") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Full Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = email, onValueChange = { email = it }, label = { Text("Staff Email") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Text("Assign Roles (Delegation bounded)", style = MaterialTheme.typography.labelMedium)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(assignable) { r ->
                        val active = r in selectedRoles
                        FilterChip(
                            selected = active,
                            onClick = { if (active && selectedRoles.size > 1) selectedRoles.remove(r) else if (!active) selectedRoles.add(r) },
                            label = { Text(r.displayName) }
                        )
                    }
                }
                OutlinedTextField(
                    value = maxDisc,
                    onValueChange = { maxDisc = it },
                    label = { Text("Max Discount % Limit") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = canApprove, onCheckedChange = { canApprove = it })
                    Text("Delegate Purchase Approvals", style = MaterialTheme.typography.bodySmall)
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = canClose, onCheckedChange = { canClose = it })
                    Text("Delegate Daily Closing", style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (name.isNotBlank() && email.isNotBlank()) {
                        onAdd(name.trim(), email.trim(), selectedRoles.toList(), maxDisc.toDoubleOrNull() ?: 10.0, canApprove, canClose)
                    }
                },
                enabled = name.isNotBlank() && email.isNotBlank()
            ) { Text("Save Staff") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun ShiftClockDialog(
    staff: StaffMember,
    onDismiss: () -> Unit,
    onSubmit: (Double, String, String) -> Unit
) {
    var cash by remember { mutableStateOf("5000") }
    var handoverTo by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (staff.clockedIn) "Shift Handover (${staff.displayName})" else "Clock In (${staff.displayName})") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = cash,
                    onValueChange = { cash = it },
                    label = { Text(if (staff.clockedIn) "Closing Drawer Cash" else "Opening Drawer Float") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (staff.clockedIn) {
                    OutlinedTextField(value = handoverTo, onValueChange = { handoverTo = it }, label = { Text("Incoming Staff Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("Open Orders / Stock Handover Note") }, modifier = Modifier.fillMaxWidth())
                }
            }
        },
        confirmButton = {
            Button(onClick = { onSubmit(cash.toDoubleOrNull() ?: 0.0, handoverTo.trim(), notes.trim()) }) {
                Text(if (staff.clockedIn) "Confirm Handover" else "Clock In")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun CreateInviteDialog(
    isOwner: Boolean,
    onDismiss: () -> Unit,
    onCreate: (String, List<StaffRole>) -> Unit
) {
    var email by remember { mutableStateOf("") }
    var role by remember { mutableStateOf(StaffRole.WAITER) }
    val assignable = remember(isOwner) {
        if (isOwner) StaffRole.entries.filter { it != StaffRole.OWNER }
        else StaffRole.entries.filter { !it.isOwnerLevel }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Issue Single-Use Staff Invite") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = email, onValueChange = { email = it }, label = { Text("Invitee Google Email") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(assignable) { r ->
                        FilterChip(selected = role == r, onClick = { role = r }, label = { Text(r.displayName) })
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = { if (email.isNotBlank()) onCreate(email.trim(), listOf(role)) }, enabled = email.isNotBlank()) {
                Text("Generate Token")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
fun BluetoothPrintersScreen(
    printerManager: BluetoothPrinterManager,
    routing: PrinterRoutingSettings,
    pairedPrinters: List<PairedPrinterDevice>,
    statusText: String,
    onRefreshPaired: () -> Unit,
    onAssignPrinter: (String, PairedPrinterDevice) -> Unit,
    onSetPaperWidth: (Int) -> Unit,
    onTestPrint: (String) -> Unit
) {
    var hasBtPerm by remember { mutableStateOf(printerManager.hasBluetoothPermission()) }
    val permLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        hasBtPerm = grants.values.all { it } || printerManager.hasBluetoothPermission()
        if (hasBtPerm) onRefreshPaired()
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            InnkeeperCard(modifier = Modifier.fillMaxWidth(), highlighted = true) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    InnkeeperSectionHeader(
                        title = "Bluetooth Thermal Printers (ESC/POS)",
                        subtitle = statusText
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = routing.paperWidthMm == 58,
                            onClick = { onSetPaperWidth(58) },
                            label = { Text("58 mm (32 cols)") },
                            modifier = Modifier.testTag("printer_width_58")
                        )
                        FilterChip(
                            selected = routing.paperWidthMm == 80,
                            onClick = { onSetPaperWidth(80) },
                            label = { Text("80 mm (44 cols)") },
                            modifier = Modifier.testTag("printer_width_80")
                        )
                    }
                    if (!hasBtPerm && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        Button(
                            onClick = {
                                permLauncher.launch(
                                    arrayOf(Manifest.permission.BLUETOOTH_CONNECT, Manifest.permission.BLUETOOTH_SCAN)
                                )
                            },
                            modifier = Modifier.fillMaxWidth().testTag("grant_bluetooth_button")
                        ) {
                            Icon(Icons.Outlined.Bluetooth, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Grant Bluetooth Permission")
                        }
                    } else {
                        OutlinedButton(
                            onClick = onRefreshPaired,
                            modifier = Modifier.fillMaxWidth().testTag("refresh_printers_button")
                        ) {
                            Icon(Icons.Outlined.Refresh, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Scan Paired Bluetooth Printers (${pairedPrinters.size})")
                        }
                    }
                }
            }
        }

        item {
            InnkeeperSectionHeader(title = "Station Routing & Test Print", subtitle = "Route receipts & prep tickets independently")
            Spacer(Modifier.height(8.dp))
            listOf(
                Triple("CASHIER", "Cashier Customer Receipts", routing.cashierPrinterName),
                Triple("KITCHEN", "Kitchen Prep Tickets", routing.kitchenPrinterName),
                Triple("BAR", "Bar Drink Tickets", routing.barPrinterName)
            ).forEach { (station, label, assignedName) ->
                InnkeeperCard(modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp)) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(label, style = MaterialTheme.typography.titleSmall)
                            Text(
                                assignedName.ifBlank { "No BT device assigned (in-app preview active)" },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        OutlinedButton(
                            onClick = { onTestPrint(station) },
                            modifier = Modifier.testTag("test_print_${station.lowercase()}")
                        ) {
                            Icon(Icons.Outlined.Print, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Test")
                        }
                    }
                }
            }
        }

        if (pairedPrinters.isNotEmpty()) {
            item { InnkeeperSectionHeader(title = "Paired Bluetooth Devices", subtitle = "Tap to assign to Cashier, Kitchen, or Bar") }
            items(pairedPrinters, key = { it.address }) { dev ->
                InnkeeperCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("${dev.name} (${dev.address})", style = MaterialTheme.typography.titleSmall)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf("CASHIER", "KITCHEN", "BAR").forEach { st ->
                                OutlinedButton(onClick = { onAssignPrinter(st, dev) }, modifier = Modifier.weight(1f)) {
                                    Text(st, maxLines = 1, overflow = TextOverflow.Ellipsis)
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
fun AiAssistantScreen(
    business: Business?,
    activeRole: StaffRole,
    aiState: AiChatState,
    history: List<AiExchange>,
    onAskQuestion: (String) -> Unit
) {
    var question by remember { mutableStateOf("") }
    val suggestedPrompts = listOf(
        "Which business or product generates the highest profit?",
        "Who is the highest-selling waiter and fastest-selling items?",
        "Summarize wastage by department and stock purchases vs COGS.",
        "What are net earnings after expenses and M-Pesa verification status?"
    )

    Column(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                InnkeeperCard(modifier = Modifier.fillMaxWidth(), highlighted = true) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Outlined.AutoAwesome, null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.width(8.dp))
                            Text("Innkeeper Intelligence", style = MaterialTheme.typography.titleMedium)
                        }
                        Text(
                            text = if (business != null) {
                                "Grounded in ${business.name} • Day ${business.operatingDay} • Role: ${activeRole.displayName}. Answers strictly from authorized Firestore records."
                            } else {
                                "Select or load a property to run grounded financial & operations queries."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            item {
                Text("Suggested Operational Queries", style = MaterialTheme.typography.labelLarge)
                Spacer(Modifier.height(6.dp))
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    suggestedPrompts.forEachIndexed { idx, prompt ->
                        OutlinedButton(
                            onClick = { onAskQuestion(prompt) },
                            modifier = Modifier.fillMaxWidth().testTag("ai_prompt_$idx")
                        ) {
                            Text(prompt, modifier = Modifier.fillMaxWidth(), maxLines = 2, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }

            when (aiState) {
                is AiChatState.Loading -> item {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(8.dp)) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                        Spacer(Modifier.width(10.dp))
                        Text("Analyzing authorized property ledger...", style = MaterialTheme.typography.bodySmall)
                    }
                }
                is AiChatState.Streaming -> item {
                    InnkeeperCard(modifier = Modifier.fillMaxWidth(), highlighted = true) {
                        Text(
                            aiState.text,
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.padding(14.dp)
                        )
                    }
                }
                is AiChatState.Error -> item {
                    InnkeeperStatusBadge(label = aiState.message, tone = StatusTone.ALERT)
                }
                else -> {}
            }

            items(history) { exchange ->
                InnkeeperCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        InnkeeperStatusBadge(label = exchange.scopeLabel, tone = StatusTone.GOLD)
                        Text(exchange.question, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Text(exchange.answer, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        }

        InnkeeperCard(modifier = Modifier.fillMaxWidth().padding(12.dp)) {
            Row(
                modifier = Modifier.padding(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = question,
                    onValueChange = { question = it },
                    placeholder = { Text("Ask about profit, waiters, COGS, stock wastage...") },
                    modifier = Modifier.weight(1f).testTag("ai_question_input")
                )
                Spacer(Modifier.width(8.dp))
                IconButton(
                    onClick = {
                        if (question.isNotBlank()) {
                            onAskQuestion(question.trim())
                            question = ""
                        }
                    },
                    enabled = aiState !is AiChatState.Loading && aiState !is AiChatState.Streaming,
                    modifier = Modifier.size(48.dp).testTag("ai_send_button")
                ) {
                    Icon(Icons.AutoMirrored.Outlined.Send, contentDescription = "Ask AI", tint = MaterialTheme.colorScheme.primary)
                }
            }
        }
    }
}

package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Print
import androidx.compose.material.icons.outlined.Verified
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.InventoryItem
import com.example.data.PaymentMethod
import com.example.data.PosOrder
import com.example.data.PrepStation
import com.example.data.RoomStatus
import com.example.data.RoomUnit
import com.example.ui.components.InnkeeperStatusBadge
import com.example.ui.components.StatusTone
import java.util.Locale

@Composable
fun AddMenuItemDialog(
    inventoryItems: List<InventoryItem>,
    currency: String,
    onDismiss: () -> Unit,
    onAdd: (String, String, PrepStation, Double, Double, String?, Double) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("Mains") }
    var station by remember { mutableStateOf(PrepStation.KITCHEN) }
    var price by remember { mutableStateOf("") }
    var cost by remember { mutableStateOf("") }
    var selectedInvId by remember { mutableStateOf<String?>(null) }
    var recipeQty by remember { mutableStateOf("1") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add Menu Item & Recipe BOM") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Dish / Drink Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("menu_item_name_input")
                )
                OutlinedTextField(
                    value = category,
                    onValueChange = { category = it },
                    label = { Text("Category (Mains, Cocktails, Soft Drinks)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text("Prep Ticket Station", style = MaterialTheme.typography.labelMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    PrepStation.entries.forEach { st ->
                        FilterChip(
                            selected = station == st,
                            onClick = { station = st },
                            label = { Text(st.displayName) }
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = price,
                        onValueChange = { price = it },
                        label = { Text("Price ($currency)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("menu_item_price_input")
                    )
                    OutlinedTextField(
                        value = cost,
                        onValueChange = { cost = it },
                        label = { Text("Unit Cost") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                if (inventoryItems.isNotEmpty()) {
                    Text("Link Recipe Stock Deduction (Optional)", style = MaterialTheme.typography.labelMedium)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        item {
                            FilterChip(
                                selected = selectedInvId == null,
                                onClick = { selectedInvId = null },
                                label = { Text("None") }
                            )
                        }
                        items(inventoryItems, key = { it.id }) { inv ->
                            FilterChip(
                                selected = selectedInvId == inv.id,
                                onClick = { selectedInvId = inv.id },
                                label = { Text("${inv.name} (${inv.unit})") }
                            )
                        }
                    }
                    if (selectedInvId != null) {
                        OutlinedTextField(
                            value = recipeQty,
                            onValueChange = { recipeQty = it },
                            label = { Text("Qty consumed per unit sold") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val p = price.toDoubleOrNull() ?: 0.0
                    if (name.isNotBlank() && p > 0.0) {
                        onAdd(
                            name.trim(),
                            category.trim().ifBlank { "General" },
                            station,
                            p,
                            cost.toDoubleOrNull() ?: (p * 0.35),
                            selectedInvId,
                            recipeQty.toDoubleOrNull() ?: 0.0
                        )
                    }
                },
                enabled = name.isNotBlank() && (price.toDoubleOrNull() ?: 0.0) > 0.0,
                modifier = Modifier.testTag("confirm_add_menu_item")
            ) { Text("Save Item") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
fun SplitPaymentDialog(
    order: PosOrder,
    currency: String,
    occupiedRooms: List<RoomUnit>,
    onDismiss: () -> Unit,
    onSubmitPayment: (PaymentMethod, Double, String, Boolean) -> Unit
) {
    var method by remember { mutableStateOf(PaymentMethod.CASH) }
    var amountText by remember { mutableStateOf(String.format(Locale.US, "%.2f", order.balanceDue)) }
    var mpesaRef by remember { mutableStateOf("") }
    var providerVerified by remember { mutableStateOf(false) }

    val availableMethods = remember(order.roomId, occupiedRooms) {
        if (order.roomId.isNotBlank()) {
            PaymentMethod.entries
        } else {
            PaymentMethod.entries.filter { it != PaymentMethod.ROOM_CHARGE }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Settle ${order.orderNumber}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "Total: $currency ${fmtPos(order.totalAmount)} • Paid: $currency ${fmtPos(order.paidAmount)} • Balance: $currency ${fmtPos(order.balanceDue)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(availableMethods) { m ->
                        FilterChip(
                            selected = method == m,
                            onClick = { method = m },
                            label = { Text(m.displayName) },
                            modifier = Modifier.testTag("pay_method_${m.name.lowercase()}")
                        )
                    }
                }
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it },
                    label = { Text("Tender Amount (supports split/partial)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("payment_amount_input")
                )
                if (method == PaymentMethod.MPESA) {
                    OutlinedTextField(
                        value = mpesaRef,
                        onValueChange = { mpesaRef = it.uppercase() },
                        label = { Text("M-Pesa Transaction Code (Required)") },
                        placeholder = { Text("e.g. SK92X81MNP") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("mpesa_reference_input")
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(
                            checked = providerVerified,
                            onCheckedChange = { providerVerified = it }
                        )
                        Text(
                            if (providerVerified) "Provider API Verified" else "Manual Unverified Entry",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                    InnkeeperStatusBadge(
                        label = if (providerVerified) "PROVIDER_VERIFIED" else "MANUAL_UNVERIFIED",
                        tone = if (providerVerified) StatusTone.SUCCESS else StatusTone.WARNING,
                        icon = if (providerVerified) Icons.Outlined.Verified else null
                    )
                }
            }
        },
        confirmButton = {
            val amt = amountText.toDoubleOrNull() ?: 0.0
            val refValid = method != PaymentMethod.MPESA || mpesaRef.trim().length >= 4
            Button(
                onClick = {
                    if (amt > 0.0 && refValid) {
                        onSubmitPayment(method, amt, mpesaRef.trim(), providerVerified)
                    }
                },
                enabled = amt > 0.0 && refValid,
                modifier = Modifier.testTag("confirm_payment_button")
            ) { Text("Record Tender") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
fun ReverseOrderDialog(
    order: PosOrder,
    onDismiss: () -> Unit,
    onConfirmReverse: (String) -> Unit
) {
    var reason by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Reverse ${order.orderNumber} (Audited)") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "Completed orders are never deleted. Reversal preserves the original record and writes an immutable audit event.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = reason,
                    onValueChange = { reason = it },
                    label = { Text("Reversal Reason (Required)") },
                    modifier = Modifier.fillMaxWidth().testTag("reversal_reason_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { if (reason.isNotBlank()) onConfirmReverse(reason.trim()) },
                enabled = reason.isNotBlank(),
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                modifier = Modifier.testTag("confirm_reverse_order")
            ) { Text("Confirm Reversal") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
fun ReceiptPreviewDialog(
    title: String,
    formattedText: String,
    onDismiss: () -> Unit,
    onSendToBluetooth: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant,
                shape = MaterialTheme.shapes.small
            ) {
                Text(
                    text = formattedText,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 11.sp,
                    lineHeight = 15.sp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(12.dp)
                )
            }
        },
        confirmButton = {
            Button(
                onClick = onSendToBluetooth,
                modifier = Modifier.testTag("print_bluetooth_receipt_button")
            ) {
                Icon(Icons.Outlined.Print, null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Print BT")
            }
        },
        dismissButton = {
            OutlinedButton(onClick = onDismiss) { Text("Close") }
        }
    )
}

internal fun fmtPos(v: Double): String = String.format(Locale.US, "%,.2f", v)

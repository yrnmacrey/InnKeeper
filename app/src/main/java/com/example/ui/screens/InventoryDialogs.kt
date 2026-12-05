package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.InventoryItem
import com.example.data.MovementType
import com.example.data.PurchaseRequest
import com.example.data.Supplier
import kotlin.math.abs

@Composable
fun AddInventoryItemDialog(
    currency: String,
    onDismiss: () -> Unit,
    onCreate: (String, String, String, String, Double, Double, Double, Double, Double, String) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var dept by remember { mutableStateOf("Kitchen") }
    var location by remember { mutableStateOf("Dry Store") }
    var unit by remember { mutableStateOf("kg") }
    var opening by remember { mutableStateOf("10") }
    var minLevel by remember { mutableStateOf("5") }
    var maxCap by remember { mutableStateOf("40") }
    var dailyUsage by remember { mutableStateOf("2") }
    var unitCost by remember { mutableStateOf("350") }
    var expiry by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add Stock SKU & Location") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Item Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("inv_name_input")
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = dept, onValueChange = { dept = it }, label = { Text("Dept") }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = location, onValueChange = { location = it }, label = { Text("Storage Location") }, singleLine = true, modifier = Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = unit, onValueChange = { unit = it }, label = { Text("Unit") }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(
                        value = unitCost,
                        onValueChange = { unitCost = it },
                        label = { Text("Cost ($currency)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = opening,
                        onValueChange = { opening = it },
                        label = { Text("Opening") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = minLevel,
                        onValueChange = { minLevel = it },
                        label = { Text("Min Alert") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = maxCap,
                        onValueChange = { maxCap = it },
                        label = { Text("Max Cap") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = dailyUsage,
                        onValueChange = { dailyUsage = it },
                        label = { Text("Daily Use") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                OutlinedTextField(
                    value = expiry,
                    onValueChange = { expiry = it },
                    label = { Text("Expiry Date (optional YYYY-MM-DD)") },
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
                            name.trim(), dept.trim(), location.trim(), unit.trim().ifBlank { "units" },
                            opening.toDoubleOrNull() ?: 0.0, minLevel.toDoubleOrNull() ?: 1.0,
                            maxCap.toDoubleOrNull() ?: 50.0, dailyUsage.toDoubleOrNull() ?: 1.0,
                            unitCost.toDoubleOrNull() ?: 0.0, expiry.trim()
                        )
                    }
                },
                enabled = name.isNotBlank(),
                modifier = Modifier.testTag("confirm_add_inventory")
            ) { Text("Save SKU") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
fun StockMovementDialog(
    item: InventoryItem,
    onDismiss: () -> Unit,
    onSubmit: (MovementType, Double, String) -> Unit
) {
    val allowedTypes = listOf(
        MovementType.PHYSICAL_COUNT_ADJUSTMENT,
        MovementType.WASTAGE,
        MovementType.DAMAGE,
        MovementType.EXPIRY,
        MovementType.TRANSFER_OUT,
        MovementType.TRANSFER_IN
    )
    var type by remember { mutableStateOf(MovementType.PHYSICAL_COUNT_ADJUSTMENT) }
    var qtyInput by remember { mutableStateOf("") }
    var reason by remember { mutableStateOf("") }

    val qtyVal = qtyInput.toDoubleOrNull() ?: 0.0
    val variance = qtyVal - item.currentStock

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Stock Movement • ${item.name}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "Location: ${item.storageLocation} • Theoretical Balance: ${item.currentStock} ${item.unit}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(allowedTypes) { t ->
                        FilterChip(
                            selected = type == t,
                            onClick = { type = t },
                            label = { Text(t.displayName) }
                        )
                    }
                }
                OutlinedTextField(
                    value = qtyInput,
                    onValueChange = { qtyInput = it },
                    label = {
                        Text(if (type == MovementType.PHYSICAL_COUNT_ADJUSTMENT) "Actual Physical Count (${item.unit})" else "Quantity (${item.unit})")
                    },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("movement_qty_input")
                )
                if (type == MovementType.PHYSICAL_COUNT_ADJUSTMENT && qtyInput.isNotBlank()) {
                    Text(
                        "Computed Variance: ${if (variance >= 0) "+" else ""}${String.format("%.2f", variance)} ${item.unit} (${if (abs(variance) < 0.01) "Matched" else "Discrepancy"})",
                        style = MaterialTheme.typography.labelMedium,
                        color = if (abs(variance) < 0.01) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
                    )
                }
                OutlinedTextField(
                    value = reason,
                    onValueChange = { reason = it },
                    label = { Text("Reason / Destination / Reference") },
                    modifier = Modifier.fillMaxWidth().testTag("movement_reason_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (qtyInput.isNotBlank() && reason.isNotBlank()) {
                        onSubmit(type, qtyVal, reason.trim())
                    }
                },
                enabled = qtyInput.isNotBlank() && reason.isNotBlank(),
                modifier = Modifier.testTag("confirm_stock_movement")
            ) { Text("Post Movement") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
fun PurchaseRequestDialog(
    suppliers: List<Supplier>,
    prefilledItem: InventoryItem?,
    currency: String,
    onDismiss: () -> Unit,
    onSubmit: (Supplier?, InventoryItem?, String, String, Double, Double, Double) -> Unit
) {
    var selectedSupplier by remember { mutableStateOf(suppliers.firstOrNull()) }
    var itemName by remember { mutableStateOf(prefilledItem?.name ?: "") }
    var location by remember { mutableStateOf(prefilledItem?.storageLocation ?: "Main Store") }
    var qty by remember { mutableStateOf(prefilledItem?.suggestedReorderQty?.takeIf { it > 0 }?.toInt()?.toString() ?: "10") }
    var estCost by remember { mutableStateOf(prefilledItem?.unitCost?.takeIf { it > 0 }?.toString() ?: "500") }
    var budgetLimit by remember { mutableStateOf("25000") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Request Purchase Order") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("Select Supplier", style = MaterialTheme.typography.labelMedium)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(suppliers, key = { it.id }) { sup ->
                        FilterChip(
                            selected = selectedSupplier?.id == sup.id,
                            onClick = { selectedSupplier = sup },
                            label = { Text(sup.name) }
                        )
                    }
                }
                OutlinedTextField(
                    value = itemName,
                    onValueChange = { itemName = it },
                    label = { Text("Item Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("pr_item_name_input")
                )
                OutlinedTextField(
                    value = location,
                    onValueChange = { location = it },
                    label = { Text("Receiving Storage Location") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = qty,
                        onValueChange = { qty = it },
                        label = { Text("Qty") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = estCost,
                        onValueChange = { estCost = it },
                        label = { Text("Est. Cost ($currency)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                OutlinedTextField(
                    value = budgetLimit,
                    onValueChange = { budgetLimit = it },
                    label = { Text("Budget Ceiling ($currency)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            val q = qty.toDoubleOrNull() ?: 0.0
            val c = estCost.toDoubleOrNull() ?: 0.0
            Button(
                onClick = {
                    if (itemName.isNotBlank() && q > 0.0) {
                        onSubmit(selectedSupplier, prefilledItem, itemName.trim(), location.trim(), q, c, budgetLimit.toDoubleOrNull() ?: 0.0)
                    }
                },
                enabled = itemName.isNotBlank() && q > 0.0,
                modifier = Modifier.testTag("confirm_purchase_request")
            ) { Text("Submit Request") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
fun ReceivePurchaseDialog(
    pr: PurchaseRequest,
    currency: String,
    onDismiss: () -> Unit,
    onReceive: (Double, Double, String, String, String) -> Unit
) {
    var actualQty by remember { mutableStateOf(pr.requestedQty.toString()) }
    var actualCost by remember { mutableStateOf(pr.estimatedUnitCost.toString()) }
    var invoice by remember { mutableStateOf("") }
    var batch by remember { mutableStateOf("B-${(100..999).random()}") }
    var expiry by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Receive Actual Delivered Qty") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "${pr.itemName} • Requested: ${pr.requestedQty} @ $currency ${pr.estimatedUnitCost}. Record actual delivered quantity; never assume full arrival.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = actualQty,
                        onValueChange = { actualQty = it },
                        label = { Text("Actual Qty") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("receive_actual_qty_input")
                    )
                    OutlinedTextField(
                        value = actualCost,
                        onValueChange = { actualCost = it },
                        label = { Text("Unit Cost") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                OutlinedTextField(
                    value = invoice,
                    onValueChange = { invoice = it },
                    label = { Text("Supplier Invoice / Receipt #") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("receive_invoice_input")
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = batch, onValueChange = { batch = it }, label = { Text("Batch #") }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = expiry, onValueChange = { expiry = it }, label = { Text("Expiry Date") }, singleLine = true, modifier = Modifier.weight(1f))
                }
            }
        },
        confirmButton = {
            val q = actualQty.toDoubleOrNull() ?: 0.0
            val c = actualCost.toDoubleOrNull() ?: pr.estimatedUnitCost
            Button(
                onClick = { if (q > 0.0) onReceive(q, c, invoice.trim(), batch.trim(), expiry.trim()) },
                enabled = q > 0.0,
                modifier = Modifier.testTag("confirm_receive_goods")
            ) { Text("Confirm Receipt") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

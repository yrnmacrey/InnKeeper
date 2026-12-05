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
import androidx.compose.material.icons.outlined.AccountBalance
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.LockClock
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.AuditEvent
import com.example.data.AuditSeverity
import com.example.data.Business
import com.example.data.DailyClose
import com.example.data.ExpenseCategory
import com.example.data.ExpenseRecord
import com.example.data.FinancialSummary
import com.example.data.MpesaVerificationStatus
import com.example.data.OrderStatus
import com.example.data.PaymentMethod
import com.example.data.PaymentRecord
import com.example.data.PosOrder
import com.example.data.StaffRole
import com.example.services.ReportExportHelper
import com.example.ui.components.InnkeeperCard
import com.example.ui.components.InnkeeperEmptyState
import com.example.ui.components.InnkeeperSectionHeader
import com.example.ui.components.InnkeeperStatusBadge
import com.example.ui.components.StatusTone
import java.util.Locale
import kotlin.math.abs

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ClosingAndFinanceScreen(
    business: Business?,
    activeRole: StaffRole,
    summary: FinancialSummary,
    orders: List<PosOrder>,
    payments: List<PaymentRecord>,
    expenses: List<ExpenseRecord>,
    dailyCloses: List<DailyClose>,
    auditEvents: List<AuditEvent>,
    onExecuteDailyClose: (Double, Double, String) -> Unit,
    onLogPostCloseAdjustment: (String, String) -> Unit,
    onRecordExpense: (ExpenseCategory, String, Double, PaymentMethod) -> Unit
) {
    if (business == null) {
        InnkeeperEmptyState(
            icon = Icons.Outlined.AccountBalance,
            title = "No Active Property",
            description = "Select or create a property to reconcile cash/M-Pesa, close operating days, and inspect financial reports.",
            modifier = Modifier.padding(20.dp)
        )
        return
    }

    var selectedTab by remember { mutableIntStateOf(0) }
    var showExpenseDialog by remember { mutableStateOf(false) }
    var adjustTargetClose by remember { mutableStateOf<DailyClose?>(null) }

    Column(modifier = Modifier.fillMaxSize()) {
        SecondaryTabRow(selectedTabIndex = selectedTab) {
            Tab(
                selected = selectedTab == 0,
                onClick = { selectedTab = 0 },
                text = { Text("Daily Close", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                modifier = Modifier.testTag("fin_tab_close")
            )
            Tab(
                selected = selectedTab == 1,
                onClick = { selectedTab = 1 },
                text = { Text("P&L & Exports", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                modifier = Modifier.testTag("fin_tab_pnl")
            )
            Tab(
                selected = selectedTab == 2,
                onClick = { selectedTab = 2 },
                text = { Text("Audit Trail", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                modifier = Modifier.testTag("fin_tab_audit")
            )
        }

        when (selectedTab) {
            0 -> DailyClosingTab(
                business = business,
                activeRole = activeRole,
                orders = orders,
                payments = payments,
                dailyCloses = dailyCloses,
                onExecuteDailyClose = onExecuteDailyClose,
                onOpenAdjustment = { adjustTargetClose = it }
            )
            1 -> FinancePnlTab(
                business = business,
                activeRole = activeRole,
                summary = summary,
                orders = orders,
                expenses = expenses,
                dailyCloses = dailyCloses,
                onOpenRecordExpense = { showExpenseDialog = true }
            )
            else -> AuditTrailTab(auditEvents = auditEvents)
        }
    }

    if (showExpenseDialog) {
        RecordExpenseDialog(
            currency = business.currencyCode,
            onDismiss = { showExpenseDialog = false },
            onRecord = { cat, desc, amt, method ->
                showExpenseDialog = false
                onRecordExpense(cat, desc, amt, method)
            }
        )
    }

    adjustTargetClose?.let { close ->
        PostCloseAdjustmentDialog(
            close = close,
            onDismiss = { adjustTargetClose = null },
            onSubmit = { reason ->
                adjustTargetClose = null
                onLogPostCloseAdjustment(close.operatingDay, reason)
            }
        )
    }
}

@Composable
private fun DailyClosingTab(
    business: Business,
    activeRole: StaffRole,
    orders: List<PosOrder>,
    payments: List<PaymentRecord>,
    dailyCloses: List<DailyClose>,
    onExecuteDailyClose: (Double, Double, String) -> Unit,
    onOpenAdjustment: (DailyClose) -> Unit
) {
    val cur = business.currencyCode
    val dayOrders = remember(orders, business.operatingDay) {
        orders.filter { it.operatingDay == business.operatingDay && it.status != OrderStatus.REVERSED.name }
    }
    val dayPayments = remember(payments, business.operatingDay) {
        payments.filter { it.operatingDay == business.operatingDay }
    }
    val recordedCash = dayPayments.filter { it.method == PaymentMethod.CASH.name }.sumOf { it.amount }
    val mpesaManual = dayPayments.filter {
        it.method == PaymentMethod.MPESA.name && it.verificationStatus == MpesaVerificationStatus.MANUAL_UNVERIFIED.name
    }.sumOf { it.amount }
    val mpesaVerified = dayPayments.filter {
        it.method == PaymentMethod.MPESA.name && it.verificationStatus == MpesaVerificationStatus.PROVIDER_VERIFIED.name
    }.sumOf { it.amount }
    val recordedMpesaTotal = mpesaManual + mpesaVerified
    val openOrdersCount = dayOrders.count { it.balanceDue > 0.01 }

    var physicalCashInput by remember(recordedCash) { mutableStateOf(String.format(Locale.US, "%.2f", recordedCash)) }
    var statementMpesaInput by remember(recordedMpesaTotal) { mutableStateOf(String.format(Locale.US, "%.2f", recordedMpesaTotal)) }
    var notesInput by remember { mutableStateOf("") }

    val physCash = physicalCashInput.toDoubleOrNull() ?: 0.0
    val stmtMpesa = statementMpesaInput.toDoubleOrNull() ?: 0.0
    val cashVar = physCash - recordedCash
    val mpesaVar = stmtMpesa - recordedMpesaTotal

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            InnkeeperCard(modifier = Modifier.fillMaxWidth(), highlighted = true) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    InnkeeperSectionHeader(
                        title = "Non-Destructive Daily Close",
                        subtitle = "Active Day: ${business.operatingDay} • Generates immutable snapshot & advances day"
                    )
                    Text(
                        "Recorded Sales: $cur ${fmtFin(dayOrders.sumOf { it.totalAmount })} • Open Bills: $openOrdersCount",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    HorizontalDivider()
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Recorded Cash Drawer", style = MaterialTheme.typography.bodySmall)
                        Text("$cur ${fmtFin(recordedCash)}", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold)
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("M-Pesa (Manual Unverified)", style = MaterialTheme.typography.bodySmall)
                        Text("$cur ${fmtFin(mpesaManual)}", style = MaterialTheme.typography.bodySmall)
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("M-Pesa (Provider Verified)", style = MaterialTheme.typography.bodySmall)
                        Text("$cur ${fmtFin(mpesaVerified)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                    }
                    if (activeRole.canCloseDay) {
                        OutlinedTextField(
                            value = physicalCashInput,
                            onValueChange = { physicalCashInput = it },
                            label = { Text("Actual Physical Cash Counted ($cur)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("close_physical_cash_input")
                        )
                        OutlinedTextField(
                            value = statementMpesaInput,
                            onValueChange = { statementMpesaInput = it },
                            label = { Text("M-Pesa Statement / Till Total ($cur)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("close_statement_mpesa_input")
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            InnkeeperStatusBadge(
                                label = "Cash Var: ${fmtFin(cashVar)}",
                                tone = if (abs(cashVar) < 1.0) StatusTone.SUCCESS else StatusTone.ALERT
                            )
                            InnkeeperStatusBadge(
                                label = "M-Pesa Var: ${fmtFin(mpesaVar)}",
                                tone = if (abs(mpesaVar) < 1.0) StatusTone.SUCCESS else StatusTone.WARNING
                            )
                        }
                        OutlinedTextField(
                            value = notesInput,
                            onValueChange = { notesInput = it },
                            label = { Text("Closing & Discrepancy Notes") },
                            modifier = Modifier.fillMaxWidth().testTag("close_notes_input")
                        )
                        Button(
                            onClick = {
                                onExecuteDailyClose(physCash, stmtMpesa, notesInput.trim())
                                notesInput = ""
                            },
                            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("execute_daily_close_button")
                        ) {
                            Icon(Icons.Outlined.LockClock, null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Close ${business.operatingDay} & Advance Day")
                        }
                    } else {
                        InnkeeperStatusBadge(
                            label = "Closing restricted to Owner / Manager / Accountant",
                            tone = StatusTone.INFO
                        )
                    }
                }
            }
        }

        item {
            InnkeeperSectionHeader(
                title = "Immutable Daily Close History",
                subtitle = "${dailyCloses.size} preserved snapshots (never deleted)"
            )
        }
        if (dailyCloses.isEmpty()) {
            item {
                InnkeeperEmptyState(
                    icon = Icons.Outlined.History,
                    title = "No Closed Days Yet",
                    description = "Closing an operating day locks a snapshot here while retaining all searchable transactions."
                )
            }
        } else {
            items(dailyCloses, key = { it.id }) { close ->
                InnkeeperCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Day ${close.operatingDay} -> ${close.nextOperatingDay}", style = MaterialTheme.typography.titleSmall)
                            InnkeeperStatusBadge(
                                label = "Sales: $cur ${fmtFin(close.totalSales)}",
                                tone = StatusTone.SUCCESS
                            )
                        }
                        Text(
                            "Cash: Rec ${fmtFin(close.recordedCash)} / Phys ${fmtFin(close.physicalCash)} (Var ${fmtFin(close.cashVariance)})",
                            style = MaterialTheme.typography.bodySmall
                        )
                        Text(
                            "M-Pesa: Manual ${fmtFin(close.recordedMpesaManual)} + Verified ${fmtFin(close.recordedMpesaVerified)} vs Stmt ${fmtFin(close.statementMpesa)} (Var ${fmtFin(close.mpesaVariance)})",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            "Closed by ${close.closedByName} (${close.activeRole})",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (activeRole.canCloseDay) {
                            OutlinedButton(
                                onClick = { onOpenAdjustment(close) },
                                modifier = Modifier.testTag("post_close_adjust_${close.id}")
                            ) {
                                Text("Log Post-Close Adjustment")
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FinancePnlTab(
    business: Business,
    activeRole: StaffRole,
    summary: FinancialSummary,
    orders: List<PosOrder>,
    expenses: List<ExpenseRecord>,
    dailyCloses: List<DailyClose>,
    onOpenRecordExpense: () -> Unit
) {
    val context = LocalContext.current
    val cur = business.currencyCode

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = {
                        ReportExportHelper.shareFinancialCsv(context, business, summary, orders, expenses, dailyCloses)
                    },
                    modifier = Modifier.weight(1f).testTag("export_csv_button")
                ) {
                    Icon(Icons.Outlined.Share, null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Export CSV")
                }
                Button(
                    onClick = {
                        ReportExportHelper.printFinancialPdf(context, business, summary, dailyCloses)
                    },
                    modifier = Modifier.weight(1f).testTag("export_pdf_button")
                ) {
                    Icon(Icons.Outlined.PictureAsPdf, null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Print / PDF")
                }
            }
        }

        item {
            InnkeeperCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    InnkeeperSectionHeader(
                        title = "Profit & Loss Statement ($cur)",
                        subtitle = "Scope: ${business.name} • Day ${business.operatingDay}"
                    )
                    PnlRow("Revenue (Non-reversed POS)", "$cur ${fmtFin(summary.revenue)}")
                    PnlRow("Stock Purchases (Inventory Asset)", "$cur ${fmtFin(summary.stockPurchases)}")
                    PnlRow("COGS (Opening + Purchases - Closing)", "$cur ${fmtFin(summary.cogs)}")
                    HorizontalDivider()
                    PnlRow("Gross Profit (Revenue - COGS)", "$cur ${fmtFin(summary.grossProfit)}", bold = true)
                    PnlRow("Operating Expenses", "$cur ${fmtFin(summary.operatingExpenses)}")
                    HorizontalDivider()
                    PnlRow("Net Profit (Gross - OpEx)", "$cur ${fmtFin(summary.netProfit)}", bold = true)
                    PnlRow("Cash Flow (Received - Paid)", "$cur ${fmtFin(summary.cashFlow)}", bold = true)
                }
            }
        }

        item {
            InnkeeperSectionHeader(
                title = "Recorded Expenses & Outflows",
                subtitle = "${expenses.size} entries",
                trailing = {
                    if (activeRole.canViewFinance || activeRole.canCloseDay) {
                        Button(
                            onClick = onOpenRecordExpense,
                            modifier = Modifier.testTag("record_expense_button")
                        ) { Text("+ Expense") }
                    }
                }
            )
        }
        items(expenses, key = { it.id }) { exp ->
            InnkeeperCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(exp.description, style = MaterialTheme.typography.titleSmall)
                        Text(
                            "${exp.category} • ${exp.paymentMethod} • ${exp.operatingDay} • ${exp.actorName}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Text(
                        "$cur ${fmtFin(exp.amount)}",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        }
    }
}

@Composable
private fun PnlRow(label: String, value: String, bold: Boolean = false) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(
            label,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal
        )
        Text(
            value,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = if (bold) FontWeight.Bold else FontWeight.SemiBold,
            color = if (bold) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun AuditTrailTab(auditEvents: List<AuditEvent>) {
    var query by remember { mutableStateOf("") }
    val filtered = remember(auditEvents, query) {
        val q = query.trim().lowercase()
        if (q.isEmpty()) auditEvents else auditEvents.filter {
            it.action.lowercase().contains(q) ||
                it.actorName.lowercase().contains(q) ||
                it.newValue.lowercase().contains(q) ||
                it.activeRole.lowercase().contains(q)
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            InnkeeperSectionHeader(
                title = "Immutable Append-Only Audit Trail",
                subtitle = "Records actor, active role, previous/new value & severity"
            )
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                label = { Text("Filter audit events by action, actor or role") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("audit_search_input")
            )
        }
        if (filtered.isEmpty()) {
            item {
                InnkeeperEmptyState(
                    icon = Icons.Outlined.VerifiedUser,
                    title = "No matching audit entries",
                    description = "All discounts, reversals, stock counts, reprints, approvals, and daily closes appear here."
                )
            }
        } else {
            items(filtered, key = { it.id }) { ev ->
                val tone = when (AuditSeverity.fromRaw(ev.severity)) {
                    AuditSeverity.CRITICAL -> StatusTone.ALERT
                    AuditSeverity.WARNING -> StatusTone.WARNING
                    AuditSeverity.INFO -> StatusTone.INFO
                }
                InnkeeperCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(ev.action, style = MaterialTheme.typography.titleSmall)
                            InnkeeperStatusBadge(label = ev.severity, tone = tone)
                        }
                        Text(
                            "Actor: ${ev.actorName} (${ev.activeRole})",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                        if (ev.previousValue.isNotBlank()) {
                            Text("Before: ${ev.previousValue}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        if (ev.newValue.isNotBlank()) {
                            Text("After: ${ev.newValue}", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RecordExpenseDialog(
    currency: String,
    onDismiss: () -> Unit,
    onRecord: (ExpenseCategory, String, Double, PaymentMethod) -> Unit
) {
    var category by remember { mutableStateOf(ExpenseCategory.UTILITIES) }
    var description by remember { mutableStateOf("") }
    var amount by remember { mutableStateOf("") }
    var method by remember { mutableStateOf(PaymentMethod.CASH) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Record Expense ($currency)") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(ExpenseCategory.entries) { cat ->
                        FilterChip(selected = category == cat, onClick = { category = cat }, label = { Text(cat.displayName) })
                    }
                }
                OutlinedTextField(value = description, onValueChange = { description = it }, label = { Text("Description") }, modifier = Modifier.fillMaxWidth().testTag("expense_desc_input"))
                OutlinedTextField(
                    value = amount,
                    onValueChange = { amount = it },
                    label = { Text("Amount ($currency)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("expense_amount_input")
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(listOf(PaymentMethod.CASH, PaymentMethod.MPESA, PaymentMethod.BANK_TRANSFER)) { m ->
                        FilterChip(selected = method == m, onClick = { method = m }, label = { Text(m.displayName) })
                    }
                }
            }
        },
        confirmButton = {
            val amt = amount.toDoubleOrNull() ?: 0.0
            Button(
                onClick = { if (description.isNotBlank() && amt > 0.0) onRecord(category, description.trim(), amt, method) },
                enabled = description.isNotBlank() && amt > 0.0,
                modifier = Modifier.testTag("confirm_record_expense")
            ) { Text("Save Expense") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun PostCloseAdjustmentDialog(
    close: DailyClose,
    onDismiss: () -> Unit,
    onSubmit: (String) -> Unit
) {
    var reason by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Post-Close Adjustment (${close.operatingDay})") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "Original close snapshot remains intact. Explain the correction for the immutable audit ledger.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = reason,
                    onValueChange = { reason = it },
                    label = { Text("Adjustment Details & Reason") },
                    modifier = Modifier.fillMaxWidth().testTag("post_close_reason_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { if (reason.isNotBlank()) onSubmit(reason.trim()) },
                enabled = reason.isNotBlank(),
                modifier = Modifier.testTag("confirm_post_close_adjustment")
            ) { Text("Log Audit Adjustment") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

private fun fmtFin(v: Double): String = String.format(Locale.US, "%,.2f", v)

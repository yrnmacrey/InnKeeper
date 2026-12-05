package com.example.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AiStreamChunk
import com.example.data.AppearancePreferences
import com.example.data.AuditEvent
import com.example.data.AuditSeverity
import com.example.data.Branch
import com.example.data.Business
import com.example.data.BusinessType
import com.example.data.ChatChannel
import com.example.data.ChatMessage
import com.example.data.DailyClose
import com.example.data.ExpenseCategory
import com.example.data.ExpenseRecord
import com.example.data.FinancialSummary
import com.example.data.InnkeeperAiRepository
import com.example.data.InnkeeperOperationsRepository
import com.example.data.InnkeeperRepository
import com.example.data.InventoryItem
import com.example.data.MenuItem
import com.example.data.MovementType
import com.example.data.OfflinePosQueueEntity
import com.example.data.OfflineQueueDao
import com.example.data.OrderLineItem
import com.example.data.OrderStatus
import com.example.data.PaymentMethod
import com.example.data.PaymentRecord
import com.example.data.PosOrder
import com.example.data.PrepStation
import com.example.data.PrepTicketStatus
import com.example.data.PrinterRoutingSettings
import com.example.data.PurchaseRequest
import com.example.data.RecipeComponent
import com.example.data.RoomStatus
import com.example.data.RoomUnit
import com.example.data.SamplePropertySeeder
import com.example.data.ShiftRecord
import com.example.data.StaffInvite
import com.example.data.StaffMember
import com.example.data.StaffRole
import com.example.data.StockMovement
import com.example.data.Supplier
import com.example.data.UserAccount
import com.example.services.BluetoothPrinterManager
import com.example.services.PairedPrinterDevice
import com.example.ui.theme.AppearanceMode
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale
import java.util.UUID
import kotlin.math.abs

private const val TAG = "InnkeeperVM"
private const val STOP_TIMEOUT_MS = 5000L

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

sealed interface AiChatState {
    data object Idle : AiChatState
    data object Loading : AiChatState
    data class Streaming(val text: String) : AiChatState
    data class Success(val text: String) : AiChatState
    data class Error(val message: String) : AiChatState
}

data class OperationalAlert(
    val id: String,
    val title: String,
    val detail: String,
    val severity: AuditSeverity
)

data class AiExchange(
    val question: String,
    val answer: String,
    val scopeLabel: String
)

@OptIn(ExperimentalCoroutinesApi::class)
class InnkeeperViewModel(
    private val coreRepo: InnkeeperRepository,
    private val opsRepo: InnkeeperOperationsRepository,
    private val aiRepo: InnkeeperAiRepository,
    private val prefs: AppearancePreferences,
    private val offlineDao: OfflineQueueDao,
    val printerManager: BluetoothPrinterManager,
    val currentUserId: String
) : ViewModel() {

    private val seeder = SamplePropertySeeder(coreRepo)

    private val _selectedBusinessId = MutableStateFlow<String?>(null)
    private val _selectedRoleOverride = MutableStateFlow<StaffRole?>(null)
    private val _bannerMessage = MutableStateFlow<String?>(null)
    val bannerMessage: StateFlow<String?> = _bannerMessage.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _aiState = MutableStateFlow<AiChatState>(AiChatState.Idle)
    val aiState: StateFlow<AiChatState> = _aiState.asStateFlow()

    private val _aiHistory = MutableStateFlow<List<AiExchange>>(emptyList())
    val aiHistory: StateFlow<List<AiExchange>> = _aiHistory.asStateFlow()

    private val _pairedPrinters = MutableStateFlow<List<PairedPrinterDevice>>(emptyList())
    val pairedPrinters: StateFlow<List<PairedPrinterDevice>> = _pairedPrinters.asStateFlow()

    private val _printerStatusText = MutableStateFlow("Ready (select station or preview)")
    val printerStatusText: StateFlow<String> = _printerStatusText.asStateFlow()

    val offlineMode: StateFlow<Boolean> = prefs.offlineMode
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), false)

    val printerRouting: StateFlow<PrinterRoutingSettings> = prefs.printerRouting
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), PrinterRoutingSettings())

    init {
        viewModelScope.launch {
            prefs.appearanceMode.collect { mode ->
                coreRepo.ensureUserAccount(mode.name)
            }
        }
        refreshPairedPrinters()
    }

    private fun <T> Flow<List<T>>.asUiState(label: String): StateFlow<UiState<List<T>>> =
        this.map<List<T>, UiState<List<T>>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val root = firestoreError ?: error
                Log.w(TAG, "Error observing $label", root)
                emit(UiState.Error(root.message ?: "Failed to load $label"))
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    private fun <T> Flow<List<T>>.safeListState(label: String): StateFlow<List<T>> =
        this.catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            Log.w(TAG, "Error observing $label", firestoreError ?: error)
            emit(emptyList())
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    val userAccount: StateFlow<UserAccount?> = coreRepo.observeUserAccount(currentUserId)
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            emit(null)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), null)

    val businessesState: StateFlow<UiState<List<Business>>> =
        coreRepo.observeBusinesses(currentUserId).asUiState("businesses")

    val businesses: StateFlow<List<Business>> = businessesState.map { state ->
        if (state is UiState.Success) state.data else emptyList()
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    val activeBusiness: StateFlow<Business?> = combine(
        businesses,
        _selectedBusinessId,
        userAccount
    ) { list, manualId, account ->
        val preferred = manualId ?: account?.activeBusinessId
        list.firstOrNull { it.id == preferred } ?: list.firstOrNull()
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), null)

    private fun <T> activeBusinessFlow(
        loader: (String) -> Flow<List<T>>
    ): Flow<List<T>> = activeBusiness.flatMapLatest { biz ->
        if (biz == null) flowOf(emptyList()) else loader(biz.id)
    }

    val branches: StateFlow<List<Branch>> = activeBusinessFlow { bizId ->
        coreRepo.observeBranches(bizId, currentUserId)
    }.safeListState("branches")

    val staffList: StateFlow<List<StaffMember>> = activeBusinessFlow { bizId ->
        coreRepo.observeStaff(bizId, currentUserId)
    }.safeListState("staff")

    val invites: StateFlow<List<StaffInvite>> =
        coreRepo.observeInvites(currentUserId).safeListState("invites")

    val menuItems: StateFlow<List<MenuItem>> = activeBusinessFlow { bizId ->
        opsRepo.observeMenuItems(bizId, currentUserId)
    }.safeListState("menuItems")

    val orders: StateFlow<List<PosOrder>> = activeBusinessFlow { bizId ->
        opsRepo.observeOrders(bizId, currentUserId)
    }.safeListState("orders")

    val payments: StateFlow<List<PaymentRecord>> = activeBusinessFlow { bizId ->
        opsRepo.observePayments(bizId, currentUserId)
    }.safeListState("payments")

    val inventoryItems: StateFlow<List<InventoryItem>> = activeBusinessFlow { bizId ->
        opsRepo.observeInventory(bizId, currentUserId)
    }.safeListState("inventoryItems")

    val stockMovements: StateFlow<List<StockMovement>> = activeBusinessFlow { bizId ->
        opsRepo.observeStockMovements(bizId, currentUserId)
    }.safeListState("stockMovements")

    val suppliers: StateFlow<List<Supplier>> = activeBusinessFlow { bizId ->
        opsRepo.observeSuppliers(bizId, currentUserId)
    }.safeListState("suppliers")

    val purchaseRequests: StateFlow<List<PurchaseRequest>> = activeBusinessFlow { bizId ->
        opsRepo.observePurchaseRequests(bizId, currentUserId)
    }.safeListState("purchaseRequests")

    val expenses: StateFlow<List<ExpenseRecord>> = activeBusinessFlow { bizId ->
        opsRepo.observeExpenses(bizId, currentUserId)
    }.safeListState("expenses")

    val dailyCloses: StateFlow<List<DailyClose>> = activeBusinessFlow { bizId ->
        opsRepo.observeDailyCloses(bizId, currentUserId)
    }.safeListState("dailyCloses")

    val rooms: StateFlow<List<RoomUnit>> = activeBusinessFlow { bizId ->
        opsRepo.observeRooms(bizId, currentUserId)
    }.safeListState("rooms")

    val shifts: StateFlow<List<ShiftRecord>> = activeBusinessFlow { bizId ->
        coreRepo.observeShifts(bizId, currentUserId)
    }.safeListState("shifts")

    val messages: StateFlow<List<ChatMessage>> = activeBusinessFlow { bizId ->
        coreRepo.observeMessages(bizId, currentUserId)
    }.safeListState("messages")

    val auditEvents: StateFlow<List<AuditEvent>> = activeBusinessFlow { bizId ->
        coreRepo.observeAuditEvents(bizId, currentUserId)
    }.safeListState("auditEvents")

    val offlineQueue: StateFlow<List<OfflinePosQueueEntity>> = activeBusiness.flatMapLatest { biz ->
        if (biz == null) flowOf(emptyList()) else offlineDao.observeForBusiness(biz.id)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    val currentUserStaffRecord: StateFlow<StaffMember?> = combine(
        staffList,
        activeBusiness
    ) { list, biz ->
        if (biz == null) null
        else list.firstOrNull { it.staffUid == currentUserId }
            ?: if (biz.ownerUid == currentUserId) list.firstOrNull { StaffRole.OWNER.name in it.assignedRoles } else null
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), null)

    val availableRolesForCurrentUser: StateFlow<List<StaffRole>> = combine(
        currentUserStaffRecord,
        activeBusiness
    ) { staff, biz ->
        when {
            staff != null -> staff.assignedRoles.map { StaffRole.fromRaw(it) }.distinct()
            biz?.ownerUid == currentUserId -> listOf(
                StaffRole.OWNER,
                StaffRole.BRANCH_MANAGER,
                StaffRole.CASHIER,
                StaffRole.WAITER
            )
            else -> listOf(StaffRole.WAITER)
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), listOf(StaffRole.OWNER))

    val activeRole: StateFlow<StaffRole> = combine(
        currentUserStaffRecord,
        _selectedRoleOverride,
        activeBusiness
    ) { staff, override, biz ->
        when {
            override != null -> override
            staff != null -> StaffRole.fromRaw(staff.activeRole)
            biz?.ownerUid == currentUserId -> StaffRole.OWNER
            else -> StaffRole.WAITER
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), StaffRole.OWNER)

    val financialSummary: StateFlow<FinancialSummary> = combine(
        orders,
        payments,
        expenses,
        inventoryItems,
        stockMovements
    ) { ordList, payList, expList, invList, movList ->
        val validOrders = ordList.filter { it.status != OrderStatus.REVERSED.name }
        val revenue = validOrders.sumOf { it.totalAmount }
        val stockPurchases = expList.filter { it.category == ExpenseCategory.STOCK_PURCHASE.name }.sumOf { it.amount }
        val opEx = expList.filter { it.category != ExpenseCategory.STOCK_PURCHASE.name }.sumOf { it.amount }
        val closingInv = invList.sumOf { it.currentStock * it.unitCost }
        val receiptsValue = movList.filter {
            it.movementType == MovementType.RECEIPT.name || it.movementType == MovementType.OPENING.name
        }.sumOf { abs(it.quantityDelta) * it.unitCost }
        val consumptionValue = movList.filter {
            it.movementType == MovementType.CONSUMPTION.name
        }.sumOf { abs(it.quantityDelta) * it.unitCost }
        val wastageValue = movList.filter {
            it.movementType == MovementType.WASTAGE.name ||
                it.movementType == MovementType.DAMAGE.name ||
                it.movementType == MovementType.EXPIRY.name
        }.sumOf { abs(it.quantityDelta) * it.unitCost }

        val openingInv = (closingInv + consumptionValue + wastageValue - receiptsValue).coerceAtLeast(0.0)
        val cogs = if (consumptionValue > 0.0 || wastageValue > 0.0) {
            (openingInv + stockPurchases - closingInv).coerceAtLeast(consumptionValue)
        } else {
            validOrders.sumOf { o -> o.items.sumOf { it.unitCost * it.quantity } }
        }
        val gross = revenue - cogs
        val net = gross - opEx
        val moneyIn = payList.sumOf { it.amount }
        val moneyOut = expList.sumOf { it.amount }
        FinancialSummary(
            revenue = revenue,
            stockPurchases = stockPurchases,
            openingInventoryValue = openingInv,
            closingInventoryValue = closingInv,
            wastageValue = wastageValue,
            cogs = cogs,
            grossProfit = gross,
            operatingExpenses = opEx,
            netProfit = net,
            moneyReceived = moneyIn,
            moneyPaid = moneyOut,
            cashFlow = moneyIn - moneyOut
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), FinancialSummary())

    val operationalAlerts: StateFlow<List<OperationalAlert>> = combine(
        inventoryItems,
        orders,
        dailyCloses,
        purchaseRequests,
        suppliers
    ) { inv, ord, closes, prs, sups ->
        val list = mutableListOf<OperationalAlert>()
        inv.filter { it.isLowStock }.forEach { item ->
            val days = String.format(Locale.US, "%.1f", item.estimatedDaysUntilStockout)
            list += OperationalAlert(
                id = "low_${item.id}",
                title = "Low Stock: ${item.name}",
                detail = "${item.storageLocation}: ${item.currentStock} ${item.unit} left (min ${item.minimumLevel}, ~$days days)",
                severity = if (item.currentStock <= item.minimumLevel * 0.5) AuditSeverity.CRITICAL else AuditSeverity.WARNING
            )
        }
        val reversedCount = ord.count { it.status == OrderStatus.REVERSED.name }
        if (reversedCount >= 2) {
            list += OperationalAlert(
                id = "rev_alert",
                title = "Repeated Order Reversals ($reversedCount)",
                detail = "Review audit ledger for reversal reasons and approvers.",
                severity = AuditSeverity.WARNING
            )
        }
        closes.firstOrNull()?.let { lastClose ->
            if (abs(lastClose.cashVariance) > 1.0 || abs(lastClose.mpesaVariance) > 1.0) {
                list += OperationalAlert(
                    id = "close_var_${lastClose.id}",
                    title = "Reconciliation Variance (${lastClose.operatingDay})",
                    detail = "Cash var: ${fmt(lastClose.cashVariance)} | M-Pesa var: ${fmt(lastClose.mpesaVariance)}",
                    severity = AuditSeverity.CRITICAL
                )
            }
        }
        val pendingPrs = prs.count { it.status == "REQUESTED" }
        if (pendingPrs > 0) {
            list += OperationalAlert(
                id = "pr_pending",
                title = "$pendingPrs Purchase Request(s) Awaiting Approval",
                detail = "Requires authorized approver review before goods receipt.",
                severity = AuditSeverity.INFO
            )
        }
        sups.filter { it.priceIncreaseFlagged }.forEach { sup ->
            list += OperationalAlert(
                id = "sup_${sup.id}",
                title = "Supplier Price Increase Flagged",
                detail = "${sup.name} exceeded prior estimated unit cost by >10%.",
                severity = AuditSeverity.WARNING
            )
        }
        list
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    fun clearBanner() {
        _bannerMessage.value = null
    }

    fun selectBusiness(businessId: String) {
        _selectedBusinessId.value = businessId
        _selectedRoleOverride.value = null
        viewModelScope.launch {
            coreRepo.updateUserPreferences(activeBusinessId = businessId)
        }
    }

    fun switchActiveRole(role: StaffRole) {
        val biz = activeBusiness.value ?: return
        val staff = currentUserStaffRecord.value
        _selectedRoleOverride.value = role
        viewModelScope.launch {
            coreRepo.updateUserPreferences(activeRole = role.name)
            if (staff != null && role.name in staff.assignedRoles) {
                coreRepo.switchStaffActiveRole(biz, staff, role)
            }
            _bannerMessage.value = "Active role switched to ${role.displayName}"
        }
    }

    fun updateAppearanceMode(mode: AppearanceMode) {
        viewModelScope.launch {
            prefs.setAppearanceMode(mode)
            coreRepo.updateUserPreferences(appearanceMode = mode.name)
        }
    }

    fun setOfflineMode(enabled: Boolean) {
        viewModelScope.launch {
            prefs.setOfflineMode(enabled)
            _bannerMessage.value = if (enabled) {
                "Offline POS Queue enabled — orders queue locally in Room until synced."
            } else {
                "Online live sync active."
            }
        }
    }

    fun initializeStarterProperty() {
        runAction("Loaded Savanna Crest Lodge & Bistro starter property") {
            val res = seeder.seedHospitalityStarterPortfolio()
            res.onSuccess { newId -> _selectedBusinessId.value = newId }
            res.map {}
        }
    }

    fun createBusiness(
        name: String,
        type: BusinessType,
        currency: String,
        taxRate: Double,
        branchName: String,
        phone: String,
        address: String
    ) {
        runAction("Created property $name") {
            val res = coreRepo.createBusiness(
                name = name,
                businessType = type,
                currencyCode = currency,
                taxRatePercent = taxRate,
                operatingDay = "2026-12-05",
                branchName = branchName,
                phone = phone,
                address = address
            )
            res.onSuccess { newId -> _selectedBusinessId.value = newId }
            res.map {}
        }
    }

    fun createMenuItem(
        name: String,
        category: String,
        station: PrepStation,
        price: Double,
        unitCost: Double,
        recipeInvId: String?,
        recipeQty: Double
    ) {
        val biz = activeBusiness.value ?: return
        val inv = inventoryItems.value.firstOrNull { it.id == recipeInvId }
        val comps = if (inv != null && recipeQty > 0.0) {
            listOf(RecipeComponent(inv.id, inv.name, recipeQty))
        } else emptyList()
        runAction("Added menu item $name") {
            opsRepo.createMenuItem(biz, name, category, station, price, unitCost, comps)
        }
    }

    fun submitPosOrder(
        tableOrRoom: String,
        roomId: String,
        items: List<OrderLineItem>,
        discountAmount: Double,
        notes: String
    ) {
        val biz = activeBusiness.value ?: return
        val role = activeRole.value
        if (offlineMode.value) {
            viewModelScope.launch {
                val idempotencyKey = "OFF-${UUID.randomUUID().toString().take(8).uppercase()}"
                val orderNo = "ORD-${(1000..9999).random()}"
                val receiptNo = "RCP-${(1000..9999).random()}"
                val json = JSONObject().apply {
                    put("tableOrRoom", tableOrRoom)
                    put("roomId", roomId)
                    put("discountAmount", discountAmount)
                    put("notes", notes)
                    put("orderNumber", orderNo)
                    put("receiptNumber", receiptNo)
                    put("items", JSONArray(items.map {
                        JSONObject().apply {
                            put("menuItemId", it.menuItemId)
                            put("name", it.name)
                            put("prepStation", it.prepStation)
                            put("quantity", it.quantity)
                            put("unitPrice", it.unitPrice)
                            put("unitCost", it.unitCost)
                            put("modifierNote", it.modifierNote)
                        }
                    }))
                }.toString()
                offlineDao.insertIfAbsent(
                    OfflinePosQueueEntity(
                        idempotencyKey = idempotencyKey,
                        businessId = biz.id,
                        operationType = "ORDER",
                        summary = "$orderNo ($tableOrRoom) • ${items.sumOf { it.quantity }} items",
                        payloadJson = json,
                        syncStatus = "PENDING"
                    )
                )
                _bannerMessage.value = "Queued offline ($idempotencyKey) — tap Sync when online."
            }
            return
        }

        runAction("Order routed to Kitchen/Bar") {
            opsRepo.createPosOrder(
                business = biz,
                tableOrRoom = tableOrRoom,
                roomId = roomId,
                items = items,
                discountAmount = discountAmount,
                notes = notes,
                actorRole = role,
                menuCatalog = menuItems.value,
                inventoryList = inventoryItems.value
            ).map {}
        }
    }

    fun syncOfflineQueue() {
        val biz = activeBusiness.value ?: return
        viewModelScope.launch {
            _isBusy.value = true
            var synced = 0
            val pending = offlineDao.getPendingForBusiness(biz.id)
            for (entry in pending) {
                try {
                    val obj = JSONObject(entry.payloadJson)
                    val arr = obj.getJSONArray("items")
                    val items = (0 until arr.length()).map { idx ->
                        val it = arr.getJSONObject(idx)
                        OrderLineItem(
                            menuItemId = it.getString("menuItemId"),
                            name = it.getString("name"),
                            prepStation = it.getString("prepStation"),
                            quantity = it.getLong("quantity"),
                            unitPrice = it.getDouble("unitPrice"),
                            unitCost = it.getDouble("unitCost"),
                            modifierNote = it.optString("modifierNote", "")
                        )
                    }
                    val orderNo = obj.getString("orderNumber")
                    val alreadyExists = orders.value.any { it.orderNumber == orderNo }
                    if (alreadyExists) {
                        offlineDao.updateStatus(entry.idempotencyKey, "CONFLICT", "Duplicate $orderNo prevented")
                        continue
                    }
                    val res = opsRepo.createPosOrder(
                        business = biz,
                        tableOrRoom = obj.optString("tableOrRoom", "Counter"),
                        roomId = obj.optString("roomId", ""),
                        items = items,
                        discountAmount = obj.optDouble("discountAmount", 0.0),
                        notes = obj.optString("notes", ""),
                        actorRole = activeRole.value,
                        menuCatalog = menuItems.value,
                        inventoryList = inventoryItems.value,
                        orderNumberOverride = orderNo,
                        receiptNumberOverride = obj.getString("receiptNumber")
                    )
                    if (res.isSuccess) {
                        offlineDao.updateStatus(entry.idempotencyKey, "SYNCED")
                        synced++
                    } else {
                        offlineDao.updateStatus(entry.idempotencyKey, "CONFLICT", res.exceptionOrNull()?.message ?: "Sync failed")
                    }
                } catch (e: Exception) {
                    offlineDao.updateStatus(entry.idempotencyKey, "CONFLICT", e.message ?: "Parse error")
                }
            }
            _isBusy.value = false
            _bannerMessage.value = "Synced $synced offline queued operation(s)."
        }
    }

    fun clearSyncedOfflineQueue() {
        val biz = activeBusiness.value ?: return
        viewModelScope.launch { offlineDao.clearSynced(biz.id) }
    }

    fun updatePrepStatus(order: PosOrder, station: PrepStation, nextStatus: PrepTicketStatus) {
        val biz = activeBusiness.value ?: return
        runAction("${station.displayName} ticket updated -> ${nextStatus.displayName}") {
            opsRepo.updatePrepStatus(biz, order, station, nextStatus)
        }
    }

    fun recordPayment(
        order: PosOrder,
        method: PaymentMethod,
        amount: Double,
        referenceCode: String,
        providerVerified: Boolean
    ) {
        val biz = activeBusiness.value ?: return
        runAction("Payment recorded (${method.displayName})") {
            opsRepo.recordOrderPayment(
                business = biz,
                order = order,
                method = method,
                amount = amount,
                referenceCode = referenceCode,
                isProviderVerified = providerVerified,
                actorRole = activeRole.value
            )
        }
    }

    fun reverseOrder(order: PosOrder, reason: String) {
        val biz = activeBusiness.value ?: return
        runAction("Order ${order.orderNumber} reversed with audit record") {
            opsRepo.reverseOrderNonDestructively(biz, order, reason, activeRole.value)
        }
    }

    fun reprintOrderReceipt(order: PosOrder, onFormattedReady: (String) -> Unit) {
        val biz = activeBusiness.value ?: return
        val orderPayments = payments.value.filter { it.orderId == order.id }
        val text = printerManager.formatCustomerReceipt(
            business = biz,
            order = order,
            payments = orderPayments,
            paperWidthMm = printerRouting.value.paperWidthMm,
            duplicateReprint = order.paidAmount > 0.0 || order.reprintCount > 0L
        )
        runAction("Receipt ${order.receiptNumber} marked DUPLICATE & audited") {
            val res = opsRepo.recordReceiptReprint(biz, order, activeRole.value)
            if (res.isSuccess) {
                onFormattedReady(text)
            }
            res
        }
    }

    fun addInventoryItem(
        name: String,
        department: String,
        location: String,
        unit: String,
        openingStock: Double,
        minLevel: Double,
        maxCap: Double,
        dailyUsage: Double,
        unitCost: Double,
        expiryDate: String
    ) {
        val biz = activeBusiness.value ?: return
        runAction("Stock SKU $name added to $location") {
            opsRepo.createInventoryItem(
                biz, name, department, location, unit, openingStock, minLevel, maxCap, dailyUsage, unitCost, expiryDate, activeRole.value
            )
        }
    }

    fun adjustInventory(item: InventoryItem, type: MovementType, qtyOrCount: Double, reason: String) {
        val biz = activeBusiness.value ?: return
        runAction("${type.displayName} posted for ${item.name}") {
            opsRepo.recordStockAdjustmentOrCount(biz, item, type, qtyOrCount, reason, activeRole.value)
        }
    }

    fun requestPurchase(
        supplier: Supplier?,
        inventoryItem: InventoryItem?,
        itemName: String,
        storageLocation: String,
        qty: Double,
        estCost: Double,
        budgetLimit: Double
    ) {
        val biz = activeBusiness.value ?: return
        runAction("Purchase request submitted for $itemName") {
            opsRepo.createPurchaseRequest(
                business = biz,
                supplierId = supplier?.id ?: "",
                supplierName = supplier?.name ?: "Open Market",
                inventoryItemId = inventoryItem?.id ?: "",
                itemName = itemName,
                storageLocation = storageLocation,
                requestedQty = qty,
                estimatedUnitCost = estCost,
                budgetLimit = budgetLimit,
                actorRole = activeRole.value
            )
        }
    }

    fun decidePurchase(pr: PurchaseRequest, approve: Boolean) {
        val biz = activeBusiness.value ?: return
        runAction(if (approve) "Purchase approved" else "Purchase rejected") {
            opsRepo.approveOrRejectPurchase(biz, pr, approve, activeRole.value)
        }
    }

    fun receivePurchase(
        pr: PurchaseRequest,
        actualQty: Double,
        actualUnitCost: Double,
        invoiceNumber: String,
        batchNumber: String,
        expiryDate: String
    ) {
        val biz = activeBusiness.value ?: return
        val inv = inventoryItems.value.firstOrNull { it.id == pr.inventoryItemId }
        runAction("Goods received ($actualQty units) & ledger updated") {
            opsRepo.receivePurchaseGoods(
                biz, pr, actualQty, actualUnitCost, invoiceNumber, batchNumber, expiryDate, inv, activeRole.value
            )
        }
    }

    fun addSupplier(name: String, phone: String, terms: String) {
        val biz = activeBusiness.value ?: return
        runAction("Supplier $name saved") {
            opsRepo.createSupplier(biz, name, phone, terms)
        }
    }

    fun recordExpense(category: ExpenseCategory, description: String, amount: Double, method: PaymentMethod) {
        val biz = activeBusiness.value ?: return
        runAction("Expense recorded (${category.displayName})") {
            opsRepo.recordExpense(biz, category, description, amount, method, activeRole.value)
        }
    }

    fun executeDailyClose(physicalCash: Double, statementMpesa: Double, notes: String) {
        val biz = activeBusiness.value ?: return
        runAction("Day ${biz.operatingDay} closed non-destructively") {
            opsRepo.performDailyClose(
                business = biz,
                orders = orders.value,
                payments = payments.value,
                expenses = expenses.value,
                physicalCashCounted = physicalCash,
                mpesaStatementTotal = statementMpesa,
                notes = notes,
                actorRole = activeRole.value
            ).map {}
        }
    }

    fun logPostCloseAdjustment(day: String, reason: String) {
        val biz = activeBusiness.value ?: return
        runAction("Post-close adjustment logged to immutable audit trail") {
            coreRepo.recordAuditEvent(
                businessId = biz.id,
                ownerUid = biz.ownerUid,
                memberUids = biz.memberUids,
                activeRole = activeRole.value.name,
                action = "POST_CLOSE_ADJUSTMENT",
                previousValue = "Closed snapshot $day preserved untouched",
                newValue = reason.trim(),
                severity = AuditSeverity.WARNING
            )
        }
    }

    fun saveRoom(
        roomId: String?,
        roomNumber: String,
        roomType: String,
        nightlyRate: Double,
        status: RoomStatus,
        guestName: String,
        folioBalance: Double,
        housekeeper: String,
        maintenanceNote: String
    ) {
        val biz = activeBusiness.value ?: return
        runAction("Room $roomNumber updated") {
            opsRepo.createOrUpdateRoom(
                biz, roomId, roomNumber, roomType, nightlyRate, status, guestName, folioBalance, housekeeper, maintenanceNote, activeRole.value
            )
        }
    }

    fun addStaff(name: String, email: String, roles: List<StaffRole>, maxDiscount: Double, canApprove: Boolean, canClose: Boolean) {
        val biz = activeBusiness.value ?: return
        runAction("Staff profile created for $name") {
            coreRepo.addStaffMember(biz, name, email, roles, maxDiscount, canApprove, canClose, activeRole.value)
        }
    }

    fun toggleClock(staff: StaffMember, openingCash: Double, handoverTo: String, issuesNote: String) {
        val biz = activeBusiness.value ?: return
        runAction(if (staff.clockedIn) "Shift handed over" else "Clocked in") {
            coreRepo.toggleStaffClock(biz, staff, activeRole.value, openingCash, handoverTo, issuesNote)
        }
    }

    fun createInvite(email: String, roles: List<StaffRole>, onTokenCreated: (String) -> Unit) {
        val biz = activeBusiness.value ?: return
        runAction("Single-use staff invite created") {
            val res = coreRepo.createStaffInvite(biz, email, roles, activeRole.value)
            res.onSuccess { token -> onTokenCreated(token) }
            res.map {}
        }
    }

    fun revokeInvite(inviteId: String) {
        runAction("Invite revoked") { coreRepo.revokeInvite(inviteId) }
    }

    fun redeemInviteToken(token: String) {
        runAction("Joined business via invite token") {
            coreRepo.acceptInviteToken(token).map {}
        }
    }

    fun sendChat(
        channel: ChatChannel,
        body: String,
        linkedType: String = "",
        linkedId: String = "",
        linkedSummary: String = "",
        requestsFormalApproval: Boolean = false
    ) {
        val biz = activeBusiness.value ?: return
        runAction("Message posted") {
            coreRepo.sendChatMessage(biz, channel, activeRole.value, body, linkedType, linkedId, linkedSummary, requestsFormalApproval)
        }
    }

    fun resolveChatApproval(message: ChatMessage, approved: Boolean) {
        val biz = activeBusiness.value ?: return
        runAction(if (approved) "Formal approval recorded" else "Formal rejection recorded") {
            coreRepo.resolveChatApproval(biz, message, approved, activeRole.value)
        }
    }

    fun refreshPairedPrinters() {
        _pairedPrinters.value = printerManager.getPairedPrinters()
    }

    fun assignPrinter(station: String, device: PairedPrinterDevice) {
        viewModelScope.launch {
            prefs.assignPrinter(station, device.address, device.name)
            _printerStatusText.value = "$station routed to ${device.name}"
        }
    }

    fun setPaperWidth(mm: Int) {
        viewModelScope.launch {
            prefs.setPaperWidth(mm)
            _printerStatusText.value = "Thermal paper width set to ${mm}mm"
        }
    }

    fun testPrintStation(station: String) {
        val bizName = activeBusiness.value?.name ?: "Innkeeper"
        val routing = printerRouting.value
        val addr = when (station) {
            "CASHIER" -> routing.cashierPrinterAddress
            "KITCHEN" -> routing.kitchenPrinterAddress
            else -> routing.barPrinterAddress
        }
        val ticket = printerManager.formatTestPrint(bizName, station, routing.paperWidthMm)
        viewModelScope.launch {
            val res = printerManager.printTextOverBluetooth(addr, ticket)
            _printerStatusText.value = res.getOrElse { it.message ?: "Bluetooth print unavailable" }
            _bannerMessage.value = _printerStatusText.value
        }
    }

    fun printFormattedTicketToStation(station: String, formattedText: String) {
        val routing = printerRouting.value
        val addr = when (station) {
            "CASHIER" -> routing.cashierPrinterAddress
            "KITCHEN" -> routing.kitchenPrinterAddress
            else -> routing.barPrinterAddress
        }
        viewModelScope.launch {
            val res = printerManager.printTextOverBluetooth(addr, formattedText)
            _printerStatusText.value = res.getOrElse { it.message ?: "Print preview ready (no BT printer connected)" }
            _bannerMessage.value = _printerStatusText.value
        }
    }

    fun askAiAssistant(question: String) {
        val cleanQ = question.trim()
        if (cleanQ.isEmpty()) return
        val biz = activeBusiness.value
        val scopeLabel = if (biz != null) {
            "${biz.name} • Operating Day ${biz.operatingDay} • Role: ${activeRole.value.displayName}"
        } else {
            "Portfolio Overview • No active property selected"
        }

        val snapshotContext = buildAuthorizedContextSnapshot(biz)

        viewModelScope.launch {
            _aiState.value = AiChatState.Loading
            try {
                var finalAnswer = ""
                aiRepo.askGroundedQuestion(cleanQ, snapshotContext).collect { chunk ->
                    when (chunk) {
                        is AiStreamChunk.Delta -> _aiState.value = AiChatState.Streaming(chunk.accumulatedText)
                        is AiStreamChunk.Completed -> finalAnswer = chunk.finalText
                    }
                }
                _aiState.value = AiChatState.Success(finalAnswer)
                _aiHistory.value = listOf(AiExchange(cleanQ, finalAnswer, scopeLabel)) + _aiHistory.value
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "AI timed out", e)
                _aiState.value = AiChatState.Error("AI request timed out. Please try again.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "AI request failed", e)
                _aiState.value = AiChatState.Error(e.localizedMessage ?: "AI query failed.")
            }
        }
    }

    private fun buildAuthorizedContextSnapshot(biz: Business?): String {
        if (biz == null) {
            return "Portfolio has ${businesses.value.size} businesses. No property is currently selected."
        }
        val cur = biz.currencyCode
        val sum = financialSummary.value
        val validOrders = orders.value.filter { it.status != OrderStatus.REVERSED.name }
        val waiterTotals = validOrders.groupBy { it.waiterName.ifBlank { "Staff" } }
            .mapValues { (_, list) -> list.sumOf { it.totalAmount } }
            .entries.sortedByDescending { it.value }
            .joinToString("; ") { "${it.key}: $cur ${fmt(it.value)}" }

        val topProducts = validOrders.flatMap { it.items }
            .groupBy { it.name }
            .mapValues { (_, list) -> list.sumOf { it.quantity } }
            .entries.sortedByDescending { it.value }
            .take(8)
            .joinToString("; ") { "${it.key}: ${it.value} sold" }

        val wastageByDept = stockMovements.value
            .filter { it.movementType in listOf("WASTAGE", "DAMAGE", "EXPIRY") }
            .groupBy { it.storageLocation.ifBlank { "General" } }
            .mapValues { (_, list) -> list.sumOf { abs(it.quantityDelta) * it.unitCost } }
            .entries.joinToString("; ") { "${it.key}: $cur ${fmt(it.value)}" }

        val portfolioList = businesses.value.joinToString("; ") {
            "${it.name} (${it.businessType}, Day ${it.operatingDay}, ${it.currencyCode})"
        }

        return """
            SCOPE:
            - Active Property: ${biz.name} (${biz.businessType})
            - Current Operating Day: ${biz.operatingDay}
            - Currency: $cur
            - Viewer Role: ${activeRole.value.displayName}
            - Portfolio Properties (${businesses.value.size}): $portfolioList

            FINANCIALS (Current Property Cumulative Records):
            - Revenue: $cur ${fmt(sum.revenue)} across ${validOrders.size} valid orders
            - Stock Purchases: $cur ${fmt(sum.stockPurchases)}
            - Closing Inventory Value: $cur ${fmt(sum.closingInventoryValue)}
            - COGS: $cur ${fmt(sum.cogs)}
            - Gross Profit: $cur ${fmt(sum.grossProfit)}
            - Operating Expenses: $cur ${fmt(sum.operatingExpenses)}
            - Net Profit: $cur ${fmt(sum.netProfit)}
            - Cash Flow (In - Out): $cur ${fmt(sum.cashFlow)}

            SALES & PRODUCT RANKINGS:
            - Sales by Staff: ${waiterTotals.ifBlank { "No orders yet" }}
            - Fastest-Selling Products: ${topProducts.ifBlank { "No items sold yet" }}

            INVENTORY, WASTAGE & CLOSING:
            - Low-Stock Items (${inventoryItems.value.count { it.isLowStock }}): ${inventoryItems.value.filter { it.isLowStock }.joinToString("; ") { "${it.name} (${it.currentStock}/${it.minimumLevel} ${it.unit} @ ${it.storageLocation})" }.ifBlank { "None" }}
            - Wastage Value by Location: ${wastageByDept.ifBlank { "None recorded" }}
            - Daily Close Snapshots: ${dailyCloses.value.size} recorded
            - Payments Logged: Cash=$cur ${fmt(payments.value.filter { it.method == "CASH" }.sumOf { it.amount })}, M-Pesa Manual=$cur ${fmt(payments.value.filter { it.method == "MPESA" && it.verificationStatus == "MANUAL_UNVERIFIED" }.sumOf { it.amount })}, M-Pesa Verified=$cur ${fmt(payments.value.filter { it.method == "MPESA" && it.verificationStatus == "PROVIDER_VERIFIED" }.sumOf { it.amount })}
        """.trimIndent()
    }

    private fun runAction(successMessage: String, block: suspend () -> Result<Unit>) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = block()
            _isBusy.value = false
            res.onSuccess {
                _bannerMessage.value = successMessage
            }.onFailure { err ->
                _bannerMessage.value = err.localizedMessage ?: "Operation failed"
            }
        }
    }

    private fun fmt(v: Double): String = String.format(Locale.US, "%,.2f", v)
}

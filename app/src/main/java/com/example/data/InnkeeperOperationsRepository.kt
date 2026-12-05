package com.example.data

import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

class InnkeeperOperationsRepository(
    private val core: InnkeeperRepository,
    private val auth: FirebaseAuth = Firebase.auth
) {
    private val db: FirebaseFirestore get() = core.db

    private fun <T> safeSubcollectionFlow(
        businessId: String,
        subcollection: String,
        userId: String,
        mapper: (List<DocumentSnapshot>) -> List<T>
    ): Flow<List<T>> = flow {
        val uid = core.requireUserId()
        val path = "businesses/$businessId/$subcollection"
        emitAll(
            db.collection("businesses").document(businessId).collection(subcollection)
                .whereArrayContains("memberUids", userId)
                .snapshots()
                .map { snap -> mapper(snap.documents) }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeMenuItems(businessId: String, userId: String): Flow<List<MenuItem>> =
        safeSubcollectionFlow(businessId, "menuItems", userId) { docs ->
            docs.mapNotNull { it.toObject(MenuItem::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .sortedBy { it.name.lowercase() }
        }

    fun observeOrders(businessId: String, userId: String): Flow<List<PosOrder>> =
        safeSubcollectionFlow(businessId, "orders", userId) { docs ->
            docs.mapNotNull { it.toObject(PosOrder::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .sortedByDescending { it.createdAt?.seconds ?: 0L }
        }

    fun observePayments(businessId: String, userId: String): Flow<List<PaymentRecord>> =
        safeSubcollectionFlow(businessId, "payments", userId) { docs ->
            docs.mapNotNull { it.toObject(PaymentRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .sortedByDescending { it.createdAt?.seconds ?: 0L }
        }

    fun observeInventory(businessId: String, userId: String): Flow<List<InventoryItem>> =
        safeSubcollectionFlow(businessId, "inventoryItems", userId) { docs ->
            docs.mapNotNull { it.toObject(InventoryItem::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .sortedBy { it.name.lowercase() }
        }

    fun observeStockMovements(businessId: String, userId: String): Flow<List<StockMovement>> =
        safeSubcollectionFlow(businessId, "stockMovements", userId) { docs ->
            docs.mapNotNull { it.toObject(StockMovement::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .sortedByDescending { it.createdAt?.seconds ?: 0L }
        }

    fun observeSuppliers(businessId: String, userId: String): Flow<List<Supplier>> =
        safeSubcollectionFlow(businessId, "suppliers", userId) { docs ->
            docs.mapNotNull { it.toObject(Supplier::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .sortedBy { it.name.lowercase() }
        }

    fun observePurchaseRequests(businessId: String, userId: String): Flow<List<PurchaseRequest>> =
        safeSubcollectionFlow(businessId, "purchaseRequests", userId) { docs ->
            docs.mapNotNull { it.toObject(PurchaseRequest::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .sortedByDescending { it.createdAt?.seconds ?: 0L }
        }

    fun observeExpenses(businessId: String, userId: String): Flow<List<ExpenseRecord>> =
        safeSubcollectionFlow(businessId, "expenses", userId) { docs ->
            docs.mapNotNull { it.toObject(ExpenseRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .sortedByDescending { it.createdAt?.seconds ?: 0L }
        }

    fun observeDailyCloses(businessId: String, userId: String): Flow<List<DailyClose>> =
        safeSubcollectionFlow(businessId, "dailyCloses", userId) { docs ->
            docs.mapNotNull { it.toObject(DailyClose::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .sortedByDescending { it.operatingDay }
        }

    fun observeRooms(businessId: String, userId: String): Flow<List<RoomUnit>> =
        safeSubcollectionFlow(businessId, "rooms", userId) { docs ->
            docs.mapNotNull { it.toObject(RoomUnit::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .sortedBy { it.roomNumber }
        }

    suspend fun createMenuItem(
        business: Business,
        name: String,
        category: String,
        prepStation: PrepStation,
        price: Double,
        unitCost: Double,
        recipeComponents: List<RecipeComponent> = emptyList()
    ): Result<Unit> {
        val ref = db.collection("businesses").document(business.id).collection("menuItems").document()
        return try {
            core.requireUserId()
            val compMaps = recipeComponents.map {
                mapOf(
                    "inventoryItemId" to it.inventoryItemId,
                    "itemName" to it.itemName,
                    "quantityPerUnit" to it.quantityPerUnit
                )
            }
            ref.set(
                mapOf(
                    "businessId" to business.id,
                    "ownerUid" to business.ownerUid,
                    "memberUids" to business.memberUids,
                    "name" to name.trim().take(100),
                    "category" to category.trim().take(60),
                    "prepStation" to prepStation.name,
                    "price" to price.coerceAtLeast(0.0),
                    "unitCost" to unitCost.coerceAtLeast(0.0),
                    "recipeComponents" to compMaps,
                    "available" to true,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, ref.path)
            Result.failure(e)
        }
    }

    suspend fun createPosOrder(
        business: Business,
        tableOrRoom: String,
        roomId: String,
        items: List<OrderLineItem>,
        discountAmount: Double,
        notes: String,
        actorRole: StaffRole,
        menuCatalog: List<MenuItem>,
        inventoryList: List<InventoryItem>,
        orderNumberOverride: String? = null,
        receiptNumberOverride: String? = null
    ): Result<String> {
        val orderRef = db.collection("businesses").document(business.id).collection("orders").document()
        return try {
            val uid = core.requireUserId()
            require(items.isNotEmpty()) { "Order must contain at least one item." }

            val subtotal = items.sumOf { it.lineTotal }
            val safeDiscount = discountAmount.coerceIn(0.0, subtotal)
            val taxable = (subtotal - safeDiscount).coerceAtLeast(0.0)
            val tax = taxable * (business.taxRatePercent / 100.0)
            val total = taxable + tax

            val hasKitchen = items.any { it.prepStation == PrepStation.KITCHEN.name }
            val hasBar = items.any { it.prepStation == PrepStation.BAR.name }
            val suffix = (1000..9999).random()
            val orderNo = orderNumberOverride ?: "ORD-$suffix"
            val receiptNo = receiptNumberOverride ?: "RCP-$suffix"

            val itemMaps = items.map {
                mapOf(
                    "menuItemId" to it.menuItemId,
                    "name" to it.name,
                    "prepStation" to it.prepStation,
                    "quantity" to it.quantity,
                    "unitPrice" to it.unitPrice,
                    "unitCost" to it.unitCost,
                    "modifierNote" to it.modifierNote
                )
            }

            orderRef.set(
                mapOf(
                    "businessId" to business.id,
                    "ownerUid" to business.ownerUid,
                    "memberUids" to business.memberUids,
                    "orderNumber" to orderNo,
                    "receiptNumber" to receiptNo,
                    "operatingDay" to business.operatingDay,
                    "tableOrRoom" to tableOrRoom.trim().ifBlank { "Counter" }.take(60),
                    "roomId" to roomId.take(128),
                    "status" to OrderStatus.ENTERED.name,
                    "kitchenStatus" to if (hasKitchen) PrepTicketStatus.PENDING.name else PrepTicketStatus.NONE.name,
                    "barStatus" to if (hasBar) PrepTicketStatus.PENDING.name else PrepTicketStatus.NONE.name,
                    "items" to itemMaps,
                    "subtotal" to subtotal,
                    "discountAmount" to safeDiscount,
                    "taxAmount" to tax,
                    "totalAmount" to total,
                    "paidAmount" to 0.0,
                    "waiterUid" to uid,
                    "waiterName" to core.currentDisplayName().take(100),
                    "activeRole" to actorRole.name,
                    "reprintCount" to 0L,
                    "notes" to notes.trim().take(300),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            // Recipe/BOM automatic inventory consumption
            applyRecipeBomDeductions(
                business = business,
                orderNumber = orderNo,
                items = items,
                menuCatalog = menuCatalog,
                inventoryList = inventoryList,
                actorRole = actorRole
            )

            if (safeDiscount > 0.0) {
                core.recordAuditEvent(
                    businessId = business.id,
                    ownerUid = business.ownerUid,
                    memberUids = business.memberUids,
                    activeRole = actorRole.name,
                    action = "ORDER_DISCOUNT_APPLIED",
                    previousValue = "Subtotal $subtotal",
                    newValue = "Discount $safeDiscount on $orderNo",
                    severity = if (safeDiscount > subtotal * 0.2) AuditSeverity.WARNING else AuditSeverity.INFO
                )
            }

            Result.success(orderRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, orderRef.path)
            Result.failure(e)
        }
    }

    private suspend fun applyRecipeBomDeductions(
        business: Business,
        orderNumber: String,
        items: List<OrderLineItem>,
        menuCatalog: List<MenuItem>,
        inventoryList: List<InventoryItem>,
        actorRole: StaffRole
    ) {
        val invMap = inventoryList.associateBy { it.id }.toMutableMap()
        val menuMap = menuCatalog.associateBy { it.id }

        items.forEach { line ->
            val menu = menuMap[line.menuItemId] ?: return@forEach
            menu.recipeComponents.forEach { comp ->
                val inv = invMap[comp.inventoryItemId] ?: return@forEach
                val qtyUsed = comp.quantityPerUnit * line.quantity
                if (qtyUsed > 0.0) {
                    val newStock = (inv.currentStock - qtyUsed).coerceAtLeast(0.0)
                    invMap[inv.id] = inv.copy(currentStock = newStock)
                    db.collection("businesses").document(business.id)
                        .collection("inventoryItems").document(inv.id)
                        .update(
                            mapOf(
                                "currentStock" to newStock,
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        ).await()

                    val movRef = db.collection("businesses").document(business.id)
                        .collection("stockMovements").document()
                    movRef.set(
                        mapOf(
                            "businessId" to business.id,
                            "ownerUid" to business.ownerUid,
                            "memberUids" to business.memberUids,
                            "inventoryItemId" to inv.id,
                            "itemName" to inv.name,
                            "storageLocation" to inv.storageLocation,
                            "movementType" to MovementType.CONSUMPTION.name,
                            "quantityDelta" to -qtyUsed,
                            "unitCost" to inv.unitCost,
                            "operatingDay" to business.operatingDay,
                            "reference" to orderNumber,
                            "reason" to "BOM deduction for ${line.quantity}x ${line.name}",
                            "actorUid" to core.requireUserId(),
                            "actorName" to core.currentDisplayName().take(100),
                            "activeRole" to actorRole.name,
                            "createdAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
            }
        }
    }

    suspend fun updatePrepStatus(
        business: Business,
        order: PosOrder,
        station: PrepStation,
        newPrepStatus: PrepTicketStatus
    ): Result<Unit> {
        val path = "businesses/${business.id}/orders/${order.id}"
        return try {
            core.requireUserId()
            val updates = mutableMapOf<String, Any>("updatedAt" to FieldValue.serverTimestamp())
            if (station == PrepStation.KITCHEN) updates["kitchenStatus"] = newPrepStatus.name
            if (station == PrepStation.BAR) updates["barStatus"] = newPrepStatus.name

            val kStatus = if (station == PrepStation.KITCHEN) newPrepStatus.name else order.kitchenStatus
            val bStatus = if (station == PrepStation.BAR) newPrepStatus.name else order.barStatus
            val overallOrderStatus = when {
                order.status == OrderStatus.PAID.name || order.status == OrderStatus.REVERSED.name -> order.status
                (kStatus == PrepTicketStatus.SERVED.name || kStatus == PrepTicketStatus.NONE.name) &&
                    (bStatus == PrepTicketStatus.SERVED.name || bStatus == PrepTicketStatus.NONE.name) -> {
                    updates["servedByName"] = core.currentDisplayName().take(100)
                    OrderStatus.SERVED.name
                }
                newPrepStatus == PrepTicketStatus.PREPARING || newPrepStatus == PrepTicketStatus.READY -> OrderStatus.PREPARING.name
                else -> order.status
            }
            updates["status"] = overallOrderStatus
            db.document(path).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun recordOrderPayment(
        business: Business,
        order: PosOrder,
        method: PaymentMethod,
        amount: Double,
        referenceCode: String,
        isProviderVerified: Boolean,
        actorRole: StaffRole
    ): Result<Unit> {
        val payRef = db.collection("businesses").document(business.id).collection("payments").document()
        return try {
            val uid = core.requireUserId()
            require(amount > 0.0) { "Payment amount must be positive." }
            if (method == PaymentMethod.MPESA) {
                require(referenceCode.trim().isNotEmpty()) {
                    "M-Pesa transaction code/reference is required."
                }
            }
            val verification = when (method) {
                PaymentMethod.CASH -> MpesaVerificationStatus.CASH_DRAWER
                PaymentMethod.MPESA -> if (isProviderVerified) MpesaVerificationStatus.PROVIDER_VERIFIED else MpesaVerificationStatus.MANUAL_UNVERIFIED
                else -> MpesaVerificationStatus.PROVIDER_VERIFIED
            }

            payRef.set(
                mapOf(
                    "businessId" to business.id,
                    "ownerUid" to business.ownerUid,
                    "memberUids" to business.memberUids,
                    "orderId" to order.id,
                    "receiptNumber" to order.receiptNumber,
                    "operatingDay" to business.operatingDay,
                    "method" to method.name,
                    "amount" to amount,
                    "referenceCode" to referenceCode.trim().take(80),
                    "verificationStatus" to verification.name,
                    "actorUid" to uid,
                    "actorName" to core.currentDisplayName().take(100),
                    "activeRole" to actorRole.name,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()

            val newPaid = order.paidAmount + amount
            val newStatus = if (newPaid + 0.01 >= order.totalAmount) OrderStatus.PAID.name else OrderStatus.OUTSTANDING.name
            db.collection("businesses").document(business.id).collection("orders").document(order.id)
                .update(
                    mapOf(
                        "paidAmount" to newPaid,
                        "status" to newStatus,
                        "cashierName" to core.currentDisplayName().take(100),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()

            // If room charge, post onto room folio
            if (method == PaymentMethod.ROOM_CHARGE && order.roomId.isNotBlank()) {
                val roomRef = db.collection("businesses").document(business.id).collection("rooms").document(order.roomId)
                val roomSnap = roomRef.get().await()
                val currentBalance = roomSnap.getDouble("currentFolioBalance") ?: 0.0
                roomRef.update(
                    mapOf(
                        "currentFolioBalance" to (currentBalance + amount),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }

            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, payRef.path)
            Result.failure(e)
        }
    }

    suspend fun reverseOrderNonDestructively(
        business: Business,
        order: PosOrder,
        reason: String,
        actorRole: StaffRole
    ): Result<Unit> {
        val path = "businesses/${business.id}/orders/${order.id}"
        return try {
            val uid = core.requireUserId()
            require(reason.trim().length >= 4) { "A clear reversal reason is required." }
            // Separation of duties: non-owner cannot approve/reverse their own order if already paid
            if (uid != business.ownerUid && order.waiterUid == uid && order.paidAmount > 0.0) {
                error("Separation of duties: another manager or owner must reverse your paid order.")
            }

            db.document(path).update(
                mapOf(
                    "status" to OrderStatus.REVERSED.name,
                    "reversalReason" to reason.trim().take(300),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            if (order.paidAmount > 0.0) {
                val reversalPayRef = db.collection("businesses").document(business.id)
                    .collection("payments").document()
                reversalPayRef.set(
                    mapOf(
                        "businessId" to business.id,
                        "ownerUid" to business.ownerUid,
                        "memberUids" to business.memberUids,
                        "orderId" to order.id,
                        "receiptNumber" to order.receiptNumber,
                        "operatingDay" to business.operatingDay,
                        "method" to PaymentMethod.CASH.name,
                        "amount" to -order.paidAmount,
                        "referenceCode" to "REV-${order.orderNumber}",
                        "verificationStatus" to MpesaVerificationStatus.REVERSED.name,
                        "actorUid" to uid,
                        "actorName" to core.currentDisplayName().take(100),
                        "activeRole" to actorRole.name,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }

            core.recordAuditEvent(
                businessId = business.id,
                ownerUid = business.ownerUid,
                memberUids = business.memberUids,
                activeRole = actorRole.name,
                action = "ORDER_REVERSED",
                previousValue = "${order.orderNumber} (${order.status}, ${order.totalAmount})",
                newValue = "REVERSED: ${reason.trim()}",
                severity = AuditSeverity.CRITICAL
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun recordReceiptReprint(
        business: Business,
        order: PosOrder,
        actorRole: StaffRole
    ): Result<Unit> {
        val path = "businesses/${business.id}/orders/${order.id}"
        return try {
            core.requireUserId()
            val nextCount = order.reprintCount + 1L
            db.document(path).update(
                mapOf(
                    "reprintCount" to nextCount,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            core.recordAuditEvent(
                businessId = business.id,
                ownerUid = business.ownerUid,
                memberUids = business.memberUids,
                activeRole = actorRole.name,
                action = "RECEIPT_REPRINTED_DUPLICATE",
                previousValue = "Reprints: ${order.reprintCount}",
                newValue = "Receipt ${order.receiptNumber} marked DUPLICATE (#$nextCount)",
                severity = AuditSeverity.WARNING
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun createInventoryItem(
        business: Business,
        name: String,
        department: String,
        storageLocation: String,
        unit: String,
        openingStock: Double,
        minimumLevel: Double,
        maxCapacity: Double,
        avgDailyConsumption: Double,
        unitCost: Double,
        expiryDate: String,
        actorRole: StaffRole
    ): Result<Unit> {
        val ref = db.collection("businesses").document(business.id).collection("inventoryItems").document()
        return try {
            val uid = core.requireUserId()
            ref.set(
                mapOf(
                    "businessId" to business.id,
                    "ownerUid" to business.ownerUid,
                    "memberUids" to business.memberUids,
                    "name" to name.trim().take(100),
                    "department" to department.trim().take(60),
                    "storageLocation" to storageLocation.trim().take(80),
                    "unit" to unit.trim().take(20),
                    "currentStock" to openingStock.coerceAtLeast(0.0),
                    "minimumLevel" to minimumLevel.coerceAtLeast(0.0),
                    "maxCapacity" to maxCapacity.coerceAtLeast(minimumLevel),
                    "avgDailyConsumption" to avgDailyConsumption.coerceAtLeast(0.1),
                    "supplierLeadDays" to 2L,
                    "unitCost" to unitCost.coerceAtLeast(0.0),
                    "expiryDate" to expiryDate.trim().take(30),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            val movRef = db.collection("businesses").document(business.id).collection("stockMovements").document()
            movRef.set(
                mapOf(
                    "businessId" to business.id,
                    "ownerUid" to business.ownerUid,
                    "memberUids" to business.memberUids,
                    "inventoryItemId" to ref.id,
                    "itemName" to name.trim().take(100),
                    "storageLocation" to storageLocation.trim().take(80),
                    "movementType" to MovementType.OPENING.name,
                    "quantityDelta" to openingStock.coerceAtLeast(0.0),
                    "unitCost" to unitCost.coerceAtLeast(0.0),
                    "operatingDay" to business.operatingDay,
                    "reference" to "INIT",
                    "reason" to "Opening stock balance",
                    "actorUid" to uid,
                    "actorName" to core.currentDisplayName().take(100),
                    "activeRole" to actorRole.name,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, ref.path)
            Result.failure(e)
        }
    }

    suspend fun recordStockAdjustmentOrCount(
        business: Business,
        item: InventoryItem,
        movementType: MovementType,
        quantityOrPhysicalCount: Double,
        reason: String,
        actorRole: StaffRole
    ): Result<Unit> {
        val itemPath = "businesses/${business.id}/inventoryItems/${item.id}"
        return try {
            val uid = core.requireUserId()
            val (delta, newStock) = when (movementType) {
                MovementType.PHYSICAL_COUNT_ADJUSTMENT -> {
                    val physical = quantityOrPhysicalCount.coerceAtLeast(0.0)
                    (physical - item.currentStock) to physical
                }
                else -> {
                    val absQty = kotlin.math.abs(quantityOrPhysicalCount)
                    val signed = if (movementType.increasesStock) absQty else -absQty
                    signed to (item.currentStock + signed).coerceAtLeast(0.0)
                }
            }

            db.document(itemPath).update(
                mapOf(
                    "currentStock" to newStock,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            val movRef = db.collection("businesses").document(business.id).collection("stockMovements").document()
            movRef.set(
                mapOf(
                    "businessId" to business.id,
                    "ownerUid" to business.ownerUid,
                    "memberUids" to business.memberUids,
                    "inventoryItemId" to item.id,
                    "itemName" to item.name,
                    "storageLocation" to item.storageLocation,
                    "movementType" to movementType.name,
                    "quantityDelta" to delta,
                    "unitCost" to item.unitCost,
                    "operatingDay" to business.operatingDay,
                    "reference" to movementType.name,
                    "reason" to reason.trim().ifBlank { movementType.displayName }.take(200),
                    "actorUid" to uid,
                    "actorName" to core.currentDisplayName().take(100),
                    "activeRole" to actorRole.name,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()

            if (movementType == MovementType.WASTAGE || movementType == MovementType.DAMAGE ||
                movementType == MovementType.EXPIRY || movementType == MovementType.PHYSICAL_COUNT_ADJUSTMENT
            ) {
                core.recordAuditEvent(
                    businessId = business.id,
                    ownerUid = business.ownerUid,
                    memberUids = business.memberUids,
                    activeRole = actorRole.name,
                    action = "STOCK_${movementType.name}",
                    previousValue = "${item.name}: ${item.currentStock} ${item.unit}",
                    newValue = "${item.name}: $newStock ${item.unit} (Δ $delta) — ${reason.take(80)}",
                    severity = if (kotlin.math.abs(delta) > item.minimumLevel) AuditSeverity.WARNING else AuditSeverity.INFO
                )
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, itemPath)
            Result.failure(e)
        }
    }

    suspend fun createPurchaseRequest(
        business: Business,
        supplierId: String,
        supplierName: String,
        inventoryItemId: String,
        itemName: String,
        storageLocation: String,
        requestedQty: Double,
        estimatedUnitCost: Double,
        budgetLimit: Double,
        actorRole: StaffRole
    ): Result<Unit> {
        val ref = db.collection("businesses").document(business.id).collection("purchaseRequests").document()
        return try {
            val uid = core.requireUserId()
            require(requestedQty > 0.0) { "Requested quantity must be positive." }
            ref.set(
                mapOf(
                    "businessId" to business.id,
                    "ownerUid" to business.ownerUid,
                    "memberUids" to business.memberUids,
                    "supplierId" to supplierId.take(128),
                    "supplierName" to supplierName.trim().take(100),
                    "inventoryItemId" to inventoryItemId.take(128),
                    "itemName" to itemName.trim().take(100),
                    "storageLocation" to storageLocation.trim().take(80),
                    "requestedQty" to requestedQty,
                    "receivedQty" to 0.0,
                    "estimatedUnitCost" to estimatedUnitCost.coerceAtLeast(0.0),
                    "actualUnitCost" to 0.0,
                    "budgetLimit" to budgetLimit.coerceAtLeast(0.0),
                    "status" to PurchaseStatus.REQUESTED.name,
                    "requestedByUid" to uid,
                    "requestedByName" to core.currentDisplayName().take(100),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, ref.path)
            Result.failure(e)
        }
    }

    suspend fun approveOrRejectPurchase(
        business: Business,
        pr: PurchaseRequest,
        approve: Boolean,
        actorRole: StaffRole
    ): Result<Unit> {
        val path = "businesses/${business.id}/purchaseRequests/${pr.id}"
        return try {
            val uid = core.requireUserId()
            if (uid != business.ownerUid && pr.requestedByUid == uid) {
                error("Separation of duties: a different approver must approve your purchase request.")
            }
            val newStatus = if (approve) PurchaseStatus.APPROVED.name else PurchaseStatus.REJECTED.name
            db.document(path).update(
                mapOf(
                    "status" to newStatus,
                    "approvedByUid" to uid,
                    "approvedByName" to core.currentDisplayName().take(100),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            val overBudget = pr.budgetLimit > 0.0 && (pr.requestedQty * pr.estimatedUnitCost) > pr.budgetLimit
            core.recordAuditEvent(
                businessId = business.id,
                ownerUid = business.ownerUid,
                memberUids = business.memberUids,
                activeRole = actorRole.name,
                action = "PURCHASE_$newStatus",
                previousValue = pr.status,
                newValue = "${pr.itemName} x${pr.requestedQty} ($newStatus)",
                approvalReference = pr.id,
                severity = if (overBudget) AuditSeverity.WARNING else AuditSeverity.INFO
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun receivePurchaseGoods(
        business: Business,
        pr: PurchaseRequest,
        actualQty: Double,
        actualUnitCost: Double,
        invoiceNumber: String,
        batchNumber: String,
        expiryDate: String,
        inventoryItem: InventoryItem?,
        actorRole: StaffRole
    ): Result<Unit> {
        val path = "businesses/${business.id}/purchaseRequests/${pr.id}"
        return try {
            val uid = core.requireUserId()
            require(actualQty > 0.0) { "Delivered quantity must be greater than zero." }
            db.document(path).update(
                mapOf(
                    "status" to PurchaseStatus.RECEIVED.name,
                    "receivedQty" to actualQty,
                    "actualUnitCost" to actualUnitCost.coerceAtLeast(0.0),
                    "receivedByName" to core.currentDisplayName().take(100),
                    "invoiceNumber" to invoiceNumber.trim().take(80),
                    "batchNumber" to batchNumber.trim().take(60),
                    "expiryDate" to expiryDate.trim().take(30),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            // Update stock & movement ledger
            if (inventoryItem != null) {
                val newStock = inventoryItem.currentStock + actualQty
                db.collection("businesses").document(business.id)
                    .collection("inventoryItems").document(inventoryItem.id)
                    .update(
                        mapOf(
                            "currentStock" to newStock,
                            "unitCost" to actualUnitCost,
                            "expiryDate" to expiryDate.ifBlank { inventoryItem.expiryDate },
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                db.collection("businesses").document(business.id)
                    .collection("stockMovements").document()
                    .set(
                        mapOf(
                            "businessId" to business.id,
                            "ownerUid" to business.ownerUid,
                            "memberUids" to business.memberUids,
                            "inventoryItemId" to inventoryItem.id,
                            "itemName" to inventoryItem.name,
                            "storageLocation" to inventoryItem.storageLocation,
                            "movementType" to MovementType.RECEIPT.name,
                            "quantityDelta" to actualQty,
                            "unitCost" to actualUnitCost,
                            "operatingDay" to business.operatingDay,
                            "reference" to invoiceNumber.ifBlank { pr.id },
                            "reason" to "Delivered ${actualQty}/${pr.requestedQty} (Batch $batchNumber)",
                            "actorUid" to uid,
                            "actorName" to core.currentDisplayName().take(100),
                            "activeRole" to actorRole.name,
                            "createdAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
            }

            // Record stock purchase cash outflow separately from COGS
            val totalCost = actualQty * actualUnitCost
            if (totalCost > 0.0) {
                db.collection("businesses").document(business.id)
                    .collection("expenses").document()
                    .set(
                        mapOf(
                            "businessId" to business.id,
                            "ownerUid" to business.ownerUid,
                            "memberUids" to business.memberUids,
                            "category" to ExpenseCategory.STOCK_PURCHASE.name,
                            "description" to "Stock receipt: ${pr.itemName} ($actualQty @ $actualUnitCost)",
                            "amount" to totalCost,
                            "paymentMethod" to PaymentMethod.BANK_TRANSFER.name,
                            "operatingDay" to business.operatingDay,
                            "actorUid" to uid,
                            "actorName" to core.currentDisplayName().take(100),
                            "activeRole" to actorRole.name,
                            "createdAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
            }

            if (actualUnitCost > pr.estimatedUnitCost * 1.1 && pr.supplierId.isNotBlank()) {
                db.collection("businesses").document(business.id)
                    .collection("suppliers").document(pr.supplierId)
                    .update(
                        mapOf(
                            "priceIncreaseFlagged" to true,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun createSupplier(
        business: Business,
        name: String,
        phone: String,
        paymentTerms: String
    ): Result<Unit> {
        val ref = db.collection("businesses").document(business.id).collection("suppliers").document()
        return try {
            core.requireUserId()
            ref.set(
                mapOf(
                    "businessId" to business.id,
                    "ownerUid" to business.ownerUid,
                    "memberUids" to business.memberUids,
                    "name" to name.trim().take(100),
                    "contactPhone" to phone.trim().take(40),
                    "paymentTerms" to paymentTerms.trim().take(80),
                    "outstandingBalance" to 0.0,
                    "priceIncreaseFlagged" to false,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, ref.path)
            Result.failure(e)
        }
    }

    suspend fun recordExpense(
        business: Business,
        category: ExpenseCategory,
        description: String,
        amount: Double,
        paymentMethod: PaymentMethod,
        actorRole: StaffRole
    ): Result<Unit> {
        val ref = db.collection("businesses").document(business.id).collection("expenses").document()
        return try {
            val uid = core.requireUserId()
            require(amount > 0.0) { "Expense amount must be positive." }
            ref.set(
                mapOf(
                    "businessId" to business.id,
                    "ownerUid" to business.ownerUid,
                    "memberUids" to business.memberUids,
                    "category" to category.name,
                    "description" to description.trim().take(200),
                    "amount" to amount,
                    "paymentMethod" to paymentMethod.name,
                    "operatingDay" to business.operatingDay,
                    "actorUid" to uid,
                    "actorName" to core.currentDisplayName().take(100),
                    "activeRole" to actorRole.name,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, ref.path)
            Result.failure(e)
        }
    }

    suspend fun performDailyClose(
        business: Business,
        orders: List<PosOrder>,
        payments: List<PaymentRecord>,
        expenses: List<ExpenseRecord>,
        physicalCashCounted: Double,
        mpesaStatementTotal: Double,
        notes: String,
        actorRole: StaffRole
    ): Result<DailyClose> {
        val closeRef = db.collection("businesses").document(business.id).collection("dailyCloses").document()
        return try {
            val uid = core.requireUserId()
            val day = business.operatingDay
            val dayOrders = orders.filter { it.operatingDay == day && it.status != OrderStatus.REVERSED.name }
            val dayPayments = payments.filter { it.operatingDay == day }
            val dayExpenses = expenses.filter { it.operatingDay == day }

            val totalSales = dayOrders.sumOf { it.totalAmount }
            val recordedCash = dayPayments.filter { it.method == PaymentMethod.CASH.name }.sumOf { it.amount }
            val mpesaManual = dayPayments.filter {
                it.method == PaymentMethod.MPESA.name &&
                    it.verificationStatus == MpesaVerificationStatus.MANUAL_UNVERIFIED.name
            }.sumOf { it.amount }
            val mpesaVerified = dayPayments.filter {
                it.method == PaymentMethod.MPESA.name &&
                    it.verificationStatus == MpesaVerificationStatus.PROVIDER_VERIFIED.name
            }.sumOf { it.amount }
            val cardAndBank = dayPayments.filter {
                it.method == PaymentMethod.CARD.name || it.method == PaymentMethod.BANK_TRANSFER.name
            }.sumOf { it.amount }
            val totalExp = dayExpenses.sumOf { it.amount }
            val openCount = dayOrders.count { it.balanceDue > 0.01 }.toLong()

            val cashVar = physicalCashCounted - recordedCash
            val mpesaVar = mpesaStatementTotal - (mpesaManual + mpesaVerified)
            val nextDay = incrementOperatingDay(day)

            val payload = mapOf(
                "businessId" to business.id,
                "ownerUid" to business.ownerUid,
                "memberUids" to business.memberUids,
                "operatingDay" to day,
                "nextOperatingDay" to nextDay,
                "totalSales" to totalSales,
                "recordedCash" to recordedCash,
                "physicalCash" to physicalCashCounted,
                "cashVariance" to cashVar,
                "recordedMpesaManual" to mpesaManual,
                "recordedMpesaVerified" to mpesaVerified,
                "statementMpesa" to mpesaStatementTotal,
                "mpesaVariance" to mpesaVar,
                "totalCardAndBank" to cardAndBank,
                "totalExpenses" to totalExp,
                "outstandingOrdersCount" to openCount,
                "closedByUid" to uid,
                "closedByName" to core.currentDisplayName().take(100),
                "activeRole" to actorRole.name,
                "notes" to notes.trim().take(300),
                "createdAt" to FieldValue.serverTimestamp()
            )
            closeRef.set(payload).await()

            // Advance operating day non-destructively (historical orders remain intact!)
            db.collection("businesses").document(business.id).update(
                mapOf(
                    "operatingDay" to nextDay,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            val hasDiscrepancy = kotlin.math.abs(cashVar) > 1.0 || kotlin.math.abs(mpesaVar) > 1.0
            core.recordAuditEvent(
                businessId = business.id,
                ownerUid = business.ownerUid,
                memberUids = business.memberUids,
                activeRole = actorRole.name,
                action = "DAILY_CLOSE_SNAPSHOT",
                previousValue = "Operating day $day (Sales: $totalSales)",
                newValue = "Closed -> $nextDay | Cash Var: $cashVar | M-Pesa Var: $mpesaVar",
                approvalReference = closeRef.id,
                severity = if (hasDiscrepancy) AuditSeverity.WARNING else AuditSeverity.INFO
            )

            val createdSnap = closeRef.get().await()
            val closeModel = createdSnap.toObject(
                DailyClose::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            ) ?: DailyClose(
                id = closeRef.id,
                businessId = business.id,
                operatingDay = day,
                nextOperatingDay = nextDay,
                totalSales = totalSales,
                recordedCash = recordedCash,
                physicalCash = physicalCashCounted,
                cashVariance = cashVar,
                recordedMpesaManual = mpesaManual,
                recordedMpesaVerified = mpesaVerified,
                statementMpesa = mpesaStatementTotal,
                mpesaVariance = mpesaVar,
                totalCardAndBank = cardAndBank,
                totalExpenses = totalExp,
                outstandingOrdersCount = openCount,
                closedByName = core.currentDisplayName()
            )
            Result.success(closeModel)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, closeRef.path)
            Result.failure(e)
        }
    }

    suspend fun createOrUpdateRoom(
        business: Business,
        roomId: String?,
        roomNumber: String,
        roomType: String,
        nightlyRate: Double,
        status: RoomStatus,
        guestName: String,
        folioBalance: Double,
        housekeeper: String,
        maintenanceNote: String,
        actorRole: StaffRole
    ): Result<Unit> {
        val ref = if (roomId.isNullOrBlank()) {
            db.collection("businesses").document(business.id).collection("rooms").document()
        } else {
            db.collection("businesses").document(business.id).collection("rooms").document(roomId)
        }
        return try {
            core.requireUserId()
            if (roomId.isNullOrBlank()) {
                ref.set(
                    mapOf(
                        "businessId" to business.id,
                        "ownerUid" to business.ownerUid,
                        "memberUids" to business.memberUids,
                        "roomNumber" to roomNumber.trim().take(30),
                        "roomType" to roomType.trim().take(60),
                        "nightlyRate" to nightlyRate.coerceAtLeast(0.0),
                        "status" to status.name,
                        "currentGuestName" to guestName.trim().take(100),
                        "currentFolioBalance" to folioBalance.coerceAtLeast(0.0),
                        "assignedHousekeeper" to housekeeper.trim().take(100),
                        "maintenanceNote" to maintenanceNote.trim().take(200),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                ref.update(
                    mapOf(
                        "status" to status.name,
                        "currentGuestName" to guestName.trim().take(100),
                        "currentFolioBalance" to folioBalance.coerceAtLeast(0.0),
                        "assignedHousekeeper" to housekeeper.trim().take(100),
                        "maintenanceNote" to maintenanceNote.trim().take(200),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            core.recordAuditEvent(
                businessId = business.id,
                ownerUid = business.ownerUid,
                memberUids = business.memberUids,
                activeRole = actorRole.name,
                action = "ROOM_UPDATED",
                previousValue = roomNumber,
                newValue = "Status: ${status.displayName}, Guest: ${guestName.ifBlank { "-" }}, Folio: $folioBalance",
                severity = AuditSeverity.INFO
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, ref.path)
            Result.failure(e)
        }
    }

    private fun incrementOperatingDay(currentDay: String): String {
        return try {
            val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
            val date = sdf.parse(currentDay) ?: return currentDay
            val cal = Calendar.getInstance().apply {
                time = date
                add(Calendar.DAY_OF_MONTH, 1)
            }
            sdf.format(cal.time)
        } catch (_: Exception) {
            currentDay
        }
    }
}

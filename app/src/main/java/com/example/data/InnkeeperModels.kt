package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class BusinessType(val displayName: String) {
    HOTEL("Hotel"),
    RESTAURANT("Restaurant"),
    BAR("Bar"),
    RESORT("Resort"),
    LODGE("Lodge"),
    MIXED("Mixed Hospitality");

    companion object {
        fun fromRaw(raw: String?): BusinessType =
            entries.firstOrNull { it.name == raw } ?: MIXED
    }
}

enum class StaffRole(
    val displayName: String,
    val isOwnerLevel: Boolean = false,
    val canViewCommandDashboard: Boolean = false,
    val canTakeOrders: Boolean = false,
    val canPrepKitchen: Boolean = false,
    val canPrepBar: Boolean = false,
    val canSettlePayments: Boolean = false,
    val canApproveDiscountsOrVoids: Boolean = false,
    val canManageInventory: Boolean = false,
    val canRequestPurchase: Boolean = false,
    val canApprovePurchase: Boolean = false,
    val canViewFinance: Boolean = false,
    val canCloseDay: Boolean = false,
    val canManageStaff: Boolean = false,
    val canManageRooms: Boolean = false,
    val canConfigureBusiness: Boolean = false
) {
    OWNER(
        displayName = "Owner / Proprietor",
        isOwnerLevel = true,
        canViewCommandDashboard = true,
        canTakeOrders = true,
        canPrepKitchen = true,
        canPrepBar = true,
        canSettlePayments = true,
        canApproveDiscountsOrVoids = true,
        canManageInventory = true,
        canRequestPurchase = true,
        canApprovePurchase = true,
        canViewFinance = true,
        canCloseDay = true,
        canManageStaff = true,
        canManageRooms = true,
        canConfigureBusiness = true
    ),
    GENERAL_MANAGER(
        displayName = "General Manager",
        canViewCommandDashboard = true,
        canTakeOrders = true,
        canSettlePayments = true,
        canApproveDiscountsOrVoids = true,
        canManageInventory = true,
        canRequestPurchase = true,
        canApprovePurchase = true,
        canViewFinance = true,
        canCloseDay = true,
        canManageStaff = true,
        canManageRooms = true
    ),
    BRANCH_MANAGER(
        displayName = "Branch Manager",
        canViewCommandDashboard = true,
        canTakeOrders = true,
        canSettlePayments = true,
        canApproveDiscountsOrVoids = true,
        canManageInventory = true,
        canRequestPurchase = true,
        canApprovePurchase = true,
        canViewFinance = true,
        canCloseDay = true,
        canManageStaff = true,
        canManageRooms = true
    ),
    SUPERVISOR(
        displayName = "Supervisor",
        canViewCommandDashboard = true,
        canTakeOrders = true,
        canSettlePayments = true,
        canApproveDiscountsOrVoids = true,
        canManageInventory = true,
        canRequestPurchase = true,
        canManageRooms = true
    ),
    RECEPTIONIST(
        displayName = "Receptionist",
        canTakeOrders = true,
        canSettlePayments = true,
        canManageRooms = true
    ),
    WAITER(
        displayName = "Waiter / Server",
        canTakeOrders = true
    ),
    CASHIER(
        displayName = "Cashier",
        canTakeOrders = true,
        canSettlePayments = true,
        canViewFinance = true
    ),
    STOREKEEPER(
        displayName = "Storekeeper",
        canManageInventory = true,
        canRequestPurchase = true
    ),
    KITCHEN_STAFF(
        displayName = "Kitchen Staff",
        canPrepKitchen = true,
        canManageInventory = true,
        canRequestPurchase = true
    ),
    BAR_ATTENDANT(
        displayName = "Bar Attendant",
        canTakeOrders = true,
        canPrepBar = true,
        canManageInventory = true
    ),
    HOUSEKEEPING(
        displayName = "Housekeeping",
        canManageRooms = true
    ),
    ACCOUNTANT(
        displayName = "Accountant / Finance Officer",
        canViewCommandDashboard = true,
        canViewFinance = true,
        canCloseDay = true,
        canApprovePurchase = true
    );

    companion object {
        fun fromRaw(raw: String?): StaffRole =
            entries.firstOrNull { it.name == raw } ?: WAITER
    }
}

enum class PrepStation(val displayName: String) {
    KITCHEN("Kitchen"),
    BAR("Bar"),
    COUNTER("Counter");

    companion object {
        fun fromRaw(raw: String?): PrepStation =
            entries.firstOrNull { it.name == raw } ?: KITCHEN
    }
}

enum class OrderStatus(val displayName: String) {
    ENTERED("Entered"),
    PREPARING("Preparing"),
    SERVED("Served"),
    BILLED("Billed"),
    PAID("Paid"),
    OUTSTANDING("Outstanding"),
    REVERSED("Reversed");

    companion object {
        fun fromRaw(raw: String?): OrderStatus =
            entries.firstOrNull { it.name == raw } ?: ENTERED
    }
}

enum class PrepTicketStatus(val displayName: String) {
    NONE("None"),
    PENDING("Pending"),
    PREPARING("Preparing"),
    READY("Ready"),
    SERVED("Served");

    companion object {
        fun fromRaw(raw: String?): PrepTicketStatus =
            entries.firstOrNull { it.name == raw } ?: NONE
    }
}

enum class PaymentMethod(val displayName: String) {
    CASH("Cash"),
    MPESA("M-Pesa"),
    CARD("Card"),
    BANK_TRANSFER("Bank Transfer"),
    ROOM_CHARGE("Room Folio");

    companion object {
        fun fromRaw(raw: String?): PaymentMethod =
            entries.firstOrNull { it.name == raw } ?: CASH
    }
}

enum class MpesaVerificationStatus(val displayName: String) {
    CASH_DRAWER("Cash Drawer"),
    MANUAL_UNVERIFIED("Manual Entry (Unverified)"),
    PROVIDER_VERIFIED("Provider Verified"),
    REVERSED("Reversed");

    companion object {
        fun fromRaw(raw: String?): MpesaVerificationStatus =
            entries.firstOrNull { it.name == raw } ?: MANUAL_UNVERIFIED
    }
}

enum class MovementType(val displayName: String, val increasesStock: Boolean) {
    OPENING("Opening Stock", true),
    RECEIPT("Goods Receipt", true),
    CONSUMPTION("Recipe Consumption", false),
    TRANSFER_IN("Transfer In", true),
    TRANSFER_OUT("Transfer Out", false),
    WASTAGE("Wastage", false),
    DAMAGE("Damage", false),
    EXPIRY("Expiry", false),
    PHYSICAL_COUNT_ADJUSTMENT("Physical Count Variance", false);

    companion object {
        fun fromRaw(raw: String?): MovementType =
            entries.firstOrNull { it.name == raw } ?: RECEIPT
    }
}

enum class PurchaseStatus(val displayName: String) {
    REQUESTED("Requested"),
    APPROVED("Approved"),
    REJECTED("Rejected"),
    RECEIVED("Received");

    companion object {
        fun fromRaw(raw: String?): PurchaseStatus =
            entries.firstOrNull { it.name == raw } ?: REQUESTED
    }
}

enum class ExpenseCategory(val displayName: String) {
    STOCK_PURCHASE("Stock Purchase"),
    PAYROLL("Payroll"),
    RENT("Rent"),
    UTILITIES("Utilities"),
    MAINTENANCE("Maintenance"),
    TAXES("Taxes"),
    SUPPLIER_PAYMENT("Supplier Payment"),
    OTHER("Other Expense");

    companion object {
        fun fromRaw(raw: String?): ExpenseCategory =
            entries.firstOrNull { it.name == raw } ?: OTHER
    }
}

enum class RoomStatus(val displayName: String) {
    AVAILABLE("Available"),
    OCCUPIED("Occupied"),
    RESERVED("Reserved"),
    DIRTY("Needs Cleaning"),
    CLEANING("Cleaning"),
    MAINTENANCE("Maintenance");

    companion object {
        fun fromRaw(raw: String?): RoomStatus =
            entries.firstOrNull { it.name == raw } ?: AVAILABLE
    }
}

enum class ChatChannel(val displayName: String) {
    DIRECT("Owner–Manager Direct"),
    BRANCH_OPS("Branch Operations"),
    ANNOUNCEMENTS("Owner Announcements"),
    SHIFT_HANDOVER("Shift Handovers");

    companion object {
        fun fromRaw(raw: String?): ChatChannel =
            entries.firstOrNull { it.name == raw } ?: DIRECT
    }
}

enum class ApprovalStatus(val displayName: String) {
    NONE("Note"),
    PENDING("Pending Formal Approval"),
    APPROVED("Formally Approved"),
    REJECTED("Formally Rejected");

    companion object {
        fun fromRaw(raw: String?): ApprovalStatus =
            entries.firstOrNull { it.name == raw } ?: NONE
    }
}

enum class AuditSeverity(val displayName: String) {
    INFO("Info"),
    WARNING("Attention"),
    CRITICAL("Critical");

    companion object {
        fun fromRaw(raw: String?): AuditSeverity =
            entries.firstOrNull { it.name == raw } ?: INFO
    }
}

@Keep
@IgnoreExtraProperties
data class UserAccount(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val email: String = "",
    val appearanceMode: String = "SYSTEM",
    val activeBusinessId: String = "",
    val activeRole: String = "OWNER",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Business(
    @DocumentId val id: String = "",
    val ownerUid: String = "",
    val memberUids: List<String> = emptyList(),
    val name: String = "",
    val businessType: String = BusinessType.MIXED.name,
    val currencyCode: String = "KES",
    val taxRatePercent: Double = 16.0,
    val operatingDay: String = "2026-12-05",
    val receiptHeader: String = "",
    val receiptFooter: String = "Thank you for visiting. Every detail under control.",
    val phone: String = "",
    val address: String = "",
    val recommendedAppearance: String = "LIGHT",
    val lastInviteId: String = "",
    val active: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Branch(
    @DocumentId val id: String = "",
    val businessId: String = "",
    val ownerUid: String = "",
    val memberUids: List<String> = emptyList(),
    val name: String = "",
    val departments: List<String> = emptyList(),
    val storageLocations: List<String> = emptyList(),
    val operatingHours: String = "06:00 - 23:00",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class StaffMember(
    @DocumentId val id: String = "",
    val businessId: String = "",
    val ownerUid: String = "",
    val memberUids: List<String> = emptyList(),
    val staffUid: String = "",
    val displayName: String = "",
    val email: String = "",
    val branchId: String = "",
    val assignedRoles: List<String> = listOf(StaffRole.WAITER.name),
    val activeRole: String = StaffRole.WAITER.name,
    val maxDiscountPercent: Double = 10.0,
    val canApprovePurchases: Boolean = false,
    val canCloseDay: Boolean = false,
    val clockedIn: Boolean = false,
    @ServerTimestamp val lastClockInAt: Timestamp? = null,
    val suspended: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class StaffInvite(
    @DocumentId val id: String = "",
    val businessId: String = "",
    val businessName: String = "",
    val ownerUid: String = "",
    val memberUids: List<String> = emptyList(),
    val branchId: String = "",
    val invitedEmail: String = "",
    val assignedRoles: List<String> = listOf(StaffRole.WAITER.name),
    val inviterUid: String = "",
    val inviterName: String = "",
    val status: String = "PENDING",
    val acceptedByUid: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class RecipeComponent(
    val inventoryItemId: String = "",
    val itemName: String = "",
    val quantityPerUnit: Double = 0.0
)

@Keep
@IgnoreExtraProperties
data class MenuItem(
    @DocumentId val id: String = "",
    val businessId: String = "",
    val ownerUid: String = "",
    val memberUids: List<String> = emptyList(),
    val name: String = "",
    val category: String = "",
    val prepStation: String = PrepStation.KITCHEN.name,
    val price: Double = 0.0,
    val unitCost: Double = 0.0,
    val recipeComponents: List<RecipeComponent> = emptyList(),
    val available: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class OrderLineItem(
    val menuItemId: String = "",
    val name: String = "",
    val prepStation: String = PrepStation.KITCHEN.name,
    val quantity: Long = 1L,
    val unitPrice: Double = 0.0,
    val unitCost: Double = 0.0,
    val modifierNote: String = ""
) {
    val lineTotal: Double get() = quantity * unitPrice
}

@Keep
@IgnoreExtraProperties
data class PosOrder(
    @DocumentId val id: String = "",
    val businessId: String = "",
    val branchId: String = "",
    val ownerUid: String = "",
    val memberUids: List<String> = emptyList(),
    val orderNumber: String = "",
    val receiptNumber: String = "",
    val operatingDay: String = "",
    val tableOrRoom: String = "",
    val roomId: String = "",
    val status: String = OrderStatus.ENTERED.name,
    val kitchenStatus: String = PrepTicketStatus.NONE.name,
    val barStatus: String = PrepTicketStatus.NONE.name,
    val items: List<OrderLineItem> = emptyList(),
    val subtotal: Double = 0.0,
    val discountAmount: Double = 0.0,
    val taxAmount: Double = 0.0,
    val totalAmount: Double = 0.0,
    val paidAmount: Double = 0.0,
    val waiterUid: String = "",
    val waiterName: String = "",
    val activeRole: String = StaffRole.WAITER.name,
    val servedByName: String = "",
    val cashierName: String = "",
    val reprintCount: Long = 0L,
    val notes: String = "",
    val reversalReason: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val balanceDue: Double get() = (totalAmount - paidAmount).coerceAtLeast(0.0)
}

@Keep
@IgnoreExtraProperties
data class PaymentRecord(
    @DocumentId val id: String = "",
    val businessId: String = "",
    val branchId: String = "",
    val ownerUid: String = "",
    val memberUids: List<String> = emptyList(),
    val orderId: String = "",
    val receiptNumber: String = "",
    val operatingDay: String = "",
    val method: String = PaymentMethod.CASH.name,
    val amount: Double = 0.0,
    val referenceCode: String = "",
    val verificationStatus: String = MpesaVerificationStatus.CASH_DRAWER.name,
    val actorUid: String = "",
    val actorName: String = "",
    val activeRole: String = StaffRole.CASHIER.name,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class InventoryItem(
    @DocumentId val id: String = "",
    val businessId: String = "",
    val branchId: String = "",
    val ownerUid: String = "",
    val memberUids: List<String> = emptyList(),
    val name: String = "",
    val department: String = "",
    val storageLocation: String = "",
    val unit: String = "units",
    val currentStock: Double = 0.0,
    val minimumLevel: Double = 0.0,
    val maxCapacity: Double = 100.0,
    val avgDailyConsumption: Double = 1.0,
    val supplierLeadDays: Long = 2L,
    val unitCost: Double = 0.0,
    val expiryDate: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val isLowStock: Boolean get() = currentStock <= minimumLevel
    val estimatedDaysUntilStockout: Double
        get() = if (avgDailyConsumption > 0.0) currentStock / avgDailyConsumption else 99.0
    val suggestedReorderQty: Double
        get() {
            val target = maxOf(maxCapacity, minimumLevel * 2.5)
            return (target - currentStock).coerceAtLeast(0.0)
        }
}

@Keep
@IgnoreExtraProperties
data class StockMovement(
    @DocumentId val id: String = "",
    val businessId: String = "",
    val branchId: String = "",
    val ownerUid: String = "",
    val memberUids: List<String> = emptyList(),
    val inventoryItemId: String = "",
    val itemName: String = "",
    val storageLocation: String = "",
    val movementType: String = MovementType.RECEIPT.name,
    val quantityDelta: Double = 0.0,
    val unitCost: Double = 0.0,
    val operatingDay: String = "",
    val reference: String = "",
    val reason: String = "",
    val actorUid: String = "",
    val actorName: String = "",
    val activeRole: String = StaffRole.STOREKEEPER.name,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Supplier(
    @DocumentId val id: String = "",
    val businessId: String = "",
    val ownerUid: String = "",
    val memberUids: List<String> = emptyList(),
    val name: String = "",
    val contactPhone: String = "",
    val paymentTerms: String = "Net 14",
    val outstandingBalance: Double = 0.0,
    val priceIncreaseFlagged: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class PurchaseRequest(
    @DocumentId val id: String = "",
    val businessId: String = "",
    val branchId: String = "",
    val ownerUid: String = "",
    val memberUids: List<String> = emptyList(),
    val supplierId: String = "",
    val supplierName: String = "",
    val inventoryItemId: String = "",
    val itemName: String = "",
    val storageLocation: String = "",
    val requestedQty: Double = 0.0,
    val receivedQty: Double = 0.0,
    val estimatedUnitCost: Double = 0.0,
    val actualUnitCost: Double = 0.0,
    val budgetLimit: Double = 0.0,
    val status: String = PurchaseStatus.REQUESTED.name,
    val requestedByUid: String = "",
    val requestedByName: String = "",
    val approvedByUid: String = "",
    val approvedByName: String = "",
    val receivedByName: String = "",
    val invoiceNumber: String = "",
    val batchNumber: String = "",
    val expiryDate: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ExpenseRecord(
    @DocumentId val id: String = "",
    val businessId: String = "",
    val branchId: String = "",
    val ownerUid: String = "",
    val memberUids: List<String> = emptyList(),
    val category: String = ExpenseCategory.OTHER.name,
    val description: String = "",
    val amount: Double = 0.0,
    val paymentMethod: String = PaymentMethod.CASH.name,
    val operatingDay: String = "",
    val actorUid: String = "",
    val actorName: String = "",
    val activeRole: String = StaffRole.ACCOUNTANT.name,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class DailyClose(
    @DocumentId val id: String = "",
    val businessId: String = "",
    val branchId: String = "",
    val ownerUid: String = "",
    val memberUids: List<String> = emptyList(),
    val operatingDay: String = "",
    val nextOperatingDay: String = "",
    val totalSales: Double = 0.0,
    val recordedCash: Double = 0.0,
    val physicalCash: Double = 0.0,
    val cashVariance: Double = 0.0,
    val recordedMpesaManual: Double = 0.0,
    val recordedMpesaVerified: Double = 0.0,
    val statementMpesa: Double = 0.0,
    val mpesaVariance: Double = 0.0,
    val totalCardAndBank: Double = 0.0,
    val totalExpenses: Double = 0.0,
    val outstandingOrdersCount: Long = 0L,
    val closedByUid: String = "",
    val closedByName: String = "",
    val activeRole: String = StaffRole.OWNER.name,
    val notes: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class RoomUnit(
    @DocumentId val id: String = "",
    val businessId: String = "",
    val branchId: String = "",
    val ownerUid: String = "",
    val memberUids: List<String> = emptyList(),
    val roomNumber: String = "",
    val roomType: String = "",
    val nightlyRate: Double = 0.0,
    val status: String = RoomStatus.AVAILABLE.name,
    val currentGuestName: String = "",
    val currentFolioBalance: Double = 0.0,
    val assignedHousekeeper: String = "",
    val maintenanceNote: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ChatMessage(
    @DocumentId val id: String = "",
    val businessId: String = "",
    val ownerUid: String = "",
    val memberUids: List<String> = emptyList(),
    val channel: String = ChatChannel.DIRECT.name,
    val senderUid: String = "",
    val senderName: String = "",
    val senderRole: String = StaffRole.OWNER.name,
    val body: String = "",
    val linkedRecordType: String = "",
    val linkedRecordId: String = "",
    val linkedSummary: String = "",
    val approvalStatus: String = ApprovalStatus.NONE.name,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ShiftRecord(
    @DocumentId val id: String = "",
    val businessId: String = "",
    val ownerUid: String = "",
    val memberUids: List<String> = emptyList(),
    val staffUid: String = "",
    val staffName: String = "",
    val activeRole: String = StaffRole.WAITER.name,
    val status: String = "OPEN",
    val openingCash: Double = 0.0,
    val closingCash: Double = 0.0,
    val openOrdersAck: Boolean = false,
    val stockIssuesNote: String = "",
    val handoverToName: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AuditEvent(
    @DocumentId val id: String = "",
    val businessId: String = "",
    val branchId: String = "",
    val ownerUid: String = "",
    val memberUids: List<String> = emptyList(),
    val actorUid: String = "",
    val actorName: String = "",
    val activeRole: String = StaffRole.OWNER.name,
    val action: String = "",
    val previousValue: String = "",
    val newValue: String = "",
    val approvalReference: String = "",
    val severity: String = AuditSeverity.INFO.name,
    @ServerTimestamp val createdAt: Timestamp? = null
)

data class FinancialSummary(
    val revenue: Double = 0.0,
    val stockPurchases: Double = 0.0,
    val openingInventoryValue: Double = 0.0,
    val closingInventoryValue: Double = 0.0,
    val wastageValue: Double = 0.0,
    val cogs: Double = 0.0,
    val grossProfit: Double = 0.0,
    val operatingExpenses: Double = 0.0,
    val netProfit: Double = 0.0,
    val moneyReceived: Double = 0.0,
    val moneyPaid: Double = 0.0,
    val cashFlow: Double = 0.0
)

fun String.toTitleLabel(): String =
    lowercase().replace('_', ' ').split(' ').joinToString(" ") { word ->
        word.replaceFirstChar { if (it.isLowerCase()) it.titlecase() else it.toString() }
    }

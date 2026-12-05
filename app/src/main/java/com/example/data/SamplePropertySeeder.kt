package com.example.data

import com.google.firebase.firestore.FieldValue
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await

/**
 * Optional starter template generator invoked explicitly by the user when initializing a new property portfolio.
 * Writes real Firestore documents scoped strictly to the authenticated user's UID.
 */
class SamplePropertySeeder(
    private val core: InnkeeperRepository
) {
    suspend fun seedHospitalityStarterPortfolio(): Result<String> {
        val db = core.db
        return try {
            val uid = core.requireUserId()
            val ownerName = core.currentDisplayName().take(100)
            val bizRef = db.collection("businesses").document()
            val bizId = bizRef.id
            val members = listOf(uid)
            val today = "2026-12-05"

            bizRef.set(
                mapOf(
                    "ownerUid" to uid,
                    "memberUids" to members,
                    "name" to "Savanna Crest Lodge & Bistro",
                    "businessType" to BusinessType.MIXED.name,
                    "currencyCode" to "KES",
                    "taxRatePercent" to 16.0,
                    "operatingDay" to today,
                    "receiptHeader" to "Savanna Crest Lodge & Bistro",
                    "receiptFooter" to "Thank you for dining & staying with us.",
                    "phone" to "+254 700 412 890",
                    "address" to "Ridgeway Terrace, Karen",
                    "recommendedAppearance" to "LIGHT",
                    "active" to true,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            val brRef = bizRef.collection("branches").document()
            brRef.set(
                mapOf(
                    "businessId" to bizId,
                    "ownerUid" to uid,
                    "memberUids" to members,
                    "name" to "Main Lodge & Courtyard",
                    "departments" to listOf("Front Desk", "Restaurant", "Terrace Bar", "Main Kitchen", "Central Store"),
                    "storageLocations" to listOf("Main Store", "Kitchen Pantry", "Bar Cellar", "Housekeeping Linen"),
                    "operatingHours" to "06:00 - 23:30",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            // Owner multi-role assignment (allows immediate testing of role switching)
            bizRef.collection("staff").document().set(
                mapOf(
                    "businessId" to bizId,
                    "ownerUid" to uid,
                    "memberUids" to members,
                    "staffUid" to uid,
                    "displayName" to ownerName,
                    "email" to core.currentEmail().take(150),
                    "branchId" to brRef.id,
                    "assignedRoles" to listOf(
                        StaffRole.OWNER.name,
                        StaffRole.BRANCH_MANAGER.name,
                        StaffRole.CASHIER.name,
                        StaffRole.WAITER.name,
                        StaffRole.STOREKEEPER.name,
                        StaffRole.KITCHEN_STAFF.name,
                        StaffRole.BAR_ATTENDANT.name
                    ),
                    "activeRole" to StaffRole.OWNER.name,
                    "maxDiscountPercent" to 100.0,
                    "canApprovePurchases" to true,
                    "canCloseDay" to true,
                    "clockedIn" to true,
                    "suspended" to false,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            // Inventory items across distinct storage locations
            val chickenRef = bizRef.collection("inventoryItems").document()
            chickenRef.set(
                mapOf(
                    "businessId" to bizId,
                    "ownerUid" to uid,
                    "memberUids" to members,
                    "name" to "Free-Range Chicken Cut",
                    "department" to "Kitchen",
                    "storageLocation" to "Kitchen Pantry",
                    "unit" to "kg",
                    "currentStock" to 18.0,
                    "minimumLevel" to 8.0,
                    "maxCapacity" to 40.0,
                    "avgDailyConsumption" to 4.5,
                    "supplierLeadDays" to 1L,
                    "unitCost" to 620.0,
                    "expiryDate" to "2026-12-08",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            val sodaRef = bizRef.collection("inventoryItems").document()
            sodaRef.set(
                mapOf(
                    "businessId" to bizId,
                    "ownerUid" to uid,
                    "memberUids" to members,
                    "name" to "Artisan Ginger Tonic 330ml",
                    "department" to "Bar",
                    "storageLocation" to "Bar Cellar",
                    "unit" to "bottles",
                    "currentStock" to 14.0,
                    "minimumLevel" to 24.0,
                    "maxCapacity" to 120.0,
                    "avgDailyConsumption" to 12.0,
                    "supplierLeadDays" to 2L,
                    "unitCost" to 110.0,
                    "expiryDate" to "2027-04-01",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            val ginRef = bizRef.collection("inventoryItems").document()
            ginRef.set(
                mapOf(
                    "businessId" to bizId,
                    "ownerUid" to uid,
                    "memberUids" to members,
                    "name" to "Highland Botanical Gin 750ml",
                    "department" to "Bar",
                    "storageLocation" to "Bar Cellar",
                    "unit" to "ml",
                    "currentStock" to 2250.0,
                    "minimumLevel" to 1500.0,
                    "maxCapacity" to 6000.0,
                    "avgDailyConsumption" to 450.0,
                    "supplierLeadDays" to 3L,
                    "unitCost" to 4.2,
                    "expiryDate" to "",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            // Menu items with BOM recipe component deductions
            bizRef.collection("menuItems").document().set(
                mapOf(
                    "businessId" to bizId,
                    "ownerUid" to uid,
                    "memberUids" to members,
                    "name" to "Chargrilled Herb Chicken",
                    "category" to "Mains",
                    "prepStation" to PrepStation.KITCHEN.name,
                    "price" to 1650.0,
                    "unitCost" to 340.0,
                    "recipeComponents" to listOf(
                        mapOf(
                            "inventoryItemId" to chickenRef.id,
                            "itemName" to "Free-Range Chicken Cut",
                            "quantityPerUnit" to 0.4
                        )
                    ),
                    "available" to true,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            bizRef.collection("menuItems").document().set(
                mapOf(
                    "businessId" to bizId,
                    "ownerUid" to uid,
                    "memberUids" to members,
                    "name" to "Botanical Gin & Ginger",
                    "category" to "Cocktails",
                    "prepStation" to PrepStation.BAR.name,
                    "price" to 950.0,
                    "unitCost" to 320.0,
                    "recipeComponents" to listOf(
                        mapOf(
                            "inventoryItemId" to ginRef.id,
                            "itemName" to "Highland Botanical Gin 750ml",
                            "quantityPerUnit" to 50.0
                        ),
                        mapOf(
                            "inventoryItemId" to sodaRef.id,
                            "itemName" to "Artisan Ginger Tonic 330ml",
                            "quantityPerUnit" to 1.0
                        )
                    ),
                    "available" to true,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            bizRef.collection("menuItems").document().set(
                mapOf(
                    "businessId" to bizId,
                    "ownerUid" to uid,
                    "memberUids" to members,
                    "name" to "Artisan Ginger Tonic",
                    "category" to "Soft Drinks",
                    "prepStation" to PrepStation.BAR.name,
                    "price" to 320.0,
                    "unitCost" to 110.0,
                    "recipeComponents" to listOf(
                        mapOf(
                            "inventoryItemId" to sodaRef.id,
                            "itemName" to "Artisan Ginger Tonic 330ml",
                            "quantityPerUnit" to 1.0
                        )
                    ),
                    "available" to true,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            // Suppliers
            val supRef = bizRef.collection("suppliers").document()
            supRef.set(
                mapOf(
                    "businessId" to bizId,
                    "ownerUid" to uid,
                    "memberUids" to members,
                    "name" to "Rift Valley Fine Beverages",
                    "contactPhone" to "+254 722 890 112",
                    "paymentTerms" to "Net 14",
                    "outstandingBalance" to 18400.0,
                    "priceIncreaseFlagged" to true,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            // Accommodation Rooms
            listOf(
                Triple("101", "Garden Suite", RoomStatus.OCCUPIED) to ("Dr. Amina Osei" to 24500.0),
                Triple("102", "Garden Suite", RoomStatus.AVAILABLE) to ("" to 0.0),
                Triple("201", "Savanna Loft", RoomStatus.DIRTY) to ("" to 0.0),
                Triple("202", "Presidential Villa", RoomStatus.RESERVED) to ("Julian Mercer" to 0.0)
            ).forEach { (meta, guest) ->
                bizRef.collection("rooms").document().set(
                    mapOf(
                        "businessId" to bizId,
                        "ownerUid" to uid,
                        "memberUids" to members,
                        "roomNumber" to meta.first,
                        "roomType" to meta.second,
                        "nightlyRate" to 18500.0,
                        "status" to meta.third.name,
                        "currentGuestName" to guest.first,
                        "currentFolioBalance" to guest.second,
                        "assignedHousekeeper" to if (meta.third == RoomStatus.DIRTY) "Grace W." else "",
                        "maintenanceNote" to "",
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }

            // Initial announcement in Owner-Manager Chat
            bizRef.collection("messages").document().set(
                mapOf(
                    "businessId" to bizId,
                    "ownerUid" to uid,
                    "memberUids" to members,
                    "channel" to ChatChannel.ANNOUNCEMENTS.name,
                    "senderUid" to uid,
                    "senderName" to ownerName,
                    "senderRole" to StaffRole.OWNER.name,
                    "body" to "Welcome to Savanna Crest Lodge & Bistro. Verify Bar Cellar Ginger Tonic levels before evening service.",
                    "linkedRecordType" to "INVENTORY",
                    "linkedRecordId" to sodaRef.id,
                    "linkedSummary" to "Artisan Ginger Tonic (14 / 24 min)",
                    "approvalStatus" to ApprovalStatus.NONE.name,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            Result.success(bizId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "businesses")
            Result.failure(e)
        }
    }
}

package com.example.data

import android.content.Context
import com.example.R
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

class InnkeeperRepository(
    val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")

    fun currentDisplayName(): String =
        auth.currentUser?.displayName?.takeIf { it.isNotBlank() }
            ?: auth.currentUser?.email?.substringBefore("@")
            ?: "Operator"

    fun currentEmail(): String = auth.currentUser?.email ?: ""

    private fun <T> safeCollectionFlow(
        path: String,
        queryFlow: () -> Flow<List<T>>
    ): Flow<List<T>> = flow {
        val uid = requireUserId()
        emitAll(
            queryFlow().catch { error ->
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

    fun observeUserAccount(userId: String): Flow<UserAccount?> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Refusing cross-user profile read." }
        val docRef = db.collection("users").document(userId)
        emitAll(
            docRef.snapshots()
                .map { it.toObject(UserAccount::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.GET, docRef.path)
                    }
                    throw error
                }
        )
    }

    suspend fun ensureUserAccount(appearanceMode: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Unauthenticated"))
        val path = "users/$uid"
        return try {
            val docRef = db.collection("users").document(uid)
            val snap = docRef.get().await()
            if (!snap.exists()) {
                val payload = mapOf(
                    "userId" to uid,
                    "displayName" to currentDisplayName().take(100),
                    "email" to currentEmail().take(150),
                    "appearanceMode" to appearanceMode,
                    "activeRole" to StaffRole.OWNER.name,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                docRef.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun updateUserPreferences(
        appearanceMode: String? = null,
        activeBusinessId: String? = null,
        activeRole: String? = null
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Unauthenticated"))
        val path = "users/$uid"
        return try {
            val updates = mutableMapOf<String, Any>(
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (appearanceMode != null) updates["appearanceMode"] = appearanceMode
            if (activeBusinessId != null) updates["activeBusinessId"] = activeBusinessId
            if (activeRole != null) updates["activeRole"] = activeRole
            db.collection("users").document(uid).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    fun observeBusinesses(userId: String): Flow<List<Business>> =
        safeCollectionFlow("businesses") {
            db.collection("businesses")
                .whereArrayContains("memberUids", userId)
                .snapshots()
                .map { snap ->
                    snap.toObjects(Business::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.name.lowercase() }
                }
        }

    fun observeBranches(businessId: String, userId: String): Flow<List<Branch>> =
        safeCollectionFlow("businesses/$businessId/branches") {
            db.collection("businesses").document(businessId).collection("branches")
                .whereArrayContains("memberUids", userId)
                .snapshots()
                .map { it.toObjects(Branch::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
        }

    fun observeStaff(businessId: String, userId: String): Flow<List<StaffMember>> =
        safeCollectionFlow("businesses/$businessId/staff") {
            db.collection("businesses").document(businessId).collection("staff")
                .whereArrayContains("memberUids", userId)
                .snapshots()
                .map { it.toObjects(StaffMember::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
        }

    fun observeInvites(ownerUid: String): Flow<List<StaffInvite>> =
        safeCollectionFlow("invites") {
            db.collection("invites")
                .whereEqualTo("ownerUid", ownerUid)
                .snapshots()
                .map { it.toObjects(StaffInvite::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
        }

    fun observeShifts(businessId: String, userId: String): Flow<List<ShiftRecord>> =
        safeCollectionFlow("businesses/$businessId/shifts") {
            db.collection("businesses").document(businessId).collection("shifts")
                .whereArrayContains("memberUids", userId)
                .snapshots()
                .map { snap ->
                    snap.toObjects(ShiftRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
        }

    fun observeMessages(businessId: String, userId: String): Flow<List<ChatMessage>> =
        safeCollectionFlow("businesses/$businessId/messages") {
            db.collection("businesses").document(businessId).collection("messages")
                .whereArrayContains("memberUids", userId)
                .snapshots()
                .map { snap ->
                    snap.toObjects(ChatMessage::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
        }

    fun observeAuditEvents(businessId: String, userId: String): Flow<List<AuditEvent>> =
        safeCollectionFlow("businesses/$businessId/auditEvents") {
            db.collection("businesses").document(businessId).collection("auditEvents")
                .whereArrayContains("memberUids", userId)
                .snapshots()
                .map { snap ->
                    snap.toObjects(AuditEvent::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
        }

    suspend fun createBusiness(
        name: String,
        businessType: BusinessType,
        currencyCode: String,
        taxRatePercent: Double,
        operatingDay: String,
        branchName: String,
        phone: String,
        address: String
    ): Result<String> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Unauthenticated"))
        val bizRef = db.collection("businesses").document()
        return try {
            val cleanName = name.trim().take(100)
            require(cleanName.isNotEmpty()) { "Property name is required" }
            val payload = mapOf(
                "ownerUid" to uid,
                "memberUids" to listOf(uid),
                "name" to cleanName,
                "businessType" to businessType.name,
                "currencyCode" to currencyCode.trim().uppercase().take(10).ifBlank { "KES" },
                "taxRatePercent" to taxRatePercent.coerceIn(0.0, 100.0),
                "operatingDay" to operatingDay,
                "receiptHeader" to "$cleanName — Hospitality & Dining",
                "receiptFooter" to "Thank you. Every detail under control.",
                "phone" to phone.trim().take(40),
                "address" to address.trim().take(200),
                "recommendedAppearance" to "LIGHT",
                "active" to true,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            bizRef.set(payload).await()

            val brRef = bizRef.collection("branches").document()
            brRef.set(
                mapOf(
                    "businessId" to bizRef.id,
                    "ownerUid" to uid,
                    "memberUids" to listOf(uid),
                    "name" to branchName.trim().ifBlank { "Main Branch" }.take(100),
                    "departments" to listOf("Front Desk", "Restaurant", "Bar", "Kitchen", "Store"),
                    "storageLocations" to listOf("Main Store", "Kitchen Pantry", "Bar Cellar"),
                    "operatingHours" to "06:00 - 23:30",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            // Create owner's multi-role staff profile inside this business
            val ownerStaffRef = bizRef.collection("staff").document()
            ownerStaffRef.set(
                mapOf(
                    "businessId" to bizRef.id,
                    "ownerUid" to uid,
                    "memberUids" to listOf(uid),
                    "staffUid" to uid,
                    "displayName" to currentDisplayName().take(100),
                    "email" to currentEmail().take(150),
                    "branchId" to brRef.id,
                    "assignedRoles" to listOf(
                        StaffRole.OWNER.name,
                        StaffRole.GENERAL_MANAGER.name,
                        StaffRole.CASHIER.name,
                        StaffRole.WAITER.name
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

            recordAuditEvent(
                businessId = bizRef.id,
                ownerUid = uid,
                memberUids = listOf(uid),
                activeRole = StaffRole.OWNER.name,
                action = "BUSINESS_CREATED",
                previousValue = "",
                newValue = "$cleanName (${businessType.displayName})",
                severity = AuditSeverity.INFO
            )
            Result.success(bizRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, bizRef.path)
            Result.failure(e)
        }
    }

    suspend fun createBranch(
        business: Business,
        name: String,
        departments: List<String>,
        storageLocations: List<String>
    ): Result<Unit> {
        val brRef = db.collection("businesses").document(business.id).collection("branches").document()
        return try {
            requireUserId()
            brRef.set(
                mapOf(
                    "businessId" to business.id,
                    "ownerUid" to business.ownerUid,
                    "memberUids" to business.memberUids,
                    "name" to name.trim().take(100),
                    "departments" to departments.take(20),
                    "storageLocations" to storageLocations.take(20),
                    "operatingHours" to "06:00 - 23:30",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, brRef.path)
            Result.failure(e)
        }
    }

    suspend fun addStaffMember(
        business: Business,
        displayName: String,
        email: String,
        roles: List<StaffRole>,
        maxDiscountPercent: Double,
        canApprovePurchases: Boolean,
        canCloseDay: Boolean,
        actorRole: StaffRole
    ): Result<Unit> {
        val staffRef = db.collection("businesses").document(business.id).collection("staff").document()
        return try {
            val uid = requireUserId()
            // Prevent managers from granting OWNER role
            val sanitizedRoles = roles
                .filter { if (actorRole.isOwnerLevel) true else !it.isOwnerLevel }
                .ifEmpty { listOf(StaffRole.WAITER) }
            val roleNames = sanitizedRoles.map { it.name }
            staffRef.set(
                mapOf(
                    "businessId" to business.id,
                    "ownerUid" to business.ownerUid,
                    "memberUids" to business.memberUids,
                    "displayName" to displayName.trim().take(100),
                    "email" to email.trim().take(150),
                    "assignedRoles" to roleNames,
                    "activeRole" to roleNames.first(),
                    "maxDiscountPercent" to maxDiscountPercent.coerceIn(0.0, 100.0),
                    "canApprovePurchases" to canApprovePurchases,
                    "canCloseDay" to canCloseDay,
                    "clockedIn" to false,
                    "suspended" to false,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            recordAuditEvent(
                businessId = business.id,
                ownerUid = business.ownerUid,
                memberUids = business.memberUids,
                activeRole = actorRole.name,
                action = "STAFF_ADDED",
                previousValue = "",
                newValue = "${displayName.trim()} (${roleNames.joinToString(", ")})",
                severity = AuditSeverity.INFO
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, staffRef.path)
            Result.failure(e)
        }
    }

    suspend fun switchStaffActiveRole(
        business: Business,
        staff: StaffMember,
        newRole: StaffRole
    ): Result<Unit> {
        val path = "businesses/${business.id}/staff/${staff.id}"
        return try {
            requireUserId()
            require(newRole.name in staff.assignedRoles) {
                "Role ${newRole.displayName} is not assigned to ${staff.displayName}."
            }
            db.document(path).update(
                mapOf(
                    "activeRole" to newRole.name,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            recordAuditEvent(
                businessId = business.id,
                ownerUid = business.ownerUid,
                memberUids = business.memberUids,
                activeRole = newRole.name,
                action = "ROLE_SWITCHED",
                previousValue = staff.activeRole,
                newValue = newRole.name,
                severity = AuditSeverity.INFO
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun toggleStaffClock(
        business: Business,
        staff: StaffMember,
        activeRole: StaffRole,
        openingCash: Double = 0.0,
        handoverToName: String = "",
        stockIssuesNote: String = ""
    ): Result<Unit> {
        val path = "businesses/${business.id}/staff/${staff.id}"
        return try {
            val uid = requireUserId()
            val newClockState = !staff.clockedIn
            db.document(path).update(
                mapOf(
                    "clockedIn" to newClockState,
                    "lastClockInAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            val shiftRef = db.collection("businesses").document(business.id).collection("shifts").document()
            shiftRef.set(
                mapOf(
                    "businessId" to business.id,
                    "ownerUid" to business.ownerUid,
                    "memberUids" to business.memberUids,
                    "staffUid" to staff.staffUid.ifBlank { uid },
                    "staffName" to staff.displayName,
                    "activeRole" to activeRole.name,
                    "status" to if (newClockState) "OPEN" else "HANDED_OVER",
                    "openingCash" to openingCash,
                    "closingCash" to if (newClockState) 0.0 else openingCash,
                    "openOrdersAck" to !newClockState,
                    "stockIssuesNote" to stockIssuesNote.take(300),
                    "handoverToName" to handoverToName.take(100),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun createStaffInvite(
        business: Business,
        invitedEmail: String,
        roles: List<StaffRole>,
        actorRole: StaffRole
    ): Result<String> {
        val inviteRef = db.collection("invites").document()
        return try {
            val uid = requireUserId()
            val sanitizedRoles = roles
                .filter { if (actorRole.isOwnerLevel) true else !it.isOwnerLevel }
                .ifEmpty { listOf(StaffRole.WAITER) }
                .map { it.name }
            inviteRef.set(
                mapOf(
                    "businessId" to business.id,
                    "businessName" to business.name.take(100),
                    "ownerUid" to business.ownerUid,
                    "memberUids" to business.memberUids,
                    "invitedEmail" to invitedEmail.trim().take(150),
                    "assignedRoles" to sanitizedRoles,
                    "inviterUid" to uid,
                    "inviterName" to currentDisplayName().take(100),
                    "status" to "PENDING",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            recordAuditEvent(
                businessId = business.id,
                ownerUid = business.ownerUid,
                memberUids = business.memberUids,
                activeRole = actorRole.name,
                action = "INVITE_CREATED",
                previousValue = "",
                newValue = "Token ${inviteRef.id} for ${invitedEmail.ifBlank { "Staff" }} (${sanitizedRoles.joinToString()})",
                severity = AuditSeverity.INFO
            )
            Result.success(inviteRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, inviteRef.path)
            Result.failure(e)
        }
    }

    suspend fun revokeInvite(inviteId: String): Result<Unit> {
        val path = "invites/$inviteId"
        return try {
            requireUserId()
            db.document(path).update(
                mapOf(
                    "status" to "REVOKED",
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun acceptInviteToken(token: String): Result<String> {
        val cleanToken = token.trim()
        val invitePath = "invites/$cleanToken"
        return try {
            val uid = requireUserId()
            require(cleanToken.isNotBlank()) { "Invite token cannot be blank." }
            val inviteSnap = db.document(invitePath).get().await()
            val invite = inviteSnap.toObject(StaffInvite::class.java)
                ?: error("Invite token not found or invalid.")
            require(invite.status == "PENDING") { "This invite is ${invite.status.lowercase()}." }

            // 1. Mark invite ACCEPTED
            db.document(invitePath).update(
                mapOf(
                    "status" to "ACCEPTED",
                    "acceptedByUid" to uid,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            // 2. Add user to business memberUids using verified lastInviteId rule
            val bizRef = db.collection("businesses").document(invite.businessId)
            val updatedMembers = (invite.memberUids + uid).distinct()
            bizRef.update(
                mapOf(
                    "memberUids" to FieldValue.arrayUnion(uid),
                    "lastInviteId" to cleanToken,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            // 3. Create staff assignment
            val staffRef = bizRef.collection("staff").document()
            staffRef.set(
                mapOf(
                    "businessId" to invite.businessId,
                    "ownerUid" to invite.ownerUid,
                    "memberUids" to updatedMembers,
                    "staffUid" to uid,
                    "displayName" to currentDisplayName().take(100),
                    "email" to currentEmail().take(150),
                    "assignedRoles" to invite.assignedRoles,
                    "activeRole" to (invite.assignedRoles.firstOrNull() ?: StaffRole.WAITER.name),
                    "maxDiscountPercent" to 10.0,
                    "canApprovePurchases" to false,
                    "canCloseDay" to false,
                    "clockedIn" to false,
                    "suspended" to false,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(invite.businessName.ifBlank { invite.businessId })
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, invitePath)
            Result.failure(e)
        }
    }

    suspend fun sendChatMessage(
        business: Business,
        channel: ChatChannel,
        senderRole: StaffRole,
        body: String,
        linkedRecordType: String = "",
        linkedRecordId: String = "",
        linkedSummary: String = "",
        requestsFormalApproval: Boolean = false
    ): Result<Unit> {
        val msgRef = db.collection("businesses").document(business.id).collection("messages").document()
        return try {
            val uid = requireUserId()
            val cleanBody = body.trim().take(1000)
            require(cleanBody.isNotEmpty()) { "Message cannot be empty" }
            msgRef.set(
                mapOf(
                    "businessId" to business.id,
                    "ownerUid" to business.ownerUid,
                    "memberUids" to business.memberUids,
                    "channel" to channel.name,
                    "senderUid" to uid,
                    "senderName" to currentDisplayName().take(100),
                    "senderRole" to senderRole.name,
                    "body" to cleanBody,
                    "linkedRecordType" to linkedRecordType.take(40),
                    "linkedRecordId" to linkedRecordId.take(128),
                    "linkedSummary" to linkedSummary.take(200),
                    "approvalStatus" to if (requestsFormalApproval) ApprovalStatus.PENDING.name else ApprovalStatus.NONE.name,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, msgRef.path)
            Result.failure(e)
        }
    }

    suspend fun resolveChatApproval(
        business: Business,
        message: ChatMessage,
        approved: Boolean,
        actorRole: StaffRole
    ): Result<Unit> {
        val path = "businesses/${business.id}/messages/${message.id}"
        return try {
            val uid = requireUserId()
            // Separation of duties: non-owner cannot formally approve their own chat request
            if (uid != business.ownerUid && message.senderUid == uid) {
                error("Separation of duties: a different approver is required.")
            }
            val newStatus = if (approved) ApprovalStatus.APPROVED else ApprovalStatus.REJECTED
            db.document(path).update(
                mapOf(
                    "approvalStatus" to newStatus.name,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            recordAuditEvent(
                businessId = business.id,
                ownerUid = business.ownerUid,
                memberUids = business.memberUids,
                activeRole = actorRole.name,
                action = if (approved) "CHAT_WORKFLOW_APPROVED" else "CHAT_WORKFLOW_REJECTED",
                previousValue = message.approvalStatus,
                newValue = "${newStatus.name}: ${message.linkedSummary.ifBlank { message.body.take(80) }}",
                approvalReference = message.id,
                severity = AuditSeverity.INFO
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun recordAuditEvent(
        businessId: String,
        ownerUid: String,
        memberUids: List<String>,
        activeRole: String,
        action: String,
        previousValue: String,
        newValue: String,
        approvalReference: String = "",
        severity: AuditSeverity = AuditSeverity.INFO,
        branchId: String = ""
    ): Result<Unit> {
        val ref = db.collection("businesses").document(businessId).collection("auditEvents").document()
        return try {
            val uid = requireUserId()
            ref.set(
                mapOf(
                    "businessId" to businessId,
                    "branchId" to branchId.take(128),
                    "ownerUid" to ownerUid,
                    "memberUids" to memberUids,
                    "actorUid" to uid,
                    "actorName" to currentDisplayName().take(100),
                    "activeRole" to activeRole.take(64),
                    "action" to action.take(120),
                    "previousValue" to previousValue.take(300),
                    "newValue" to newValue.take(300),
                    "approvalReference" to approvalReference.take(128),
                    "severity" to severity.name,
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
}

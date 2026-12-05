package com.example.data.repository

import com.example.BondhonApp
import com.example.core.OperationType
import com.example.core.handleFirestoreError
import com.example.data.model.AuditLog
import com.example.data.model.BankReconciliation
import com.example.data.model.Business
import com.example.data.model.CommitteeMember
import com.example.data.model.FeedbackType
import com.example.data.model.FinancialAccount
import com.example.data.model.FinancialTransaction
import com.example.data.model.JournalEntry
import com.example.data.model.Loan
import com.example.data.model.LoanStatus
import com.example.data.model.Meeting
import com.example.data.model.Member
import com.example.data.model.MemberFeedback
import com.example.data.model.MonthlyDue
import com.example.data.model.Notice
import com.example.data.model.Organization
import com.example.data.model.ProfitDistribution
import com.example.data.model.TxStatus
import com.example.data.model.TxType
import com.example.data.model.UserProfile
import com.example.data.model.UserRole
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import com.google.firebase.functions.FirebaseFunctions
import com.google.firebase.functions.functions
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.UUID

class BondhonRepository(
    private val db: FirebaseFirestore = FirebaseFirestore.getInstance(),
    private val auth: FirebaseAuth = Firebase.auth,
    private val functions: FirebaseFunctions = Firebase.functions
) {
    private fun requireUserId(): String =
        auth.currentUser?.uid ?: throw IllegalStateException("অনুগ্রহ করে প্রথমে লগইন করুন।")

    private inline fun <reified T : Any> Query.observeList(path: String): Flow<List<T>> =
        snapshots()
            .map { snap -> snap.toObjects(T::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
            .catch { error ->
                val fsError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (fsError == null && error is CancellationException) throw error
                if (auth.currentUser != null) {
                    handleFirestoreError(fsError ?: error, OperationType.LIST, path)
                }
                throw error
            }

    fun observeOrganization(orgId: String = BondhonApp.ORG_ID): Flow<Organization> =
        db.collection("organizations").document(orgId)
            .snapshots()
            .map { snap ->
                snap.toObject(Organization::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    ?: Organization(id = orgId)
            }
            .catch { error ->
                val fsError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (fsError == null && error is CancellationException) throw error
                if (auth.currentUser != null) {
                    handleFirestoreError(fsError ?: error, OperationType.GET, "organizations/$orgId")
                }
                throw error
            }

    fun observeBusinesses(): Flow<List<Business>> =
        db.collection("businesses")
            .whereEqualTo("organizationId", BondhonApp.ORG_ID)
            .observeList("businesses")

    fun observeAccounts(): Flow<List<FinancialAccount>> =
        db.collection("accounts")
            .whereEqualTo("organizationId", BondhonApp.ORG_ID)
            .observeList("accounts")

    fun observeMembers(uid: String, isStaff: Boolean): Flow<List<Member>> {
        val base = db.collection("members")
        val query = if (isStaff) {
            base.whereEqualTo("organizationId", BondhonApp.ORG_ID)
        } else {
            base.whereEqualTo("uid", uid)
        }
        return query.observeList("members")
    }

    fun observeCommittee(): Flow<List<CommitteeMember>> =
        db.collection("committee_members")
            .whereEqualTo("organizationId", BondhonApp.ORG_ID)
            .observeList("committee_members")

    fun observeUsers(): Flow<List<UserProfile>> =
        db.collection("users")
            .whereEqualTo("organizationId", BondhonApp.ORG_ID)
            .observeList("users")

    fun observeTransactions(uid: String, role: UserRole, assignedBusinessIds: List<String>): Flow<List<FinancialTransaction>> {
        val base = db.collection("transactions")
        val query = when (role) {
            UserRole.SUPER_ADMIN, UserRole.ADMIN, UserRole.ACCOUNTANT, UserRole.COMMITTEE ->
                base.whereEqualTo("organizationId", BondhonApp.ORG_ID)
                    .orderBy("createdAt", Query.Direction.DESCENDING)
                    .limit(150)
            UserRole.BUSINESS_MANAGER ->
                if (assignedBusinessIds.isNotEmpty()) {
                    base.whereIn("businessId", assignedBusinessIds.take(10))
                } else {
                    base.whereEqualTo("submitterId", uid)
                }
            else ->
                base.whereEqualTo("submitterId", uid)
                    .orderBy("createdAt", Query.Direction.DESCENDING)
                    .limit(100)
        }
        return query.observeList("transactions")
    }

    fun observeJournalEntries(): Flow<List<JournalEntry>> =
        db.collection("journal_entries")
            .whereEqualTo("organizationId", BondhonApp.ORG_ID)
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .limit(150)
            .observeList("journal_entries")

    fun observeReconciliations(): Flow<List<BankReconciliation>> =
        db.collection("bank_reconciliations")
            .whereEqualTo("organizationId", BondhonApp.ORG_ID)
            .observeList("bank_reconciliations")

    fun observeLoans(uid: String, isStaff: Boolean): Flow<List<Loan>> {
        val base = db.collection("loans")
        val query = if (isStaff) {
            base.whereEqualTo("organizationId", BondhonApp.ORG_ID)
        } else {
            base.whereEqualTo("memberUid", uid)
        }
        return query.observeList("loans")
    }

    fun observeDues(uid: String, isStaff: Boolean): Flow<List<MonthlyDue>> {
        val base = db.collection("dues")
        val query = if (isStaff) {
            base.whereEqualTo("organizationId", BondhonApp.ORG_ID)
        } else {
            base.whereEqualTo("memberUid", uid)
        }
        return query.observeList("dues")
    }

    fun observeProfitDistributions(): Flow<List<ProfitDistribution>> =
        db.collection("profit_distributions")
            .whereEqualTo("organizationId", BondhonApp.ORG_ID)
            .observeList("profit_distributions")

    fun observeMeetings(): Flow<List<Meeting>> =
        db.collection("meetings")
            .whereEqualTo("organizationId", BondhonApp.ORG_ID)
            .observeList("meetings")

    fun observeNotices(): Flow<List<Notice>> =
        db.collection("notices")
            .whereEqualTo("organizationId", BondhonApp.ORG_ID)
            .observeList("notices")

    fun observeFeedback(uid: String, isCommittee: Boolean, onlyOwn: Boolean = false): Flow<List<MemberFeedback>> {
        val base = db.collection("feedback")
        val query = when {
            isCommittee && !onlyOwn -> base.whereEqualTo("organizationId", BondhonApp.ORG_ID)
            onlyOwn -> base.whereEqualTo("authorUid", uid)
            else -> base.whereEqualTo("visibilityPublic", true)
        }
        return query.observeList("feedback")
    }

    fun observeAuditLogs(): Flow<List<AuditLog>> =
        db.collection("audit_logs")
            .whereEqualTo("organizationId", BondhonApp.ORG_ID)
            .limit(200)
            .observeList("audit_logs")

    // -------------------- FIRESTORE MUTATIONS --------------------

    suspend fun saveOrganizationSettings(name: String, tagline: String, monthlyDuePoisha: Long): Result<Unit> =
        runMutation(OperationType.UPDATE, "organizations/${BondhonApp.ORG_ID}") {
            requireUserId()
            require(name.trim().length >= 2) { "সংগঠনের নাম কমপক্ষে ২ অক্ষরের হতে হবে।" }
            db.collection("organizations").document(BondhonApp.ORG_ID).set(
                mapOf(
                    "name" to name.trim(),
                    "tagline" to tagline.trim(),
                    "monthlyDueAmountPoisha" to monthlyDuePoisha,
                    "updatedAt" to FieldValue.serverTimestamp()
                ),
                com.google.firebase.firestore.SetOptions.merge()
            ).await()
        }

    suspend fun createBusiness(
        name: String,
        category: String,
        managerUid: String,
        managerName: String,
        allocatedCapitalPoisha: Long
    ): Result<Unit> = runMutation(OperationType.CREATE, "businesses") {
        requireUserId()
        require(name.trim().length >= 2) { "ব্যবসার নাম লিখুন।" }
        val docRef = db.collection("businesses").document()
        docRef.set(
            mapOf(
                "organizationId" to BondhonApp.ORG_ID,
                "name" to name.trim(),
                "category" to category.trim(),
                "managerUid" to managerUid.trim(),
                "managerName" to managerName.trim(),
                "allocatedCapitalPoisha" to allocatedCapitalPoisha,
                "totalIncomePoisha" to 0L,
                "totalExpensePoisha" to 0L,
                "status" to "ACTIVE",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
    }

    suspend fun registerMember(
        memberCode: String,
        fullName: String,
        phone: String,
        email: String,
        nidNumber: String,
        address: String,
        joiningDate: String,
        photoUrl: String,
        linkedUid: String
    ): Result<Unit> = runMutation(OperationType.CREATE, "members") {
        requireUserId()
        require(memberCode.trim().length >= 2) { "সদস্য কোড লিখুন।" }
        require(fullName.trim().length >= 2) { "সদস্যের পূর্ণ নাম লিখুন।" }
        require(phone.trim().length >= 6) { "সঠিক মোবাইল নম্বর লিখুন।" }
        val docRef = db.collection("members").document()
        docRef.set(
            mapOf(
                "organizationId" to BondhonApp.ORG_ID,
                "uid" to linkedUid.trim(),
                "memberCode" to memberCode.trim(),
                "fullName" to fullName.trim(),
                "photoUrl" to photoUrl.trim(),
                "phone" to phone.trim(),
                "email" to email.trim(),
                "nidNumber" to nidNumber.trim(),
                "address" to address.trim(),
                "joiningDate" to joiningDate.trim(),
                "totalCapitalPoisha" to 0L,
                "totalProfitEarnedPoisha" to 0L,
                "advanceDepositPoisha" to 0L,
                "status" to "ACTIVE",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
    }

    suspend fun updateMemberStatus(memberId: String, status: String): Result<Unit> =
        runMutation(OperationType.UPDATE, "members/$memberId") {
            requireUserId()
            db.collection("members").document(memberId).update(
                mapOf("status" to status, "updatedAt" to FieldValue.serverTimestamp())
            ).await()
        }

    suspend fun addCommitteeMember(
        memberId: String,
        memberName: String,
        designation: String,
        tenureStart: String,
        tenureEnd: String
    ): Result<Unit> = runMutation(OperationType.CREATE, "committee_members") {
        requireUserId()
        require(designation.trim().length >= 2) { "পদবি লিখুন।" }
        db.collection("committee_members").document().set(
            mapOf(
                "organizationId" to BondhonApp.ORG_ID,
                "memberId" to memberId,
                "memberName" to memberName,
                "designation" to designation.trim(),
                "tenureStart" to tenureStart.trim(),
                "tenureEnd" to tenureEnd.trim(),
                "active" to true,
                "createdAt" to FieldValue.serverTimestamp()
            )
        ).await()
    }

    suspend fun createAccount(
        name: String,
        accountType: String,
        bankName: String,
        accountNumber: String,
        branchName: String,
        businessId: String
    ): Result<Unit> = runMutation(OperationType.CREATE, "accounts") {
        requireUserId()
        require(name.trim().length >= 2) { "হিসাবের নাম লিখুন।" }
        db.collection("accounts").document().set(
            mapOf(
                "organizationId" to BondhonApp.ORG_ID,
                "businessId" to businessId,
                "name" to name.trim(),
                "accountType" to accountType,
                "bankName" to bankName.trim(),
                "accountNumber" to accountNumber.trim(),
                "branchName" to branchName.trim(),
                "balancePoisha" to 0L,
                "lastReconciledBalancePoisha" to 0L,
                "active" to true,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
    }

    suspend fun submitPendingTransaction(
        txType: TxType,
        amountPoisha: Long,
        category: String,
        voucherNumber: String,
        description: String,
        receiptUrl: String,
        businessId: String,
        debitAccountId: String,
        debitAccountName: String,
        creditAccountId: String,
        creditAccountName: String,
        memberId: String,
        memberName: String,
        submitterName: String
    ): Result<Unit> = runMutation(OperationType.CREATE, "transactions") {
        val uid = requireUserId()
        require(amountPoisha > 0) { "টাকার পরিমাণ শূন্যের চেয়ে বেশি হতে হবে।" }
        val docRef = db.collection("transactions").document()
        val payload = mapOf(
            "organizationId" to BondhonApp.ORG_ID,
            "businessId" to businessId,
            "txType" to txType.key,
            "category" to category.trim(),
            "voucherNumber" to voucherNumber.trim().ifEmpty { "V-${System.currentTimeMillis().toString().takeLast(6)}" },
            "description" to description.trim(),
            "receiptUrl" to receiptUrl.trim(),
            "amountPoisha" to amountPoisha,
            "debitAccountId" to debitAccountId,
            "debitAccountName" to debitAccountName,
            "creditAccountId" to creditAccountId,
            "creditAccountName" to creditAccountName,
            "memberId" to memberId,
            "memberName" to memberName,
            "status" to TxStatus.PENDING.key,
            "submitterId" to uid,
            "submitterName" to submitterName,
            "idempotencyKey" to UUID.randomUUID().toString(),
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        docRef.set(payload).await()
    }

    suspend fun recordBankReconciliation(
        accountId: String,
        accountName: String,
        statementDate: String,
        bankBalancePoisha: Long,
        bookBalancePoisha: Long,
        notes: String
    ): Result<Unit> = runMutation(OperationType.CREATE, "bank_reconciliations") {
        val uid = requireUserId()
        val diff = bankBalancePoisha - bookBalancePoisha
        db.collection("bank_reconciliations").document().set(
            mapOf(
                "organizationId" to BondhonApp.ORG_ID,
                "accountId" to accountId,
                "accountName" to accountName,
                "statementDate" to statementDate.trim(),
                "bankStatementBalancePoisha" to bankBalancePoisha,
                "bookBalancePoisha" to bookBalancePoisha,
                "differencePoisha" to diff,
                "notes" to notes.trim(),
                "reconciledBy" to uid,
                "createdAt" to FieldValue.serverTimestamp()
            )
        ).await()
        db.collection("accounts").document(accountId).update(
            mapOf(
                "lastReconciledBalancePoisha" to bankBalancePoisha,
                "lastReconciledAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
    }

    suspend fun submitLoanApplication(
        memberId: String,
        memberUid: String,
        memberName: String,
        principalPoisha: Long,
        interestRateBps: Int,
        installmentCount: Int,
        purpose: String
    ): Result<Unit> = runMutation(OperationType.CREATE, "loans") {
        val uid = requireUserId()
        require(principalPoisha > 0) { "ঋণের পরিমাণ সঠিক দিন।" }
        require(installmentCount in 1..120) { "কিস্তির সংখ্যা ১ থেকে ১২০ এর মধ্যে হতে হবে।" }
        val totalInterest = (principalPoisha * interestRateBps) / 10000L
        val totalPayable = principalPoisha + totalInterest
        db.collection("loans").document().set(
            mapOf(
                "organizationId" to BondhonApp.ORG_ID,
                "memberId" to memberId,
                "memberUid" to memberUid,
                "memberName" to memberName,
                "principalPoisha" to principalPoisha,
                "interestRateBps" to interestRateBps,
                "totalPayablePoisha" to totalPayable,
                "paidPoisha" to 0L,
                "remainingPoisha" to totalPayable,
                "installmentCount" to installmentCount,
                "installmentAmountPoisha" to (totalPayable / installmentCount),
                "purpose" to purpose.trim(),
                "status" to LoanStatus.PENDING.key,
                "schedule" to emptyList<Map<String, Any>>(),
                "submitterId" to uid,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
    }

    suspend fun saveMeeting(
        title: String,
        agenda: String,
        scheduledAt: String,
        location: String,
        minutes: String,
        decisions: String,
        attendeeMemberIds: List<String>,
        status: String,
        existingId: String? = null
    ): Result<Unit> = runMutation(OperationType.WRITE, "meetings") {
        val uid = requireUserId()
        require(title.trim().length >= 2) { "সভার শিরোনাম লিখুন।" }
        val ref = if (existingId.isNullOrBlank()) {
            db.collection("meetings").document()
        } else {
            db.collection("meetings").document(existingId)
        }
        val payload = mutableMapOf<String, Any>(
            "organizationId" to BondhonApp.ORG_ID,
            "title" to title.trim(),
            "agenda" to agenda.trim(),
            "scheduledAt" to scheduledAt.trim(),
            "location" to location.trim(),
            "minutes" to minutes.trim(),
            "decisions" to decisions.trim(),
            "attendeeMemberIds" to attendeeMemberIds,
            "status" to status,
            "createdBy" to uid,
            "updatedAt" to FieldValue.serverTimestamp()
        )
        if (existingId.isNullOrBlank()) {
            payload["createdAt"] = FieldValue.serverTimestamp()
        }
        ref.set(payload, com.google.firebase.firestore.SetOptions.merge()).await()
    }

    suspend fun publishNotice(title: String, body: String, priority: String, publisherName: String): Result<Unit> =
        runMutation(OperationType.CREATE, "notices") {
            val uid = requireUserId()
            require(title.trim().length >= 2) { "নোটিশের শিরোনাম লিখুন।" }
            require(body.trim().length >= 2) { "নোটিশের বিবরণ লিখুন।" }
            db.collection("notices").document().set(
                mapOf(
                    "organizationId" to BondhonApp.ORG_ID,
                    "title" to title.trim(),
                    "body" to body.trim(),
                    "priority" to priority,
                    "publishedBy" to uid,
                    "publishedByName" to publisherName,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }

    suspend fun submitFeedback(
        type: FeedbackType,
        subject: String,
        message: String,
        visibilityPublic: Boolean,
        authorName: String
    ): Result<Unit> = runMutation(OperationType.CREATE, "feedback") {
        val uid = requireUserId()
        require(subject.trim().length >= 2) { "বিষয় লিখুন।" }
        require(message.trim().length >= 2) { "বিস্তারিত বার্তা লিখুন।" }
        db.collection("feedback").document().set(
            mapOf(
                "organizationId" to BondhonApp.ORG_ID,
                "authorUid" to uid,
                "authorName" to authorName,
                "feedbackType" to type.key,
                "subject" to subject.trim(),
                "message" to message.trim(),
                "visibilityPublic" to visibilityPublic,
                "status" to "OPEN",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
    }

    suspend fun replyFeedback(feedbackId: String, reply: String, status: String): Result<Unit> =
        runMutation(OperationType.UPDATE, "feedback/$feedbackId") {
            val uid = requireUserId()
            db.collection("feedback").document(feedbackId).update(
                mapOf(
                    "adminReply" to reply.trim(),
                    "repliedBy" to uid,
                    "status" to status,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }

    // -------------------- CLOUD FUNCTIONS CALLS --------------------

    suspend fun approveTransaction(txId: String): Result<Unit> = callFunction("approveTransaction", mapOf("txId" to txId))

    suspend fun rejectTransaction(txId: String, reason: String): Result<Unit> =
        callFunction("rejectTransaction", mapOf("txId" to txId, "reason" to reason))

    suspend fun reverseTransaction(txId: String, reason: String): Result<Unit> =
        callFunction("reverseTransaction", mapOf("txId" to txId, "reason" to reason))

    suspend fun approveAndDisburseLoan(loanId: String, accountId: String): Result<Unit> =
        callFunction("approveAndDisburseLoan", mapOf("loanId" to loanId, "accountId" to accountId))

    suspend fun collectLoanInstallment(loanId: String, accountId: String, amountPoisha: Long): Result<Unit> =
        callFunction(
            "collectLoanInstallment",
            mapOf("loanId" to loanId, "accountId" to accountId, "amountPoisha" to amountPoisha)
        )

    suspend fun collectMonthlyDue(
        memberId: String,
        monthKey: String,
        accountId: String,
        amountPoisha: Long,
        isAdvance: Boolean
    ): Result<Unit> = callFunction(
        "collectMonthlyDue",
        mapOf(
            "memberId" to memberId,
            "monthKey" to monthKey,
            "accountId" to accountId,
            "amountPoisha" to amountPoisha,
            "isAdvance" to isAdvance
        )
    )

    suspend fun executeProfitDistribution(
        periodLabel: String,
        totalProfitPoisha: Long,
        memberSharePercent: Int,
        reserveFundPercent: Int,
        reinvestmentPercent: Int
    ): Result<Unit> = callFunction(
        "executeProfitDistribution",
        mapOf(
            "periodLabel" to periodLabel,
            "totalProfitPoisha" to totalProfitPoisha,
            "memberSharePercent" to memberSharePercent,
            "reserveFundPercent" to reserveFundPercent,
            "reinvestmentPercent" to reinvestmentPercent
        )
    )

    suspend fun assignUserRole(
        targetUid: String,
        role: UserRole,
        active: Boolean,
        assignedBusinessIds: List<String>,
        memberId: String
    ): Result<Unit> = callFunction(
        "assignUserRole",
        mapOf(
            "targetUid" to targetUid,
            "role" to role.key,
            "active" to active,
            "assignedBusinessIds" to assignedBusinessIds,
            "memberId" to memberId
        )
    )

    private suspend fun callFunction(name: String, payload: Map<String, Any>): Result<Unit> {
        return try {
            requireUserId()
            functions.getHttpsCallable(name).call(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.FUNCTION, "functions/$name")
            Result.failure(e)
        }
    }

    private suspend inline fun runMutation(
        opType: OperationType,
        path: String,
        crossinline block: suspend () -> Unit
    ): Result<Unit> {
        return try {
            block()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, opType, path)
            Result.failure(e)
        }
    }
}

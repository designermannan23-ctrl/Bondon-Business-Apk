package com.example.ui.viewmodel

import android.content.Context
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.BondhonApp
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
import com.example.data.repository.AuthRepository
import com.example.data.repository.BondhonRepository
import com.example.ui.state.RolePermissions
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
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
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

data class DashboardMetrics(
    val totalMembers: Int = 0,
    val activeBusinesses: Int = 0,
    val totalInvestmentCapitalPoisha: Long = 0L,
    val totalIncomePoisha: Long = 0L,
    val totalExpensePoisha: Long = 0L,
    val netProfitPoisha: Long = 0L,
    val cashBalancePoisha: Long = 0L,
    val bankBalancePoisha: Long = 0L,
    val activeLoansCount: Int = 0,
    val activeLoansRemainingPoisha: Long = 0L,
    val monthlyDuesCollectedPoisha: Long = 0L,
    val monthlyDuesExpectedPoisha: Long = 0L,
    val pendingApprovalsCount: Int = 0
)

data class AuthScreenState(
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
    val infoMessage: String? = null
)

class AuthViewModel(
    private val authRepository: AuthRepository = AuthRepository()
) : ViewModel() {
    private val _state = MutableStateFlow(AuthScreenState())
    val state: StateFlow<AuthScreenState> = _state.asStateFlow()

    fun signInWithEmail(email: String, password: String) {
        viewModelScope.launch {
            _state.value = AuthScreenState(isLoading = true)
            val res = authRepository.signInWithEmail(email, password)
            _state.value = res.fold(
                onSuccess = { AuthScreenState(isLoading = false) },
                onFailure = { AuthScreenState(isLoading = false, errorMessage = mapAuthError(it)) }
            )
        }
    }

    fun signInWithGoogle(context: Context) {
        viewModelScope.launch {
            _state.value = AuthScreenState(isLoading = true)
            val res = authRepository.signInWithGoogle(context)
            _state.value = res.fold(
                onSuccess = { AuthScreenState(isLoading = false) },
                onFailure = { AuthScreenState(isLoading = false, errorMessage = mapAuthError(it)) }
            )
        }
    }

    fun sendPasswordReset(email: String) {
        viewModelScope.launch {
            _state.value = AuthScreenState(isLoading = true)
            val res = authRepository.sendPasswordReset(email)
            _state.value = res.fold(
                onSuccess = {
                    AuthScreenState(
                        isLoading = false,
                        infoMessage = "পাসওয়ার্ড রিসেট লিংক আপনার ইমেইলে পাঠানো হয়েছে।"
                    )
                },
                onFailure = { AuthScreenState(isLoading = false, errorMessage = mapAuthError(it)) }
            )
        }
    }

    fun clearMessages() {
        _state.value = _state.value.copy(errorMessage = null, infoMessage = null)
    }

    private fun mapAuthError(e: Throwable): String {
        val msg = e.localizedMessage ?: ""
        return when {
            msg.contains("password", ignoreCase = true) || msg.contains("credential", ignoreCase = true) ->
                "ইমেইল বা পাসওয়ার্ড সঠিক নয়। অনুগ্রহ করে আবার চেষ্টা করুন।"
            msg.contains("network", ignoreCase = true) ->
                "ইন্টারনেট সংযোগ ব্যর্থ হয়েছে। সংযোগ যাচাই করুন।"
            msg.contains("default_web_client_id", ignoreCase = true) ->
                "Google Sign-In কনফিগার করা নেই। ইমেইল ও পাসওয়ার্ড দিয়ে লগইন করুন।"
            else -> msg.ifBlank { "লগইন সম্পন্ন করা যায়নি।" }
        }
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
class BondhonViewModel(
    private val currentUserId: String,
    private val repository: BondhonRepository = BondhonRepository(),
    private val authRepository: AuthRepository = AuthRepository()
) : ViewModel() {

    private fun <T> Flow<T>.toUiState(initial: T): StateFlow<T> =
        this.catch { error ->
            val fsError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (fsError == null && error is CancellationException) throw error
            Log.w("BondhonVM", "Stream error: ${(fsError ?: error).message}")
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), initial)

    val userProfile: StateFlow<UserProfile?> =
        authRepository.observeUserProfile(currentUserId)
            .toUiState(null)

    val permissions: StateFlow<RolePermissions> =
        userProfile.map { RolePermissions.fromProfile(currentUserId, it) }
            .stateIn(
                viewModelScope,
                SharingStarted.WhileSubscribed(5000L),
                RolePermissions.fromProfile(currentUserId, null)
            )

    val organization: StateFlow<Organization> =
        repository.observeOrganization().toUiState(Organization())

    val businesses: StateFlow<List<Business>> =
        repository.observeBusinesses().toUiState(emptyList())

    val accounts: StateFlow<List<FinancialAccount>> =
        repository.observeAccounts().toUiState(emptyList())

    val members: StateFlow<List<Member>> =
        permissions.flatMapLatest { perm ->
            val isStaff = perm.role != UserRole.MEMBER
            repository.observeMembers(currentUserId, isStaff)
        }.toUiState(emptyList())

    val committeeMembers: StateFlow<List<CommitteeMember>> =
        repository.observeCommittee().toUiState(emptyList())

    val allUsers: StateFlow<List<UserProfile>> =
        permissions.flatMapLatest { perm ->
            if (perm.canManageMembersAndCommittee || perm.canManageRolesAndSystem) {
                repository.observeUsers()
            } else {
                flowOf(emptyList())
            }
        }.toUiState(emptyList())

    val transactions: StateFlow<List<FinancialTransaction>> =
        permissions.flatMapLatest { perm ->
            repository.observeTransactions(currentUserId, perm.role, perm.assignedBusinessIds)
        }.toUiState(emptyList())

    val journalEntries: StateFlow<List<JournalEntry>> =
        permissions.flatMapLatest { perm ->
            if (perm.canViewAccountingAndReconcile || perm.canEnterBusinessIncomeExpense) {
                repository.observeJournalEntries()
            } else {
                flowOf(emptyList())
            }
        }.toUiState(emptyList())

    val reconciliations: StateFlow<List<BankReconciliation>> =
        permissions.flatMapLatest { perm ->
            if (perm.canViewAccountingAndReconcile) repository.observeReconciliations() else flowOf(emptyList())
        }.toUiState(emptyList())

    val loans: StateFlow<List<Loan>> =
        permissions.flatMapLatest { perm ->
            repository.observeLoans(currentUserId, perm.role != UserRole.MEMBER)
        }.toUiState(emptyList())

    val dues: StateFlow<List<MonthlyDue>> =
        permissions.flatMapLatest { perm ->
            repository.observeDues(currentUserId, perm.role != UserRole.MEMBER)
        }.toUiState(emptyList())

    val profitDistributions: StateFlow<List<ProfitDistribution>> =
        repository.observeProfitDistributions().toUiState(emptyList())

    val meetings: StateFlow<List<Meeting>> =
        repository.observeMeetings().toUiState(emptyList())

    val notices: StateFlow<List<Notice>> =
        repository.observeNotices().toUiState(emptyList())

    val feedbackList: StateFlow<List<MemberFeedback>> =
        permissions.flatMapLatest { perm ->
            repository.observeFeedback(currentUserId, perm.canManageMeetingsAndNotices)
        }.toUiState(emptyList())

    val auditLogs: StateFlow<List<AuditLog>> =
        permissions.flatMapLatest { perm ->
            if (perm.canViewAuditLogs) repository.observeAuditLogs() else flowOf(emptyList())
        }.toUiState(emptyList())

    val dashboardMetrics: StateFlow<DashboardMetrics> = combine(
        members,
        businesses,
        accounts,
        transactions,
        loans,
        dues,
        organization
    ) { arr ->
        @Suppress("UNCHECKED_CAST")
        val memberList = arr[0] as List<Member>
        @Suppress("UNCHECKED_CAST")
        val bizList = arr[1] as List<Business>
        @Suppress("UNCHECKED_CAST")
        val accList = arr[2] as List<FinancialAccount>
        @Suppress("UNCHECKED_CAST")
        val txList = arr[3] as List<FinancialTransaction>
        @Suppress("UNCHECKED_CAST")
        val loanList = arr[4] as List<Loan>
        @Suppress("UNCHECKED_CAST")
        val dueList = arr[5] as List<MonthlyDue>
        val org = arr[6] as Organization

        val currentMonthKey = SimpleDateFormat("yyyy-MM", Locale.ENGLISH).format(Date())
        val activeMembers = memberList.filter { it.status == "ACTIVE" }
        val activeBiz = bizList.filter { it.status == "ACTIVE" }

        val totalIncome = bizList.sumOf { it.totalIncomePoisha } +
            txList.filter { it.status == TxStatus.POSTED.key && it.txType == TxType.INCOME.key && it.businessId.isBlank() }
                .sumOf { it.amountPoisha }
        val totalExpense = bizList.sumOf { it.totalExpensePoisha } +
            txList.filter { it.status == TxStatus.POSTED.key && it.txType == TxType.EXPENSE.key && it.businessId.isBlank() }
                .sumOf { it.amountPoisha }

        val cashBal = accList.filter { it.accountType == "CASH" && it.active }.sumOf { it.balancePoisha }
        val bankBal = accList.filter { it.accountType == "BANK" && it.active }.sumOf { it.balancePoisha }
        val activeLoans = loanList.filter { it.status == LoanStatus.DISBURSED.key }
        val monthDuesCollected = dueList.filter { it.monthKey == currentMonthKey }.sumOf { it.paidAmountPoisha }
        val expectedDues = activeMembers.size * org.monthlyDueAmountPoisha

        DashboardMetrics(
            totalMembers = activeMembers.size,
            activeBusinesses = activeBiz.size,
            totalInvestmentCapitalPoisha = memberList.sumOf { it.totalCapitalPoisha },
            totalIncomePoisha = totalIncome,
            totalExpensePoisha = totalExpense,
            netProfitPoisha = totalIncome - totalExpense,
            cashBalancePoisha = cashBal,
            bankBalancePoisha = bankBal,
            activeLoansCount = activeLoans.size,
            activeLoansRemainingPoisha = activeLoans.sumOf { it.remainingPoisha },
            monthlyDuesCollectedPoisha = monthDuesCollected,
            monthlyDuesExpectedPoisha = expectedDues,
            pendingApprovalsCount = txList.count { it.status == TxStatus.PENDING.key && it.submitterId != currentUserId }
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), DashboardMetrics())

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _bannerMessage = MutableStateFlow<Pair<Boolean, String>?>(null)
    val bannerMessage: StateFlow<Pair<Boolean, String>?> = _bannerMessage.asStateFlow()

    fun clearBanner() {
        _bannerMessage.value = null
    }

    private fun launchAction(successMsg: String, block: suspend () -> Result<Unit>) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = block()
            _isBusy.value = false
            result.fold(
                onSuccess = { _bannerMessage.value = true to successMsg },
                onFailure = {
                    _bannerMessage.value = false to (it.localizedMessage ?: "কাজটি সম্পন্ন করা যায়নি।")
                }
            )
        }
    }

    fun submitTransaction(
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
        memberName: String
    ) = launchAction("লেনদেন অপেক্ষমাণ (PENDING) হিসেবে দাখিল হয়েছে।") {
        repository.submitPendingTransaction(
            txType, amountPoisha, category, voucherNumber, description, receiptUrl,
            businessId, debitAccountId, debitAccountName, creditAccountId, creditAccountName,
            memberId, memberName, userProfile.value?.displayName ?: "সদস্য"
        )
    }

    fun approveTransaction(txId: String) = launchAction("লেনদেন অনুমোদিত ও জার্নালে পোস্ট হয়েছে।") {
        repository.approveTransaction(txId)
    }

    fun rejectTransaction(txId: String, reason: String) = launchAction("লেনদেন বাতিল করা হয়েছে।") {
        repository.rejectTransaction(txId, reason)
    }

    fun reverseTransaction(txId: String, reason: String) = launchAction("রিভার্সাল এন্ট্রি সম্পন্ন হয়েছে।") {
        repository.reverseTransaction(txId, reason)
    }

    fun createAccount(
        name: String, accountType: String, bankName: String,
        accountNumber: String, branchName: String, businessId: String
    ) = launchAction("নতুন হিসাব যোগ করা হয়েছে।") {
        repository.createAccount(name, accountType, bankName, accountNumber, branchName, businessId)
    }

    fun recordReconciliation(
        accountId: String, accountName: String, statementDate: String,
        bankBalancePoisha: Long, bookBalancePoisha: Long, notes: String
    ) = launchAction("ব্যাংক রিকনসিলিয়েশন সংরক্ষিত হয়েছে।") {
        repository.recordBankReconciliation(
            accountId, accountName, statementDate, bankBalancePoisha, bookBalancePoisha, notes
        )
    }

    fun createBusiness(
        name: String, category: String, managerUid: String,
        managerName: String, allocatedCapitalPoisha: Long
    ) = launchAction("নতুন ব্যবসা যুক্ত হয়েছে।") {
        repository.createBusiness(name, category, managerUid, managerName, allocatedCapitalPoisha)
    }

    fun registerMember(
        memberCode: String, fullName: String, phone: String, email: String,
        nidNumber: String, address: String, joiningDate: String, photoUrl: String, linkedUid: String
    ) = launchAction("সদস্য নিবন্ধন সম্পন্ন হয়েছে।") {
        repository.registerMember(
            memberCode, fullName, phone, email, nidNumber, address, joiningDate, photoUrl, linkedUid
        )
    }

    fun toggleMemberStatus(memberId: String, currentStatus: String) {
        val next = if (currentStatus == "ACTIVE") "INACTIVE" else "ACTIVE"
        launchAction("সদস্যের অবস্থা হালনাগাদ হয়েছে।") {
            repository.updateMemberStatus(memberId, next)
        }
    }

    fun addCommitteeMember(
        memberId: String, memberName: String, designation: String,
        tenureStart: String, tenureEnd: String
    ) = launchAction("কমিটি সদস্য যুক্ত হয়েছে।") {
        repository.addCommitteeMember(memberId, memberName, designation, tenureStart, tenureEnd)
    }

    fun submitLoanApplication(
        memberId: String, memberUid: String, memberName: String,
        principalPoisha: Long, interestRateBps: Int, installmentCount: Int, purpose: String
    ) = launchAction("ঋণের আবেদন দাখিল হয়েছে।") {
        repository.submitLoanApplication(
            memberId, memberUid, memberName, principalPoisha, interestRateBps, installmentCount, purpose
        )
    }

    fun approveAndDisburseLoan(loanId: String, accountId: String) =
        launchAction("ঋণ অনুমোদন, বিতরণ এবং কিস্তি সূচি তৈরি হয়েছে।") {
            repository.approveAndDisburseLoan(loanId, accountId)
        }

    fun collectLoanInstallment(loanId: String, accountId: String, amountPoisha: Long) =
        launchAction("ঋণের কিস্তি আদায় সম্পন্ন হয়েছে।") {
            repository.collectLoanInstallment(loanId, accountId, amountPoisha)
        }

    fun collectMonthlyDue(
        memberId: String, monthKey: String, accountId: String,
        amountPoisha: Long, isAdvance: Boolean
    ) = launchAction("মাসিক চাঁদা/অগ্রিম জমা সফলভাবে আদায় হয়েছে।") {
        repository.collectMonthlyDue(memberId, monthKey, accountId, amountPoisha, isAdvance)
    }

    fun executeProfitDistribution(
        periodLabel: String, totalProfitPoisha: Long,
        memberPercent: Int, reservePercent: Int, reinvestPercent: Int
    ) = launchAction("মুনাফা বণ্টন সফলভাবে সম্পন্ন হয়েছে।") {
        repository.executeProfitDistribution(
            periodLabel, totalProfitPoisha, memberPercent, reservePercent, reinvestPercent
        )
    }

    fun saveMeeting(
        title: String, agenda: String, scheduledAt: String, location: String,
        minutes: String, decisions: String, attendeeIds: List<String>, status: String, existingId: String? = null
    ) = launchAction("সভার তথ্য সংরক্ষিত হয়েছে।") {
        repository.saveMeeting(title, agenda, scheduledAt, location, minutes, decisions, attendeeIds, status, existingId)
    }

    fun publishNotice(title: String, body: String, priority: String) =
        launchAction("নোটিশ প্রকাশিত হয়েছে ও পুশ নোটিফিকেশন পাঠানো হচ্ছে।") {
            repository.publishNotice(title, body, priority, userProfile.value?.displayName ?: "অ্যাডমিন")
        }

    fun submitFeedback(type: FeedbackType, subject: String, message: String, visibilityPublic: Boolean) =
        launchAction("আপনার মতামত সফলভাবে পাঠানো হয়েছে।") {
            repository.submitFeedback(
                type, subject, message, visibilityPublic, userProfile.value?.displayName ?: "সদস্য"
            )
        }

    fun replyFeedback(feedbackId: String, reply: String, status: String) =
        launchAction("মতামতের উত্তর সংরক্ষিত হয়েছে।") {
            repository.replyFeedback(feedbackId, reply, status)
        }

    fun assignUserRole(
        targetUid: String, role: UserRole, active: Boolean,
        assignedBusinessIds: List<String>, memberId: String
    ) = launchAction("ব্যবহারকারীর ভূমিকা ও অনুমতি হালনাগাদ হয়েছে।") {
        repository.assignUserRole(targetUid, role, active, assignedBusinessIds, memberId)
    }

    fun saveOrganizationSettings(name: String, tagline: String, monthlyDuePoisha: Long) =
        launchAction("সংগঠনের সেটিংস সংরক্ষিত হয়েছে।") {
            repository.saveOrganizationSettings(name, tagline, monthlyDuePoisha)
        }

    fun signOut(context: Context) {
        viewModelScope.launch {
            authRepository.signOut(context)
        }
    }
}

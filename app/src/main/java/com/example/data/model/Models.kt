package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class UserRole(val key: String, val labelBn: String) {
    SUPER_ADMIN("super_admin", "সুপার অ্যাডমিন"),
    ADMIN("admin", "অ্যাডমিন"),
    COMMITTEE("committee", "কমিটি সদস্য"),
    ACCOUNTANT("accountant", "হিসাবরক্ষক"),
    BUSINESS_MANAGER("business_manager", "ব্যবসা ব্যবস্থাপক"),
    COLLECTOR("collector", "আদায়কারী"),
    MEMBER("member", "সদস্য");

    companion object {
        fun fromKey(raw: String?): UserRole =
            entries.firstOrNull { it.key == raw } ?: MEMBER
    }
}

enum class TxType(val key: String, val labelBn: String) {
    INCOME("INCOME", "আয়"),
    EXPENSE("EXPENSE", "ব্যয়"),
    TRANSFER("TRANSFER", "নগদ-ব্যাংক স্থানান্তর"),
    INVESTMENT("INVESTMENT", "মূলধন বিনিয়োগ"),
    WITHDRAWAL("WITHDRAWAL", "মূলধন উত্তোলন"),
    LOAN_DISBURSEMENT("LOAN_DISBURSEMENT", "ঋণ বিতরণ"),
    LOAN_REPAYMENT("LOAN_REPAYMENT", "ঋণের কিস্তি"),
    MONTHLY_DUE("MONTHLY_DUE", "মাসিক চাঁদা"),
    PROFIT_DISTRIBUTION("PROFIT_DISTRIBUTION", "মুনাফা বণ্টন"),
    REVERSAL("REVERSAL", "রিভার্সাল এন্ট্রি");

    companion object {
        fun fromKey(raw: String?): TxType = entries.firstOrNull { it.key == raw } ?: INCOME
    }
}

enum class TxStatus(val key: String, val labelBn: String) {
    PENDING("PENDING", "অপেক্ষমাণ"),
    POSTED("POSTED", "অনুমোদিত"),
    REJECTED("REJECTED", "বাতিল"),
    REVERSED("REVERSED", "রিভার্সকৃত");

    companion object {
        fun fromKey(raw: String?): TxStatus = entries.firstOrNull { it.key == raw } ?: PENDING
    }
}

enum class LoanStatus(val key: String, val labelBn: String) {
    PENDING("PENDING", "আবেদন প্রক্রিয়াধীন"),
    DISBURSED("DISBURSED", "চলমান (বিতরণকৃত)"),
    COMPLETED("COMPLETED", "পরিশোধিত"),
    REJECTED("REJECTED", "বাতিল");

    companion object {
        fun fromKey(raw: String?): LoanStatus = entries.firstOrNull { it.key == raw } ?: PENDING
    }
}

enum class FeedbackType(val key: String, val labelBn: String) {
    QUESTION("QUESTION", "প্রশ্ন"),
    COMPLAINT("COMPLAINT", "অভিযোগ"),
    SUGGESTION("SUGGESTION", "পরামর্শ");

    companion object {
        fun fromKey(raw: String?): FeedbackType = entries.firstOrNull { it.key == raw } ?: QUESTION
    }
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val uid: String = "",
    val email: String = "",
    val displayName: String = "",
    val role: String = UserRole.MEMBER.key,
    val organizationId: String = "bondhon_main",
    val memberId: String = "",
    val assignedBusinessIds: List<String> = emptyList(),
    val fcmTokens: List<String> = emptyList(),
    val active: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val userRole: UserRole get() = UserRole.fromKey(role)
}

@Keep
@IgnoreExtraProperties
data class Organization(
    @DocumentId val id: String = "",
    val name: String = "বন্ধন বিজনেস গ্রুপ",
    val tagline: String = "সম্মিলিত বিনিয়োগ, স্বচ্ছ হিসাব ও টেকসই সমৃদ্ধি",
    val monthlyDueAmountPoisha: Long = 100000L,
    val retainedEarningsPoisha: Long = 0L,
    val reserveFundPoisha: Long = 0L,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Business(
    @DocumentId val id: String = "",
    val organizationId: String = "bondhon_main",
    val name: String = "",
    val category: String = "",
    val managerUid: String = "",
    val managerName: String = "",
    val allocatedCapitalPoisha: Long = 0L,
    val totalIncomePoisha: Long = 0L,
    val totalExpensePoisha: Long = 0L,
    val status: String = "ACTIVE",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val netProfitPoisha: Long get() = totalIncomePoisha - totalExpensePoisha
}

@Keep
@IgnoreExtraProperties
data class Member(
    @DocumentId val id: String = "",
    val organizationId: String = "bondhon_main",
    val uid: String = "",
    val memberCode: String = "",
    val fullName: String = "",
    val photoUrl: String = "",
    val phone: String = "",
    val email: String = "",
    val nidNumber: String = "",
    val address: String = "",
    val joiningDate: String = "",
    val totalCapitalPoisha: Long = 0L,
    val totalProfitEarnedPoisha: Long = 0L,
    val advanceDepositPoisha: Long = 0L,
    val status: String = "ACTIVE",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CommitteeMember(
    @DocumentId val id: String = "",
    val organizationId: String = "bondhon_main",
    val memberId: String = "",
    val memberName: String = "",
    val designation: String = "",
    val tenureStart: String = "",
    val tenureEnd: String = "",
    val active: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class FinancialAccount(
    @DocumentId val id: String = "",
    val organizationId: String = "bondhon_main",
    val businessId: String = "",
    val name: String = "",
    val accountType: String = "CASH",
    val bankName: String = "",
    val accountNumber: String = "",
    val branchName: String = "",
    val balancePoisha: Long = 0L,
    val lastReconciledBalancePoisha: Long = 0L,
    val active: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class FinancialTransaction(
    @DocumentId val id: String = "",
    val organizationId: String = "bondhon_main",
    val businessId: String = "",
    val txType: String = TxType.INCOME.key,
    val category: String = "",
    val voucherNumber: String = "",
    val description: String = "",
    val receiptUrl: String = "",
    val amountPoisha: Long = 0L,
    val debitAccountId: String = "",
    val creditAccountId: String = "",
    val debitAccountName: String = "",
    val creditAccountName: String = "",
    val memberId: String = "",
    val memberName: String = "",
    val loanId: String = "",
    val dueMonth: String = "",
    val reversedTxId: String = "",
    val status: String = TxStatus.PENDING.key,
    val submitterId: String = "",
    val submitterName: String = "",
    val approverId: String = "",
    val approverName: String = "",
    val rejectionReason: String = "",
    val idempotencyKey: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
    @ServerTimestamp val postedAt: Timestamp? = null
) {
    val typeEnum: TxType get() = TxType.fromKey(txType)
    val statusEnum: TxStatus get() = TxStatus.fromKey(status)
}

@Keep
@IgnoreExtraProperties
data class JournalLine(
    val accountId: String = "",
    val accountName: String = "",
    val accountType: String = "",
    val debitPoisha: Long = 0L,
    val creditPoisha: Long = 0L
)

@Keep
@IgnoreExtraProperties
data class JournalEntry(
    @DocumentId val id: String = "",
    val organizationId: String = "bondhon_main",
    val businessId: String = "",
    val transactionId: String = "",
    val voucherNumber: String = "",
    val description: String = "",
    val entryType: String = "STANDARD",
    val reversedEntryId: String = "",
    val lines: List<JournalLine> = emptyList(),
    val totalDebitPoisha: Long = 0L,
    val totalCreditPoisha: Long = 0L,
    val createdBy: String = "",
    val approvedBy: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class BankReconciliation(
    @DocumentId val id: String = "",
    val organizationId: String = "bondhon_main",
    val accountId: String = "",
    val accountName: String = "",
    val statementDate: String = "",
    val bankStatementBalancePoisha: Long = 0L,
    val bookBalancePoisha: Long = 0L,
    val differencePoisha: Long = 0L,
    val notes: String = "",
    val reconciledBy: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class LoanInstallment(
    val installmentNo: Int = 1,
    val dueDate: String = "",
    val totalPoisha: Long = 0L,
    val paidPoisha: Long = 0L,
    val status: String = "PENDING"
)

@Keep
@IgnoreExtraProperties
data class Loan(
    @DocumentId val id: String = "",
    val organizationId: String = "bondhon_main",
    val memberId: String = "",
    val memberUid: String = "",
    val memberName: String = "",
    val principalPoisha: Long = 0L,
    val interestRateBps: Int = 0,
    val totalPayablePoisha: Long = 0L,
    val paidPoisha: Long = 0L,
    val remainingPoisha: Long = 0L,
    val installmentCount: Int = 12,
    val installmentAmountPoisha: Long = 0L,
    val disbursementAccountId: String = "",
    val purpose: String = "",
    val status: String = LoanStatus.PENDING.key,
    val schedule: List<LoanInstallment> = emptyList(),
    val submitterId: String = "",
    val approverId: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val statusEnum: LoanStatus get() = LoanStatus.fromKey(status)
}

@Keep
@IgnoreExtraProperties
data class MonthlyDue(
    @DocumentId val id: String = "",
    val organizationId: String = "bondhon_main",
    val memberId: String = "",
    val memberUid: String = "",
    val memberName: String = "",
    val monthKey: String = "",
    val dueAmountPoisha: Long = 0L,
    val paidAmountPoisha: Long = 0L,
    val status: String = "DUE",
    val receiptNumber: String = "",
    val collectedBy: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ProfitDistribution(
    @DocumentId val id: String = "",
    val organizationId: String = "bondhon_main",
    val periodLabel: String = "",
    val totalProfitPoisha: Long = 0L,
    val memberSharePercent: Int = 60,
    val reserveFundPercent: Int = 20,
    val reinvestmentPercent: Int = 20,
    val memberSharePoisha: Long = 0L,
    val reserveFundPoisha: Long = 0L,
    val reinvestmentPoisha: Long = 0L,
    val recipientCount: Int = 0,
    val executedBy: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Meeting(
    @DocumentId val id: String = "",
    val organizationId: String = "bondhon_main",
    val title: String = "",
    val agenda: String = "",
    val scheduledAt: String = "",
    val location: String = "",
    val attendeeMemberIds: List<String> = emptyList(),
    val minutes: String = "",
    val decisions: String = "",
    val status: String = "SCHEDULED",
    val createdBy: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Notice(
    @DocumentId val id: String = "",
    val organizationId: String = "bondhon_main",
    val title: String = "",
    val body: String = "",
    val priority: String = "NORMAL",
    val publishedBy: String = "",
    val publishedByName: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class MemberFeedback(
    @DocumentId val id: String = "",
    val organizationId: String = "bondhon_main",
    val authorUid: String = "",
    val authorName: String = "",
    val feedbackType: String = FeedbackType.QUESTION.key,
    val subject: String = "",
    val message: String = "",
    val visibilityPublic: Boolean = true,
    val status: String = "OPEN",
    val adminReply: String = "",
    val repliedBy: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AuditLog(
    @DocumentId val id: String = "",
    val organizationId: String = "bondhon_main",
    val actorUid: String = "",
    val actorName: String = "",
    val actorRole: String = "",
    val action: String = "",
    val targetCollection: String = "",
    val targetId: String = "",
    val details: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

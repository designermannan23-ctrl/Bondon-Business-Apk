package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.CompareArrows
import androidx.compose.material.icons.automirrored.filled.TrendingDown
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.AddCircle
import androidx.compose.material.icons.filled.Business
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.CreditScore
import androidx.compose.material.icons.filled.FactCheck
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Login
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.Savings
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.PoishaUtils
import com.example.data.model.UserRole
import com.example.ui.components.BrandHeaderCard
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.FinancialComparisonChart
import com.example.ui.components.SectionCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatKpiCard
import com.example.ui.components.StatusPill
import com.example.ui.theme.BondhonSemanticColors
import com.example.ui.viewmodel.BondhonViewModel

enum class QuickActionTarget {
    ADD_INVESTMENT,
    RECORD_INCOME_EXPENSE,
    CASH_BANK_TRANSFER,
    COLLECT_DUE_OR_LOAN,
    APPLY_LOAN,
    APPROVE_TRANSACTIONS,
    PUBLISH_NOTICE
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DashboardScreen(
    viewModel: BondhonViewModel,
    currentUserId: String,
    onNavigateTab: (String) -> Unit,
    onQuickAction: (QuickActionTarget) -> Unit
) {
    val org by viewModel.organization.collectAsStateWithLifecycle()
    val profile by viewModel.userProfile.collectAsStateWithLifecycle()
    val perms by viewModel.permissions.collectAsStateWithLifecycle()
    val metrics by viewModel.dashboardMetrics.collectAsStateWithLifecycle()
    val members by viewModel.members.collectAsStateWithLifecycle()
    val transactions by viewModel.transactions.collectAsStateWithLifecycle()
    val notices by viewModel.notices.collectAsStateWithLifecycle()

    val myMember = members.firstOrNull { it.uid == currentUserId || it.id == profile?.memberId }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            BrandHeaderCard(
                orgName = org.name,
                tagline = org.tagline,
                userName = profile?.displayName?.ifBlank { profile?.email } ?: "ব্যবহারকারী",
                roleLabel = perms.role.labelBn
            )
        }

        // Personal Member Summary (shown for every logged-in member/staff)
        if (myMember != null) {
            item {
                SectionCard {
                    Text(
                        text = "আমার ব্যক্তিগত পোর্টফোলিও (${PoishaUtils.toBengaliDigits(myMember.memberCode)})",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("মোট মূলধন", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(
                                PoishaUtils.formatTaka(myMember.totalCapitalPoisha),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text("অর্জিত মুনাফা", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(
                                PoishaUtils.formatTaka(myMember.totalProfitEarnedPoisha),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = BondhonSemanticColors.IncomeGreen
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text("অগ্রিম জমা", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(
                                PoishaUtils.formatTaka(myMember.advanceDepositPoisha),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }

        // Pending Approval Alert for Approvers
        if (perms.canApprovePendingTransactions && metrics.pendingApprovalsCount > 0) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = BondhonSemanticColors.PendingAmberContainer),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                Icons.Default.FactCheck,
                                contentDescription = "অনুমোদন অপেক্ষমাণ",
                                tint = BondhonSemanticColors.PendingAmber
                            )
                            Spacer(Modifier.width(10.dp))
                            Text(
                                text = "${PoishaUtils.toBengaliDigits(metrics.pendingApprovalsCount.toString())}টি লেনদেন অনুমোদনের অপেক্ষায়",
                                style = MaterialTheme.typography.titleSmall,
                                color = BondhonSemanticColors.PendingAmber,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Button(
                            onClick = { onQuickAction(QuickActionTarget.APPROVE_TRANSACTIONS) },
                            modifier = Modifier.testTag("dashboard_approve_btn")
                        ) {
                            Text("পর্যালোচনা")
                        }
                    }
                }
            }
        }

        // Consolidated Organization Metrics
        item {
            SectionHeader(title = "সংগঠনের সামগ্রিক হিসাব")
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    StatKpiCard(
                        title = "মোট সদস্য ও ব্যবসা",
                        value = "${PoishaUtils.toBengaliDigits(metrics.totalMembers.toString())} জন",
                        subtitle = "সক্রিয় ব্যবসা: ${PoishaUtils.toBengaliDigits(metrics.activeBusinesses.toString())}টি",
                        icon = Icons.Default.Group,
                        modifier = Modifier.weight(1f)
                    )
                    StatKpiCard(
                        title = "মোট বিনিয়োগ মূলধন",
                        value = PoishaUtils.formatTaka(metrics.totalInvestmentCapitalPoisha, showDecimal = false),
                        subtitle = "রিজার্ভ: ${PoishaUtils.formatTaka(org.reserveFundPoisha, showDecimal = false)}",
                        icon = Icons.Default.Savings,
                        accentColor = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.weight(1f)
                    )
                }

                if (perms.role != UserRole.MEMBER) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        StatKpiCard(
                            title = "মোট আয়",
                            value = PoishaUtils.formatTaka(metrics.totalIncomePoisha, showDecimal = false),
                            subtitle = "ব্যয়: ${PoishaUtils.formatTaka(metrics.totalExpensePoisha, showDecimal = false)}",
                            icon = Icons.AutoMirrored.Filled.TrendingUp,
                            accentColor = BondhonSemanticColors.IncomeGreen,
                            modifier = Modifier.weight(1f)
                        )
                        StatKpiCard(
                            title = "নিট লাভ / ক্ষতি",
                            value = PoishaUtils.formatTaka(metrics.netProfitPoisha, showDecimal = false),
                            subtitle = if (metrics.netProfitPoisha >= 0) "লাভজনক অবস্থা" else "ঘাটতি",
                            icon = Icons.AutoMirrored.Filled.TrendingDown,
                            accentColor = if (metrics.netProfitPoisha >= 0) BondhonSemanticColors.IncomeGreen else BondhonSemanticColors.ExpenseRed,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        StatKpiCard(
                            title = "নগদ (ক্যাশ) স্থিতি",
                            value = PoishaUtils.formatTaka(metrics.cashBalancePoisha, showDecimal = false),
                            icon = Icons.Default.AccountBalanceWallet,
                            accentColor = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.weight(1f)
                        )
                        StatKpiCard(
                            title = "ব্যাংক স্থিতি",
                            value = PoishaUtils.formatTaka(metrics.bankBalancePoisha, showDecimal = false),
                            icon = Icons.Default.AccountBalance,
                            accentColor = MaterialTheme.colorScheme.tertiary,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        StatKpiCard(
                            title = "চলমান ঋণ",
                            value = "${PoishaUtils.toBengaliDigits(metrics.activeLoansCount.toString())}টি",
                            subtitle = "বকেয়া: ${PoishaUtils.formatTaka(metrics.activeLoansRemainingPoisha, showDecimal = false)}",
                            icon = Icons.Default.CreditScore,
                            accentColor = BondhonSemanticColors.TransferBlue,
                            modifier = Modifier.weight(1f)
                        )
                        StatKpiCard(
                            title = "চলতি মাসের চাঁদা",
                            value = PoishaUtils.formatTaka(metrics.monthlyDuesCollectedPoisha, showDecimal = false),
                            subtitle = "লক্ষ্য: ${PoishaUtils.formatTaka(metrics.monthlyDuesExpectedPoisha, showDecimal = false)}",
                            icon = Icons.Default.Payments,
                            accentColor = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        // Visual Chart
        if (perms.role != UserRole.MEMBER) {
            item {
                FinancialComparisonChart(
                    incomePoisha = metrics.totalIncomePoisha,
                    expensePoisha = metrics.totalExpensePoisha,
                    cashPoisha = metrics.cashBalancePoisha,
                    bankPoisha = metrics.bankBalancePoisha,
                    capitalPoisha = metrics.totalInvestmentCapitalPoisha
                )
            }
        }

        // Role-Based Quick Actions
        item {
            SectionHeader(title = "দ্রুত কার্যক্রম")
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                if (perms.canCollectDuesAndInstallments || perms.canViewAccountingAndReconcile) {
                    QuickActionChip("বিনিয়োগ যোগ", Icons.Default.AddCircle) {
                        onQuickAction(QuickActionTarget.ADD_INVESTMENT)
                    }
                }
                if (perms.canEnterBusinessIncomeExpense) {
                    QuickActionChip("আয় / ব্যয় এন্ট্রি", Icons.Default.Business) {
                        onQuickAction(QuickActionTarget.RECORD_INCOME_EXPENSE)
                    }
                }
                if (perms.canViewAccountingAndReconcile) {
                    QuickActionChip("নগদ-ব্যাংক স্থানান্তর", Icons.AutoMirrored.Filled.CompareArrows) {
                        onQuickAction(QuickActionTarget.CASH_BANK_TRANSFER)
                    }
                }
                if (perms.canCollectDuesAndInstallments) {
                    QuickActionChip("চাঁদা / কিস্তি আদায়", Icons.Default.Payments) {
                        onQuickAction(QuickActionTarget.COLLECT_DUE_OR_LOAN)
                    }
                }
                QuickActionChip("ঋণের আবেদন", Icons.Default.CreditScore) {
                    onQuickAction(QuickActionTarget.APPLY_LOAN)
                }
                if (perms.canApprovePendingTransactions) {
                    QuickActionChip("লেনদেন অনুমোদন", Icons.Default.FactCheck) {
                        onQuickAction(QuickActionTarget.APPROVE_TRANSACTIONS)
                    }
                }
                if (perms.canManageMeetingsAndNotices) {
                    QuickActionChip("নোটিশ প্রকাশ", Icons.Default.Campaign) {
                        onQuickAction(QuickActionTarget.PUBLISH_NOTICE)
                    }
                }
            }
        }

        // Latest Notices
        item {
            SectionHeader(
                title = "সাম্প্রতিক নোটিশ",
                actionLabel = "সব দেখুন",
                onActionClick = { onNavigateTab("community") }
            )
        }
        if (notices.isEmpty()) {
            item {
                EmptyStateCard(
                    message = "কোনো নোটিশ প্রকাশিত হয়নি",
                    hint = "সংগঠনের নতুন বিজ্ঞপ্তি এখানে দেখা যাবে",
                    icon = Icons.Default.Notifications
                )
            }
        } else {
            items(notices.sortedByDescending { it.createdAt?.seconds ?: 0L }.take(3)) { notice ->
                SectionCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = notice.title,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.weight(1f)
                        )
                        if (notice.priority == "URGENT") {
                            StatusPill("DUE", "জরুরি")
                        }
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = notice.body,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "${notice.publishedByName} • ${PoishaUtils.formatShortDateBn(notice.createdAt)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // Recent Transactions
        item {
            SectionHeader(
                title = "সাম্প্রতিক লেনদেন",
                actionLabel = "হিসাব খাতা",
                onActionClick = { onNavigateTab("accounting") }
            )
        }
        if (transactions.isEmpty()) {
            item {
                EmptyStateCard(
                    message = "কোনো লেনদেন পাওয়া যায়নি",
                    hint = "নতুন আয়, ব্যয় বা বিনিয়োগ দাখিল করলে এখানে প্রদর্শিত হবে"
                )
            }
        } else {
            items(transactions.take(5)) { tx ->
                SectionCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${tx.typeEnum.labelBn}: ${tx.category.ifBlank { tx.description }}",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "ভাউচার: ${tx.voucherNumber} • ${PoishaUtils.formatShortDateBn(tx.createdAt)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = PoishaUtils.formatTaka(tx.amountPoisha),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(Modifier.height(4.dp))
                            StatusPill(tx.status, tx.statusEnum.labelBn)
                        }
                    }
                }
            }
        }

        item { Spacer(Modifier.height(24.dp)) }
    }
}

@Composable
private fun QuickActionChip(
    label: String,
    icon: ImageVector,
    onClick: () -> Unit
) {
    FilledTonalButton(
        onClick = onClick,
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp)
    ) {
        Icon(icon, contentDescription = label, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(6.dp))
        Text(label, style = MaterialTheme.typography.labelLarge)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun GuestDashboardScreen(
    onLoginClick: () -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            BrandHeaderCard(
                orgName = "বন্ধন বিজনেস গ্রুপ",
                tagline = "সম্মিলিত বিনিয়োগ, স্বচ্ছ হিসাব ও টেকসই সমৃদ্ধি",
                userName = "অতিথি মোড",
                roleLabel = "লগইন করা নেই"
            )
        }

        item {
            SectionCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "স্বাগতম! আপনার হিসাব দেখতে লগইন করুন",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "সদস্য, কালেক্টর, হিসাবরক্ষক বা অ্যাডমিন প্যানেলে প্রবেশ করতে নিচের বাটনে চাপুন।",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(Modifier.width(10.dp))
                    Button(
                        onClick = onLoginClick,
                        modifier = Modifier.testTag("guest_dashboard_login_button")
                    ) {
                        Icon(Icons.Default.Login, contentDescription = "লগইন", modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("লগইন")
                    }
                }
            }
        }

        item {
            SectionHeader(title = "সংগঠনের সারসংক্ষেপ (লগইন সাপেক্ষ)")
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    StatKpiCard(
                        title = "মোট বিনিয়োগ মূলধন",
                        value = PoishaUtils.formatTaka(0L, showDecimal = false),
                        subtitle = "রিয়েল ডেটা দেখতে লগইন করুন",
                        icon = Icons.Default.Savings,
                        accentColor = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.weight(1f),
                        onClick = onLoginClick
                    )
                    StatKpiCard(
                        title = "মোট সদস্য ও ব্যবসা",
                        value = "০ জন",
                        subtitle = "সক্রিয় ব্যবসা: ০টি",
                        icon = Icons.Default.Group,
                        modifier = Modifier.weight(1f),
                        onClick = onLoginClick
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    StatKpiCard(
                        title = "মোট আয় ও ব্যয়",
                        value = PoishaUtils.formatTaka(0L, showDecimal = false),
                        subtitle = "ডাবল-এন্ট্রি লেজার সুরক্ষিত",
                        icon = Icons.AutoMirrored.Filled.TrendingUp,
                        accentColor = BondhonSemanticColors.IncomeGreen,
                        modifier = Modifier.weight(1f),
                        onClick = onLoginClick
                    )
                    StatKpiCard(
                        title = "নগদ ও ব্যাংক স্থিতি",
                        value = PoishaUtils.formatTaka(0L, showDecimal = false),
                        subtitle = "ক্যাশবুক ও ব্যাংকবুক",
                        icon = Icons.Default.AccountBalance,
                        accentColor = MaterialTheme.colorScheme.tertiary,
                        modifier = Modifier.weight(1f),
                        onClick = onLoginClick
                    )
                }
            }
        }

        item {
            SectionHeader(title = "দ্রুত কার্যক্রম")
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                QuickActionChip("সদস্য ও অ্যাডমিন লগইন", Icons.Default.Login, onLoginClick)
                QuickActionChip("বিনিয়োগ ও চাঁদা", Icons.Default.Payments, onLoginClick)
                QuickActionChip("ঋণ ও কিস্তি", Icons.Default.CreditScore, onLoginClick)
                QuickActionChip("হিসাব ও জার্নাল", Icons.Default.AccountBalanceWallet, onLoginClick)
                QuickActionChip("নোটিশ ও সভা", Icons.Default.Campaign, onLoginClick)
            }
        }

        item {
            EmptyStateCard(
                message = "নিরাপত্তার স্বার্থে আর্থিক তথ্য লগইন ছাড়া প্রদর্শিত হয় না",
                hint = "উপরে 'লগইন' বাটনে চাপ দিয়ে আপনার Firebase অ্যাকাউন্ট দিয়ে প্রবেশ করুন।",
                icon = Icons.Default.Notifications
            )
        }
    }
}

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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.PieChart
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.PoishaUtils
import com.example.data.model.TxStatus
import com.example.data.model.TxType
import com.example.export.ReportExportManager
import com.example.export.ReportTable
import com.example.ui.components.DropdownSelector
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.ExportActionRow
import com.example.ui.components.SectionCard
import com.example.ui.components.TakaTextField
import com.example.ui.theme.BondhonSemanticColors
import com.example.ui.viewmodel.BondhonViewModel

enum class ReportKind(val labelBn: String) {
    MEMBER_STATEMENT("সদস্য ব্যক্তিগত বিবরণী"),
    INCOME_EXPENSE("আয় ও ব্যয় প্রতিবেদন"),
    CASH_BANK_BOOK("ক্যাশবুক ও ব্যাংকবুক"),
    LOAN_INSTALLMENT("ঋণ ও কিস্তি প্রতিবেদন"),
    CONSOLIDATED_FINANCIAL("ব্যবসায়িক ও সমন্বিত আর্থিক বিবরণী")
}

@Composable
fun ProfitAndReportsScreen(viewModel: BondhonViewModel, currentUserId: String) {
    val perms by viewModel.permissions.collectAsStateWithLifecycle()
    val org by viewModel.organization.collectAsStateWithLifecycle()
    val distributions by viewModel.profitDistributions.collectAsStateWithLifecycle()
    val members by viewModel.members.collectAsStateWithLifecycle()
    val businesses by viewModel.businesses.collectAsStateWithLifecycle()
    val accounts by viewModel.accounts.collectAsStateWithLifecycle()
    val transactions by viewModel.transactions.collectAsStateWithLifecycle()
    val loans by viewModel.loans.collectAsStateWithLifecycle()
    val metrics by viewModel.dashboardMetrics.collectAsStateWithLifecycle()

    var selectedTab by remember { mutableIntStateOf(0) }

    Column(modifier = Modifier.fillMaxSize()) {
        TabRow(selectedTabIndex = selectedTab) {
            Tab(selected = selectedTab == 0, onClick = { selectedTab = 0 }, text = { Text("রিপোর্ট ও এক্সপোর্ট") })
            Tab(selected = selectedTab == 1, onClick = { selectedTab = 1 }, text = { Text("মুনাফা বণ্টন") })
        }

        when (selectedTab) {
            0 -> {
                val context = LocalContext.current
                val availableReports = remember(perms) {
                    if (perms.role.key == "member") {
                        listOf(ReportKind.MEMBER_STATEMENT, ReportKind.LOAN_INSTALLMENT)
                    } else {
                        ReportKind.entries
                    }
                }
                var selectedReport by remember(availableReports) { mutableStateOf(availableReports.first()) }
                var selectedMember by remember(members) {
                    mutableStateOf(members.firstOrNull { it.uid == currentUserId } ?: members.firstOrNull())
                }

                val reportTable = remember(
                    selectedReport, selectedMember, members, businesses, accounts, transactions, loans, metrics, org
                ) {
                    when (selectedReport) {
                        ReportKind.MEMBER_STATEMENT -> {
                            val m = selectedMember
                            val mTxs = if (m != null) transactions.filter { it.memberId == m.id } else emptyList()
                            ReportTable(
                                title = "সদস্য ব্যক্তিগত আর্থিক বিবরণী",
                                subtitle = m?.let { "${it.fullName} (${it.memberCode})" } ?: "সকল সদস্য",
                                summaryLines = listOf(
                                    "মোট মূলধন" to PoishaUtils.formatTaka(m?.totalCapitalPoisha ?: 0L),
                                    "অর্জিত মুনাফা" to PoishaUtils.formatTaka(m?.totalProfitEarnedPoisha ?: 0L),
                                    "অগ্রিম জমা" to PoishaUtils.formatTaka(m?.advanceDepositPoisha ?: 0L)
                                ),
                                headers = listOf("তারিখ", "ধরন", "বিবরণ", "পরিমাণ", "অবস্থা"),
                                rows = mTxs.map {
                                    listOf(
                                        PoishaUtils.formatShortDateBn(it.createdAt),
                                        it.typeEnum.labelBn,
                                        it.description.ifBlank { it.category },
                                        PoishaUtils.formatTaka(it.amountPoisha),
                                        it.statusEnum.labelBn
                                    )
                                }
                            )
                        }

                        ReportKind.INCOME_EXPENSE -> {
                            val ieTxs = transactions.filter {
                                it.status == TxStatus.POSTED.key &&
                                    (it.txType == TxType.INCOME.key || it.txType == TxType.EXPENSE.key)
                            }
                            ReportTable(
                                title = "আয় ও ব্যয় প্রতিবেদন",
                                subtitle = "সংগঠন ও ব্যবসাভিত্তিক অনুমোদিত আয়-ব্যয়",
                                summaryLines = listOf(
                                    "মোট আয়" to PoishaUtils.formatTaka(metrics.totalIncomePoisha),
                                    "মোট ব্যয়" to PoishaUtils.formatTaka(metrics.totalExpensePoisha),
                                    "নিট লাভ/ক্ষতি" to PoishaUtils.formatTaka(metrics.netProfitPoisha)
                                ),
                                headers = listOf("তারিখ", "ভাউচার", "ধরন", "খাত", "পরিমাণ"),
                                rows = ieTxs.map {
                                    listOf(
                                        PoishaUtils.formatShortDateBn(it.createdAt),
                                        it.voucherNumber,
                                        it.typeEnum.labelBn,
                                        it.category,
                                        PoishaUtils.formatTaka(it.amountPoisha)
                                    )
                                }
                            )
                        }

                        ReportKind.CASH_BANK_BOOK -> {
                            ReportTable(
                                title = "ক্যাশবুক ও ব্যাংকবুক",
                                subtitle = "সকল নগদ ও ব্যাংক হিসাবের স্থিতি",
                                summaryLines = listOf(
                                    "মোট নগদ স্থিতি" to PoishaUtils.formatTaka(metrics.cashBalancePoisha),
                                    "মোট ব্যাংক স্থিতি" to PoishaUtils.formatTaka(metrics.bankBalancePoisha),
                                    "সর্বমোট তারল্য" to PoishaUtils.formatTaka(metrics.cashBalancePoisha + metrics.bankBalancePoisha)
                                ),
                                headers = listOf("হিসাবের নাম", "ধরন", "ব্যাংক/নম্বর", "বর্তমান স্থিতি"),
                                rows = accounts.map {
                                    listOf(
                                        it.name,
                                        if (it.accountType == "CASH") "নগদ" else "ব্যাংক",
                                        if (it.accountType == "BANK") "${it.bankName} ${it.accountNumber}" else "ক্যাশ ভল্ট",
                                        PoishaUtils.formatTaka(it.balancePoisha)
                                    )
                                }
                            )
                        }

                        ReportKind.LOAN_INSTALLMENT -> {
                            ReportTable(
                                title = "ঋণ ও কিস্তি প্রতিবেদন",
                                subtitle = "সদস্যদের ঋণ বিতরণ ও আদায়ের বিবরণী",
                                summaryLines = listOf(
                                    "চলমান ঋণ সংখ্যা" to "${PoishaUtils.toBengaliDigits(metrics.activeLoansCount.toString())}টি",
                                    "মোট বকেয়া ঋণ" to PoishaUtils.formatTaka(metrics.activeLoansRemainingPoisha)
                                ),
                                headers = listOf("সদস্য", "মূল ঋণ", "মোট প্রদেয়", "পরিশোধিত", "বকেয়া", "অবস্থা"),
                                rows = loans.map {
                                    listOf(
                                        it.memberName,
                                        PoishaUtils.formatTaka(it.principalPoisha),
                                        PoishaUtils.formatTaka(it.totalPayablePoisha),
                                        PoishaUtils.formatTaka(it.paidPoisha),
                                        PoishaUtils.formatTaka(it.remainingPoisha),
                                        it.statusEnum.labelBn
                                    )
                                }
                            )
                        }

                        ReportKind.CONSOLIDATED_FINANCIAL -> {
                            val totalAssets = metrics.cashBalancePoisha + metrics.bankBalancePoisha + metrics.activeLoansRemainingPoisha
                            val totalEquity = metrics.totalInvestmentCapitalPoisha + org.reserveFundPoisha + org.retainedEarningsPoisha
                            ReportTable(
                                title = "সমন্বিত লাভ-ক্ষতি ও স্থিতিপত্র (Balance Sheet)",
                                subtitle = "বন্ধন বিজনেস গ্রুপ - ব্যবসাভিত্তিক সারসংক্ষেপ",
                                summaryLines = listOf(
                                    "মোট সম্পদ (নগদ + ব্যাংক + প্রাপ্য ঋণ)" to PoishaUtils.formatTaka(totalAssets),
                                    "মোট ইক্যুইটি ও রিজার্ভ" to PoishaUtils.formatTaka(totalEquity),
                                    "সমন্বিত নিট লাভ/ক্ষতি" to PoishaUtils.formatTaka(metrics.netProfitPoisha)
                                ),
                                headers = listOf("ব্যবসার নাম", "বরাদ্দ মূলধন", "মোট আয়", "মোট ব্যয়", "নিট লাভ/ক্ষতি"),
                                rows = businesses.map {
                                    listOf(
                                        it.name,
                                        PoishaUtils.formatTaka(it.allocatedCapitalPoisha),
                                        PoishaUtils.formatTaka(it.totalIncomePoisha),
                                        PoishaUtils.formatTaka(it.totalExpensePoisha),
                                        PoishaUtils.formatTaka(it.netProfitPoisha)
                                    )
                                }
                            )
                        }
                    }
                }

                LazyColumn(
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item {
                        SectionCard {
                            DropdownSelector(
                                label = "রিপোর্টের ধরন",
                                options = availableReports,
                                selected = selectedReport,
                                labelProvider = { it.labelBn },
                                onSelected = { selectedReport = it }
                            )
                            if (selectedReport == ReportKind.MEMBER_STATEMENT && members.isNotEmpty()) {
                                Spacer(Modifier.height(10.dp))
                                DropdownSelector(
                                    label = "সদস্য নির্বাচন",
                                    options = members,
                                    selected = selectedMember,
                                    labelProvider = { "${it.fullName} (${it.memberCode})" },
                                    onSelected = { selectedMember = it }
                                )
                            }
                            Spacer(Modifier.height(12.dp))
                            ExportActionRow(
                                onPdfClick = {
                                    val file = ReportExportManager.generateBengaliPdf(
                                        context,
                                        "bondhon_${selectedReport.name.lowercase()}",
                                        reportTable
                                    )
                                    ReportExportManager.shareFile(context, file, "application/pdf", "বাংলা PDF শেয়ার করুন")
                                },
                                onExcelClick = {
                                    val file = ReportExportManager.generateExcelXlsx(
                                        context,
                                        "bondhon_${selectedReport.name.lowercase()}",
                                        reportTable
                                    )
                                    ReportExportManager.shareFile(
                                        context,
                                        file,
                                        "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                                        "Excel (.xlsx) শেয়ার করুন"
                                    )
                                },
                                onCsvClick = {
                                    val file = ReportExportManager.generateCsv(
                                        context,
                                        "bondhon_${selectedReport.name.lowercase()}",
                                        reportTable
                                    )
                                    ReportExportManager.shareFile(context, file, "text/csv", "CSV শেয়ার করুন")
                                },
                                onPrintClick = { ReportExportManager.printReport(context, reportTable) }
                            )
                        }
                    }

                    item {
                        SectionCard {
                            Text(reportTable.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text(reportTable.subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Spacer(Modifier.height(8.dp))
                            reportTable.summaryLines.forEach { (k, v) ->
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text(k, style = MaterialTheme.typography.bodySmall)
                                    Text(v, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }

                    if (reportTable.rows.isEmpty()) {
                        item {
                            EmptyStateCard(
                                message = "এই রিপোর্টে এখনো কোনো তথ্য নেই",
                                icon = Icons.Default.Assessment
                            )
                        }
                    } else {
                        items(reportTable.rows) { row ->
                            SectionCard {
                                reportTable.headers.forEachIndexed { idx, header ->
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                        Text(header, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        Text(row.getOrElse(idx) { "" }, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            1 -> {
                var periodLabel by remember { mutableStateOf("") }
                var totalProfitStr by remember { mutableStateOf("") }
                var memberPctStr by remember { mutableStateOf("60") }
                var reservePctStr by remember { mutableStateOf("20") }
                var reinvestPctStr by remember { mutableStateOf("20") }

                val mPct = PoishaUtils.toEnglishDigits(memberPctStr).toIntOrNull() ?: 0
                val rPct = PoishaUtils.toEnglishDigits(reservePctStr).toIntOrNull() ?: 0
                val iPct = PoishaUtils.toEnglishDigits(reinvestPctStr).toIntOrNull() ?: 0
                val totalPct = mPct + rPct + iPct
                val isPctValid = totalPct == 100 && mPct >= 0 && rPct >= 0 && iPct >= 0
                val profitPoisha = PoishaUtils.parseTakaToPoisha(totalProfitStr) ?: 0L

                LazyColumn(
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item {
                        SectionCard {
                            Text("সংরক্ষিত আয় ও রিজার্ভ ফান্ড", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Spacer(Modifier.height(6.dp))
                            Text("রিজার্ভ ফান্ড: ${PoishaUtils.formatTaka(org.reserveFundPoisha)}")
                            Text("সংরক্ষিত আয় (Retained Earnings): ${PoishaUtils.formatTaka(org.retainedEarningsPoisha)}")
                        }
                    }

                    if (perms.canDistributeProfit) {
                        item {
                            SectionCard {
                                Text("নতুন মুনাফা বণ্টন পরিকল্পনা", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Spacer(Modifier.height(8.dp))
                                OutlinedTextField(
                                    value = periodLabel,
                                    onValueChange = { periodLabel = it },
                                    label = { Text("সময়কাল (যেমন: ২০২৬ বার্ষিক)") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Spacer(Modifier.height(8.dp))
                                TakaTextField(value = totalProfitStr, onValueChange = { totalProfitStr = it }, label = "বণ্টনযোগ্য মোট মুনাফা")
                                Spacer(Modifier.height(8.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedTextField(
                                        value = memberPctStr,
                                        onValueChange = { memberPctStr = it },
                                        label = { Text("সদস্য %") },
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                        singleLine = true,
                                        modifier = Modifier.weight(1f)
                                    )
                                    OutlinedTextField(
                                        value = reservePctStr,
                                        onValueChange = { reservePctStr = it },
                                        label = { Text("রিজার্ভ %") },
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                        singleLine = true,
                                        modifier = Modifier.weight(1f)
                                    )
                                    OutlinedTextField(
                                        value = reinvestPctStr,
                                        onValueChange = { reinvestPctStr = it },
                                        label = { Text("পুনঃবিনিয়োগ %") },
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                        singleLine = true,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    text = "মোট অনুপাত: ${PoishaUtils.toBengaliDigits(totalPct.toString())}% ${if (isPctValid) "(সঠিক)" else "(অবশ্যই ১০০% হতে হবে)"}",
                                    color = if (isPctValid) BondhonSemanticColors.IncomeGreen else BondhonSemanticColors.ExpenseRed,
                                    fontWeight = FontWeight.Bold
                                )
                                Spacer(Modifier.height(10.dp))
                                Button(
                                    onClick = {
                                        viewModel.executeProfitDistribution(periodLabel, profitPoisha, mPct, rPct, iPct)
                                        periodLabel = ""
                                        totalProfitStr = ""
                                    },
                                    enabled = isPctValid && profitPoisha > 0 && periodLabel.isNotBlank(),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("execute_profit_distribution_btn")
                                ) {
                                    Text("আনুপাতিক মুনাফা বণ্টন কার্যকর করুন")
                                }
                            }
                        }
                    }

                    item {
                        Text("অনুমোদিত মুনাফা বণ্টনের ইতিহাস", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    }
                    if (distributions.isEmpty()) {
                        item {
                            EmptyStateCard(
                                message = "এখনো কোনো মুনাফা বণ্টন হয়নি",
                                icon = Icons.Default.PieChart
                            )
                        }
                    } else {
                        items(distributions, key = { it.id }) { dist ->
                            SectionCard {
                                Text(dist.periodLabel, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Text("মোট বণ্টন: ${PoishaUtils.formatTaka(dist.totalProfitPoisha)} (${PoishaUtils.toBengaliDigits(dist.recipientCount.toString())} জন সদস্য)")
                                HorizontalDivider(Modifier.padding(vertical = 6.dp))
                                Text(
                                    "সদস্য (${dist.memberSharePercent}%): ${PoishaUtils.formatTaka(dist.memberSharePoisha)} | রিজার্ভ (${dist.reserveFundPercent}%): ${PoishaUtils.formatTaka(dist.reserveFundPoisha)} | পুনঃবিনিয়োগ (${dist.reinvestmentPercent}%): ${PoishaUtils.formatTaka(dist.reinvestmentPoisha)}",
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

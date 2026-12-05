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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CreditScore
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.PoishaUtils
import com.example.data.model.Loan
import com.example.data.model.LoanStatus
import com.example.export.ReportExportManager
import com.example.export.ReportTable
import com.example.ui.components.DropdownSelector
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.ExportActionRow
import com.example.ui.components.SectionCard
import com.example.ui.components.StatusPill
import com.example.ui.components.TakaTextField
import com.example.ui.theme.BondhonSemanticColors
import com.example.ui.viewmodel.BondhonViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun LoansAndDuesScreen(
    viewModel: BondhonViewModel,
    currentUserId: String,
    openApplyLoanOnStart: Boolean = false,
    openCollectDueOnStart: Boolean = false,
    onConsumeQuickAction: () -> Unit = {}
) {
    val perms by viewModel.permissions.collectAsStateWithLifecycle()
    val loans by viewModel.loans.collectAsStateWithLifecycle()
    val dues by viewModel.dues.collectAsStateWithLifecycle()
    val members by viewModel.members.collectAsStateWithLifecycle()
    val accounts by viewModel.accounts.collectAsStateWithLifecycle()
    val org by viewModel.organization.collectAsStateWithLifecycle()

    var selectedTab by remember(openCollectDueOnStart) { mutableIntStateOf(if (openCollectDueOnStart) 1 else 0) }
    var showApplyLoanDialog by remember(openApplyLoanOnStart) { mutableStateOf(openApplyLoanOnStart) }
    var showCollectDueDialog by remember(openCollectDueOnStart) { mutableStateOf(openCollectDueOnStart) }
    var disburseTargetLoan by remember { mutableStateOf<Loan?>(null) }
    var collectLoanTarget by remember { mutableStateOf<Loan?>(null) }
    var scheduleLoanDetail by remember { mutableStateOf<Loan?>(null) }

    Scaffold(
        floatingActionButton = {
            if (selectedTab == 0) {
                FloatingActionButton(
                    onClick = { showApplyLoanDialog = true },
                    modifier = Modifier.testTag("apply_loan_fab")
                ) { Icon(Icons.Default.Add, contentDescription = "ঋণের আবেদন") }
            } else if (perms.canCollectDuesAndInstallments) {
                FloatingActionButton(
                    onClick = { showCollectDueDialog = true },
                    modifier = Modifier.testTag("collect_due_fab")
                ) { Icon(Icons.Default.Add, contentDescription = "চাঁদা আদায়") }
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            TabRow(selectedTabIndex = selectedTab) {
                Tab(selected = selectedTab == 0, onClick = { selectedTab = 0 }, text = { Text("ঋণ ব্যবস্থাপনা") })
                Tab(selected = selectedTab == 1, onClick = { selectedTab = 1 }, text = { Text("মাসিক চাঁদা ও জমা") })
            }

            when (selectedTab) {
                0 -> {
                    LazyColumn(
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (loans.isEmpty()) {
                            item {
                                EmptyStateCard(
                                    message = "কোনো ঋণের তথ্য নেই",
                                    hint = "নিচের + বাটনে ট্যাপ করে ঋণের আবেদন করা যাবে",
                                    icon = Icons.Default.CreditScore
                                )
                            }
                        } else {
                            items(loans, key = { it.id }) { loan ->
                                val progress = if (loan.totalPayablePoisha > 0) {
                                    (loan.paidPoisha.toFloat() / loan.totalPayablePoisha.toFloat()).coerceIn(0f, 1f)
                                } else 0f
                                SectionCard {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(loan.memberName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                            Text("উদ্দেশ্য: ${loan.purpose.ifBlank { "ব্যক্তিগত/ব্যবসায়িক" }}", style = MaterialTheme.typography.bodySmall)
                                        }
                                        StatusPill(loan.status, loan.statusEnum.labelBn)
                                    }
                                    Spacer(Modifier.height(8.dp))
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                        Text("মূল ঋণ: ${PoishaUtils.formatTaka(loan.principalPoisha, false)}")
                                        Text("মোট প্রদেয়: ${PoishaUtils.formatTaka(loan.totalPayablePoisha, false)}", fontWeight = FontWeight.Bold)
                                    }
                                    if (loan.status == LoanStatus.DISBURSED.key || loan.status == LoanStatus.COMPLETED.key) {
                                        Spacer(Modifier.height(6.dp))
                                        LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth())
                                        Spacer(Modifier.height(4.dp))
                                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                            Text("পরিশোধিত: ${PoishaUtils.formatTaka(loan.paidPoisha, false)}", color = BondhonSemanticColors.IncomeGreen)
                                            Text("অবশিষ্ট: ${PoishaUtils.formatTaka(loan.remainingPoisha, false)}", color = BondhonSemanticColors.ExpenseRed)
                                        }
                                    }
                                    Spacer(Modifier.height(8.dp))
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        OutlinedButton(
                                            onClick = { scheduleLoanDetail = loan },
                                            modifier = Modifier.weight(1f)
                                        ) { Text("বিবরণী / সূচি") }

                                        if (loan.status == LoanStatus.PENDING.key && perms.canApproveLoans && loan.submitterId != currentUserId) {
                                            Button(
                                                onClick = { disburseTargetLoan = loan },
                                                modifier = Modifier.weight(1f)
                                            ) { Text("অনুমোদন ও বিতরণ") }
                                        }

                                        if (loan.status == LoanStatus.DISBURSED.key && perms.canCollectDuesAndInstallments) {
                                            Button(
                                                onClick = { collectLoanTarget = loan },
                                                modifier = Modifier.weight(1f)
                                            ) { Text("কিস্তি আদায়") }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                1 -> {
                    val currentMonth = SimpleDateFormat("yyyy-MM", Locale.ENGLISH).format(Date())
                    val currentMonthDues = dues.filter { it.monthKey == currentMonth }
                    val collectedThisMonth = currentMonthDues.sumOf { it.paidAmountPoisha }
                    val expectedThisMonth = members.count { it.status == "ACTIVE" } * org.monthlyDueAmountPoisha

                    LazyColumn(
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        item {
                            SectionCard {
                                Text("মাসিক নির্ধারিত চাঁদা: ${PoishaUtils.formatTaka(org.monthlyDueAmountPoisha)}", fontWeight = FontWeight.Bold)
                                Spacer(Modifier.height(4.dp))
                                Text("চলতি মাস ($currentMonth) আদায়: ${PoishaUtils.formatTaka(collectedThisMonth)} / ${PoishaUtils.formatTaka(expectedThisMonth)}")
                            }
                        }
                        if (dues.isEmpty()) {
                            item {
                                EmptyStateCard(
                                    message = "কোনো চাঁদা আদায়ের রেকর্ড নেই",
                                    hint = "মাসিক চাঁদা বা অগ্রিম জমা আদায় করলে এখানে রিসিটসহ দেখা যাবে",
                                    icon = Icons.Default.Payments
                                )
                            }
                        } else {
                            items(dues, key = { it.id }) { due ->
                                SectionCard {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(due.memberName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                            Text("মাস: ${due.monthKey} • রিসিট: ${due.receiptNumber}", style = MaterialTheme.typography.bodySmall)
                                        }
                                        Column(horizontalAlignment = Alignment.End) {
                                            Text(PoishaUtils.formatTaka(due.paidAmountPoisha), fontWeight = FontWeight.Bold)
                                            Spacer(Modifier.height(4.dp))
                                            StatusPill(due.status, if (due.status == "PAID") "পরিশোধিত" else "আংশিক")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // Apply for Loan Dialog
    if (showApplyLoanDialog) {
        var selectedMember by remember { mutableStateOf(members.firstOrNull()) }
        var principalStr by remember { mutableStateOf("") }
        var interestPercentStr by remember { mutableStateOf("5") }
        var installmentsStr by remember { mutableStateOf("12") }
        var purpose by remember { mutableStateOf("") }

        AlertDialog(
            onDismissRequest = {
                showApplyLoanDialog = false
                onConsumeQuickAction()
            },
            title = { Text("নতুন ঋণের আবেদন") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    DropdownSelector(
                        label = "আবেদনকারী সদস্য",
                        options = members,
                        selected = selectedMember,
                        labelProvider = { "${it.fullName} (${it.memberCode})" },
                        onSelected = { selectedMember = it }
                    )
                    TakaTextField(value = principalStr, onValueChange = { principalStr = it }, label = "ঋণের পরিমাণ")
                    OutlinedTextField(
                        value = interestPercentStr,
                        onValueChange = { interestPercentStr = it },
                        label = { Text("সার্ভিস চার্জ / মুনাফা হার (%)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = installmentsStr,
                        onValueChange = { installmentsStr = it },
                        label = { Text("কিস্তির সংখ্যা (মাস)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true
                    )
                    OutlinedTextField(value = purpose, onValueChange = { purpose = it }, label = { Text("ঋণের উদ্দেশ্য") })
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val m = selectedMember
                        val principal = PoishaUtils.parseTakaToPoisha(principalStr) ?: 0L
                        val bps = ((PoishaUtils.toEnglishDigits(interestPercentStr).toDoubleOrNull() ?: 0.0) * 100).toInt()
                        val count = PoishaUtils.toEnglishDigits(installmentsStr).toIntOrNull() ?: 12
                        if (m != null && principal > 0) {
                            viewModel.submitLoanApplication(m.id, m.uid, m.fullName, principal, bps, count, purpose)
                            showApplyLoanDialog = false
                            onConsumeQuickAction()
                        }
                    }
                ) { Text("আবেদন জমা দিন") }
            },
            dismissButton = {
                TextButton(onClick = {
                    showApplyLoanDialog = false
                    onConsumeQuickAction()
                }) { Text("বাতিল") }
            }
        )
    }

    // Approve & Disburse Loan Dialog
    disburseTargetLoan?.let { loan ->
        var selectedAcc by remember { mutableStateOf(accounts.firstOrNull()) }
        AlertDialog(
            onDismissRequest = { disburseTargetLoan = null },
            title = { Text("ঋণ অনুমোদন ও বিতরণ") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("সদস্য: ${loan.memberName}")
                    Text("মূল ঋণ: ${PoishaUtils.formatTaka(loan.principalPoisha)}", fontWeight = FontWeight.Bold)
                    DropdownSelector(
                        label = "বিতরণের হিসাব (নগদ/ব্যাংক)",
                        options = accounts,
                        selected = selectedAcc,
                        labelProvider = { "${it.name} (${PoishaUtils.formatTaka(it.balancePoisha)})" },
                        onSelected = { selectedAcc = it }
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    selectedAcc?.let { viewModel.approveAndDisburseLoan(loan.id, it.id) }
                    disburseTargetLoan = null
                }) { Text("অনুমোদন ও বিতরণ করুন") }
            },
            dismissButton = { TextButton(onClick = { disburseTargetLoan = null }) { Text("বাতিল") } }
        )
    }

    // Collect Loan Installment Dialog
    collectLoanTarget?.let { loan ->
        var selectedAcc by remember { mutableStateOf(accounts.firstOrNull()) }
        var amountStr by remember {
            mutableStateOf((loan.installmentAmountPoisha / 100.0).toString())
        }
        AlertDialog(
            onDismissRequest = { collectLoanTarget = null },
            title = { Text("ঋণের কিস্তি আদায়: ${loan.memberName}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("অবশিষ্ট ঋণ: ${PoishaUtils.formatTaka(loan.remainingPoisha)}")
                    TakaTextField(value = amountStr, onValueChange = { amountStr = it }, label = "আদায়কৃত কিস্তি")
                    DropdownSelector(
                        label = "জমার হিসাব",
                        options = accounts,
                        selected = selectedAcc,
                        labelProvider = { "${it.name} (${PoishaUtils.formatTaka(it.balancePoisha)})" },
                        onSelected = { selectedAcc = it }
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    val poisha = PoishaUtils.parseTakaToPoisha(amountStr) ?: 0L
                    val acc = selectedAcc
                    if (poisha > 0 && acc != null) {
                        viewModel.collectLoanInstallment(loan.id, acc.id, poisha)
                        collectLoanTarget = null
                    }
                }) { Text("আদায় নিশ্চিত করুন") }
            },
            dismissButton = { TextButton(onClick = { collectLoanTarget = null }) { Text("বাতিল") } }
        )
    }

    // Loan Statement & Schedule Detail Dialog
    scheduleLoanDetail?.let { loan ->
        val context = LocalContext.current
        AlertDialog(
            onDismissRequest = { scheduleLoanDetail = null },
            title = { Text("ঋণ বিবরণী: ${loan.memberName}") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text("মূল ঋণ: ${PoishaUtils.formatTaka(loan.principalPoisha)}")
                    Text("মোট প্রদেয়: ${PoishaUtils.formatTaka(loan.totalPayablePoisha)}")
                    Text("পরিশোধিত: ${PoishaUtils.formatTaka(loan.paidPoisha)}")
                    Text("বকেয়া: ${PoishaUtils.formatTaka(loan.remainingPoisha)}", fontWeight = FontWeight.Bold)
                    HorizontalDivider()
                    Text("কিস্তি সূচি (${PoishaUtils.toBengaliDigits(loan.schedule.size.toString())}টি):", fontWeight = FontWeight.Bold)
                    loan.schedule.forEach { item ->
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("#${PoishaUtils.toBengaliDigits(item.installmentNo.toString())} • ${item.dueDate}", style = MaterialTheme.typography.bodySmall)
                            Text(
                                "${PoishaUtils.formatTaka(item.totalPoisha, false)} (${if (item.status == "PAID") "পরিশোধিত" else "বকেয়া"})",
                                style = MaterialTheme.typography.bodySmall,
                                color = if (item.status == "PAID") BondhonSemanticColors.IncomeGreen else BondhonSemanticColors.PendingAmber
                            )
                        }
                    }

                    val loanTable = ReportTable(
                        title = "সদস্য ঋণ ও কিস্তি বিবরণী",
                        subtitle = loan.memberName,
                        summaryLines = listOf(
                            "মূল ঋণ" to PoishaUtils.formatTaka(loan.principalPoisha),
                            "মোট প্রদেয়" to PoishaUtils.formatTaka(loan.totalPayablePoisha),
                            "পরিশোধিত" to PoishaUtils.formatTaka(loan.paidPoisha),
                            "বকেয়া" to PoishaUtils.formatTaka(loan.remainingPoisha)
                        ),
                        headers = listOf("কিস্তি নং", "তারিখ", "কিস্তির পরিমাণ", "পরিশোধ", "অবস্থা"),
                        rows = loan.schedule.map {
                            listOf(
                                PoishaUtils.toBengaliDigits(it.installmentNo.toString()),
                                it.dueDate,
                                PoishaUtils.formatTaka(it.totalPoisha),
                                PoishaUtils.formatTaka(it.paidPoisha),
                                if (it.status == "PAID") "পরিশোধিত" else "অপেক্ষমাণ"
                            )
                        }
                    )
                    ExportActionRow(
                        onPdfClick = {
                            val file = ReportExportManager.generateBengaliPdf(context, "loan_${loan.id.take(6)}", loanTable)
                            ReportExportManager.shareFile(context, file, "application/pdf", "PDF শেয়ার করুন")
                        },
                        onExcelClick = {
                            val file = ReportExportManager.generateExcelXlsx(context, "loan_${loan.id.take(6)}", loanTable)
                            ReportExportManager.shareFile(context, file, "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet", "Excel শেয়ার করুন")
                        },
                        onCsvClick = {
                            val file = ReportExportManager.generateCsv(context, "loan_${loan.id.take(6)}", loanTable)
                            ReportExportManager.shareFile(context, file, "text/csv", "CSV শেয়ার করুন")
                        },
                        onPrintClick = { ReportExportManager.printReport(context, loanTable) }
                    )
                }
            },
            confirmButton = { TextButton(onClick = { scheduleLoanDetail = null }) { Text("বন্ধ করুন") } }
        )
    }

    // Collect Monthly Due / Advance Deposit Dialog
    if (showCollectDueDialog) {
        var selectedMember by remember { mutableStateOf(members.firstOrNull()) }
        var selectedAcc by remember { mutableStateOf(accounts.firstOrNull()) }
        var monthKey by remember { mutableStateOf(SimpleDateFormat("yyyy-MM", Locale.ENGLISH).format(Date())) }
        var amountStr by remember { mutableStateOf((org.monthlyDueAmountPoisha / 100.0).toString()) }
        var isAdvance by remember { mutableStateOf(false) }

        AlertDialog(
            onDismissRequest = {
                showCollectDueDialog = false
                onConsumeQuickAction()
            },
            title = { Text("মাসিক চাঁদা ও অগ্রিম জমা আদায়") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    DropdownSelector(
                        label = "সদস্য",
                        options = members,
                        selected = selectedMember,
                        labelProvider = { "${it.fullName} (${it.memberCode})" },
                        onSelected = { selectedMember = it }
                    )
                    OutlinedTextField(value = monthKey, onValueChange = { monthKey = it }, label = { Text("মাস (YYYY-MM)") }, singleLine = true)
                    TakaTextField(value = amountStr, onValueChange = { amountStr = it }, label = "আদায়কৃত চাঁদা")
                    DropdownSelector(
                        label = "জমার হিসাব",
                        options = accounts,
                        selected = selectedAcc,
                        labelProvider = { "${it.name} (${PoishaUtils.formatTaka(it.balancePoisha)})" },
                        onSelected = { selectedAcc = it }
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = isAdvance, onCheckedChange = { isAdvance = it })
                        Text("অগ্রিম জমা হিসেবে গণ্য করুন")
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    val m = selectedMember
                    val acc = selectedAcc
                    val poisha = PoishaUtils.parseTakaToPoisha(amountStr) ?: 0L
                    if (m != null && acc != null && poisha > 0 && monthKey.isNotBlank()) {
                        viewModel.collectMonthlyDue(m.id, monthKey, acc.id, poisha, isAdvance)
                        showCollectDueDialog = false
                        onConsumeQuickAction()
                    }
                }) { Text("রিসিটসহ সংরক্ষণ করুন") }
            },
            dismissButton = {
                TextButton(onClick = {
                    showCollectDueDialog = false
                    onConsumeQuickAction()
                }) { Text("বাতিল") }
            }
        )
    }
}

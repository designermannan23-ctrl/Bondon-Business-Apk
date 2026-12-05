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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Book
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.PoishaUtils
import com.example.data.model.Business
import com.example.data.model.FinancialAccount
import com.example.data.model.Member
import com.example.data.model.TxStatus
import com.example.data.model.TxType
import com.example.ui.components.DropdownSelector
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.SectionCard
import com.example.ui.components.StatusPill
import com.example.ui.components.TakaTextField
import com.example.ui.theme.BondhonSemanticColors
import com.example.ui.viewmodel.BondhonViewModel

@Composable
fun AccountingScreen(
    viewModel: BondhonViewModel,
    currentUserId: String,
    initialTxTypeDialog: TxType? = null,
    onConsumeInitialDialog: () -> Unit = {}
) {
    val perms by viewModel.permissions.collectAsStateWithLifecycle()
    val transactions by viewModel.transactions.collectAsStateWithLifecycle()
    val accounts by viewModel.accounts.collectAsStateWithLifecycle()
    val businesses by viewModel.businesses.collectAsStateWithLifecycle()
    val members by viewModel.members.collectAsStateWithLifecycle()
    val journals by viewModel.journalEntries.collectAsStateWithLifecycle()
    val reconciliations by viewModel.reconciliations.collectAsStateWithLifecycle()

    var selectedTab by remember { mutableIntStateOf(0) }
    var statusFilter by remember { mutableStateOf("ALL") }

    var showNewTxDialog by remember(initialTxTypeDialog) { mutableStateOf(initialTxTypeDialog != null) }
    var presetTxType by remember(initialTxTypeDialog) { mutableStateOf(initialTxTypeDialog ?: TxType.INCOME) }
    var showNewAccountDialog by remember { mutableStateOf(false) }
    var reconcileTarget by remember { mutableStateOf<FinancialAccount?>(null) }
    var rejectTargetId by remember { mutableStateOf<String?>(null) }
    var reverseTargetId by remember { mutableStateOf<String?>(null) }

    val canCreateTx = perms.canEnterBusinessIncomeExpense || perms.canViewAccountingAndReconcile || perms.canCollectDuesAndInstallments

    Scaffold(
        floatingActionButton = {
            when (selectedTab) {
                0 -> if (canCreateTx) {
                    FloatingActionButton(
                        onClick = {
                            presetTxType = TxType.INCOME
                            showNewTxDialog = true
                        },
                        modifier = Modifier.testTag("new_tx_fab")
                    ) { Icon(Icons.Default.Add, contentDescription = "নতুন লেনদেন") }
                }
                1 -> if (perms.canViewAccountingAndReconcile) {
                    FloatingActionButton(
                        onClick = { showNewAccountDialog = true },
                        modifier = Modifier.testTag("new_account_fab")
                    ) { Icon(Icons.Default.Add, contentDescription = "নতুন ক্যাশ/ব্যাংক হিসাব") }
                }
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            TabRow(selectedTabIndex = selectedTab) {
                Tab(selected = selectedTab == 0, onClick = { selectedTab = 0 }, text = { Text("লেনদেন ও অনুমোদন") })
                if (perms.canViewAccountingAndReconcile) {
                    Tab(selected = selectedTab == 1, onClick = { selectedTab = 1 }, text = { Text("ক্যাশ ও ব্যাংক") })
                    Tab(selected = selectedTab == 2, onClick = { selectedTab = 2 }, text = { Text("জার্নাল খাতা") })
                }
            }

            when (selectedTab) {
                0 -> {
                    val filteredTxs = remember(transactions, statusFilter) {
                        if (statusFilter == "ALL") transactions
                        else transactions.filter { it.status == statusFilter }
                    }
                    LazyColumn(
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        item {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                FilterChip(selected = statusFilter == "ALL", onClick = { statusFilter = "ALL" }, label = { Text("সকল") })
                                FilterChip(selected = statusFilter == "PENDING", onClick = { statusFilter = "PENDING" }, label = { Text("অপেক্ষমাণ") })
                                FilterChip(selected = statusFilter == "POSTED", onClick = { statusFilter = "POSTED" }, label = { Text("অনুমোদিত") })
                            }
                        }
                        if (filteredTxs.isEmpty()) {
                            item {
                                EmptyStateCard(
                                    message = "কোনো লেনদেন নেই",
                                    hint = "দাখিলকৃত সব লেনদেন প্রথমে অপেক্ষমাণ (PENDING) থাকে",
                                    icon = Icons.Default.ReceiptLong
                                )
                            }
                        } else {
                            items(filteredTxs, key = { it.id }) { tx ->
                                SectionCard {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "${tx.typeEnum.labelBn} • ${tx.category.ifBlank { tx.voucherNumber }}",
                                                style = MaterialTheme.typography.titleMedium,
                                                fontWeight = FontWeight.Bold
                                            )
                                            if (tx.description.isNotBlank()) {
                                                Text(tx.description, style = MaterialTheme.typography.bodySmall)
                                            }
                                            Text(
                                                "দাখিলকারী: ${tx.submitterName.ifBlank { tx.submitterId }} • ${PoishaUtils.formatDateBn(tx.createdAt)}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                            if (tx.receiptUrl.isNotBlank()) {
                                                Text(
                                                    "রিসিট লিংক: ${tx.receiptUrl}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.primary
                                                )
                                            }
                                        }
                                        Column(horizontalAlignment = Alignment.End) {
                                            Text(
                                                text = PoishaUtils.formatTaka(tx.amountPoisha),
                                                style = MaterialTheme.typography.titleMedium,
                                                fontWeight = FontWeight.Bold
                                            )
                                            Spacer(Modifier.height(4.dp))
                                            StatusPill(tx.status, tx.statusEnum.labelBn)
                                        }
                                    }

                                    if (tx.status == TxStatus.PENDING.key && perms.canApprovePendingTransactions) {
                                        Spacer(Modifier.height(10.dp))
                                        HorizontalDivider()
                                        Spacer(Modifier.height(8.dp))
                                        val isOwnSubmission = tx.submitterId == currentUserId
                                        if (isOwnSubmission) {
                                            Text(
                                                text = "মেকার-চেকার নীতি: নিজের দাখিলকৃত লেনদেন নিজে অনুমোদন করা যাবে না।",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = BondhonSemanticColors.PendingAmber
                                            )
                                        } else {
                                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                Button(
                                                    onClick = { viewModel.approveTransaction(tx.id) },
                                                    modifier = Modifier.weight(1f).testTag("approve_tx_${tx.id}")
                                                ) { Text("অনুমোদন ও পোস্ট") }
                                                OutlinedButton(
                                                    onClick = { rejectTargetId = tx.id },
                                                    modifier = Modifier.weight(1f).testTag("reject_tx_${tx.id}")
                                                ) { Text("বাতিল") }
                                            }
                                        }
                                    } else if (tx.status == TxStatus.POSTED.key && perms.canApprovePendingTransactions && tx.txType != TxType.REVERSAL.key) {
                                        Spacer(Modifier.height(8.dp))
                                        OutlinedButton(
                                            onClick = { reverseTargetId = tx.id },
                                            modifier = Modifier.fillMaxWidth()
                                        ) { Text("রিভার্সাল (সংশোধনী) এন্ট্রি তৈরি করুন") }
                                    }
                                }
                            }
                        }
                    }
                }

                1 -> {
                    LazyColumn(
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (accounts.isEmpty()) {
                            item {
                                EmptyStateCard(
                                    message = "কোনো ক্যাশ বা ব্যাংক হিসাব নেই",
                                    hint = "হিসাবরক্ষক বা অ্যাডমিন নতুন ক্যাশ/ব্যাংক হিসাব যোগ করুন",
                                    icon = Icons.Default.AccountBalance
                                )
                            }
                        } else {
                            items(accounts, key = { it.id }) { acc ->
                                SectionCard {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(acc.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                            Text(
                                                if (acc.accountType == "BANK") "${acc.bankName} • ${acc.accountNumber}" else "নগদ ক্যাশ হিসাব",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        Text(
                                            text = PoishaUtils.formatTaka(acc.balancePoisha),
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                    if (acc.accountType == "BANK") {
                                        Spacer(Modifier.height(8.dp))
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                "সর্বশেষ মিলানো: ${PoishaUtils.formatTaka(acc.lastReconciledBalancePoisha)}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                            OutlinedButton(onClick = { reconcileTarget = acc }) {
                                                Text("রিকনসিলিয়েশন")
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        if (reconciliations.isNotEmpty()) {
                            item {
                                Text(
                                    "সাম্প্রতিক ব্যাংক রিকনসিলিয়েশন",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(top = 8.dp)
                                )
                            }
                            items(reconciliations, key = { it.id }) { rec ->
                                SectionCard {
                                    Text("${rec.accountName} • তারিখ: ${rec.statementDate}", fontWeight = FontWeight.Bold)
                                    Text("স্টেটমেন্ট: ${PoishaUtils.formatTaka(rec.bankStatementBalancePoisha)} | বই: ${PoishaUtils.formatTaka(rec.bookBalancePoisha)}")
                                    Text(
                                        "পার্থক্য: ${PoishaUtils.formatTaka(rec.differencePoisha)}",
                                        color = if (rec.differencePoisha == 0L) BondhonSemanticColors.IncomeGreen else BondhonSemanticColors.ExpenseRed,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                        }
                    }
                }

                2 -> {
                    LazyColumn(
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (journals.isEmpty()) {
                            item {
                                EmptyStateCard(
                                    message = "জার্নাল খাতা খালি",
                                    hint = "অনুমোদিত লেনদেনের দ্বি-তরফা জার্নাল স্বয়ংক্রিয়ভাবে এখানে সংরক্ষিত হয়",
                                    icon = Icons.Default.Book
                                )
                            }
                        } else {
                            items(journals, key = { it.id }) { entry ->
                                SectionCard {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = "${entry.voucherNumber} • ${entry.description}",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.weight(1f)
                                        )
                                        StatusPill(
                                            if (entry.entryType == "REVERSAL") "REVERSED" else "POSTED",
                                            if (entry.entryType == "REVERSAL") "রিভার্সাল" else "পোস্টেড"
                                        )
                                    }
                                    Spacer(Modifier.height(6.dp))
                                    entry.lines.forEach { line ->
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text(line.accountName, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                                            Text(
                                                text = if (line.debitPoisha > 0) "ডেবিট ${PoishaUtils.formatTaka(line.debitPoisha)}"
                                                else "ক্রেডিট ${PoishaUtils.formatTaka(line.creditPoisha)}",
                                                style = MaterialTheme.typography.bodySmall,
                                                fontWeight = FontWeight.SemiBold,
                                                color = if (line.debitPoisha > 0) BondhonSemanticColors.IncomeGreen else BondhonSemanticColors.TransferBlue
                                            )
                                        }
                                    }
                                    Spacer(Modifier.height(6.dp))
                                    HorizontalDivider()
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        text = "মোট ডেবিট: ${PoishaUtils.formatTaka(entry.totalDebitPoisha)} = মোট ক্রেডিট: ${PoishaUtils.formatTaka(entry.totalCreditPoisha)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // New Transaction Dialog (PENDING Maker-Checker)
    if (showNewTxDialog) {
        val allowedTypes = buildList {
            if (perms.canEnterBusinessIncomeExpense) {
                add(TxType.INCOME)
                add(TxType.EXPENSE)
            }
            if (perms.canViewAccountingAndReconcile) {
                add(TxType.TRANSFER)
                add(TxType.INVESTMENT)
                add(TxType.WITHDRAWAL)
            } else if (perms.canCollectDuesAndInstallments && !contains(TxType.INVESTMENT)) {
                add(TxType.INVESTMENT)
            }
        }.ifEmpty { listOf(TxType.INCOME, TxType.EXPENSE) }

        var selectedType by remember(presetTxType) {
            mutableStateOf(if (presetTxType in allowedTypes) presetTxType else allowedTypes.first())
        }
        var amountStr by remember { mutableStateOf("") }
        var category by remember { mutableStateOf("") }
        var voucher by remember { mutableStateOf("") }
        var description by remember { mutableStateOf("") }
        var receiptUrl by remember { mutableStateOf("") }
        var selectedBusiness by remember { mutableStateOf<Business?>(null) }
        var sourceAccount by remember { mutableStateOf(accounts.firstOrNull()) }
        var destAccount by remember { mutableStateOf(accounts.lastOrNull()) }
        var selectedMember by remember { mutableStateOf<Member?>(members.firstOrNull()) }

        val bizOptions = remember(businesses, perms) {
            if (perms.canViewAccountingAndReconcile || perms.canManageBusinesses) businesses
            else businesses.filter { it.id in perms.assignedBusinessIds }
        }

        AlertDialog(
            onDismissRequest = {
                showNewTxDialog = false
                onConsumeInitialDialog()
            },
            title = { Text("নতুন লেনদেন দাখিল (PENDING)") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    DropdownSelector(
                        label = "লেনদেনের ধরন",
                        options = allowedTypes,
                        selected = selectedType,
                        labelProvider = { it.labelBn },
                        onSelected = { selectedType = it }
                    )
                    TakaTextField(value = amountStr, onValueChange = { amountStr = it }, label = "পরিমাণ")

                    if (selectedType == TxType.INCOME || selectedType == TxType.EXPENSE) {
                        if (bizOptions.isNotEmpty()) {
                            DropdownSelector(
                                label = "ব্যবসা নির্বাচন (ঐচ্ছিক)",
                                options = bizOptions,
                                selected = selectedBusiness,
                                labelProvider = { it.name },
                                onSelected = { selectedBusiness = it }
                            )
                        }
                        OutlinedTextField(value = category, onValueChange = { category = it }, label = { Text("খাত / ক্যাটাগরি *") }, singleLine = true)
                    }

                    if (selectedType == TxType.INCOME || selectedType == TxType.INVESTMENT) {
                        DropdownSelector(
                            label = "জমার হিসাব (ক্যাশ/ব্যাংক)",
                            options = accounts,
                            selected = destAccount,
                            labelProvider = { "${it.name} (${PoishaUtils.formatTaka(it.balancePoisha)})" },
                            onSelected = { destAccount = it }
                        )
                    }

                    if (selectedType == TxType.EXPENSE || selectedType == TxType.WITHDRAWAL) {
                        DropdownSelector(
                            label = "প্রদানের হিসাব (ক্যাশ/ব্যাংক)",
                            options = accounts,
                            selected = sourceAccount,
                            labelProvider = { "${it.name} (${PoishaUtils.formatTaka(it.balancePoisha)})" },
                            onSelected = { sourceAccount = it }
                        )
                    }

                    if (selectedType == TxType.TRANSFER) {
                        DropdownSelector(
                            label = "উৎস হিসাব (থেকে)",
                            options = accounts,
                            selected = sourceAccount,
                            labelProvider = { "${it.name} (${PoishaUtils.formatTaka(it.balancePoisha)})" },
                            onSelected = { sourceAccount = it }
                        )
                        DropdownSelector(
                            label = "গন্তব্য হিসাব (প্রতি)",
                            options = accounts,
                            selected = destAccount,
                            labelProvider = { "${it.name} (${PoishaUtils.formatTaka(it.balancePoisha)})" },
                            onSelected = { destAccount = it }
                        )
                    }

                    if (selectedType == TxType.INVESTMENT || selectedType == TxType.WITHDRAWAL) {
                        DropdownSelector(
                            label = "সদস্য",
                            options = members,
                            selected = selectedMember,
                            labelProvider = { "${it.fullName} (${it.memberCode})" },
                            onSelected = { selectedMember = it }
                        )
                    }

                    OutlinedTextField(value = voucher, onValueChange = { voucher = it }, label = { Text("ভাউচার নম্বর") }, singleLine = true)
                    OutlinedTextField(value = description, onValueChange = { description = it }, label = { Text("বিবরণ") })
                    OutlinedTextField(value = receiptUrl, onValueChange = { receiptUrl = it }, label = { Text("রিসিট লিংক (URL)") }, singleLine = true)
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val poisha = PoishaUtils.parseTakaToPoisha(amountStr) ?: 0L
                        if (poisha > 0) {
                            viewModel.submitTransaction(
                                txType = selectedType,
                                amountPoisha = poisha,
                                category = category.ifBlank { selectedType.labelBn },
                                voucherNumber = voucher,
                                description = description,
                                receiptUrl = receiptUrl,
                                businessId = selectedBusiness?.id ?: "",
                                debitAccountId = if (selectedType in listOf(TxType.INCOME, TxType.TRANSFER, TxType.INVESTMENT)) destAccount?.id ?: "" else "",
                                debitAccountName = if (selectedType in listOf(TxType.INCOME, TxType.TRANSFER, TxType.INVESTMENT)) destAccount?.name ?: "" else "",
                                creditAccountId = if (selectedType in listOf(TxType.EXPENSE, TxType.TRANSFER, TxType.WITHDRAWAL)) sourceAccount?.id ?: "" else "",
                                creditAccountName = if (selectedType in listOf(TxType.EXPENSE, TxType.TRANSFER, TxType.WITHDRAWAL)) sourceAccount?.name ?: "" else "",
                                memberId = if (selectedType in listOf(TxType.INVESTMENT, TxType.WITHDRAWAL)) selectedMember?.id ?: "" else "",
                                memberName = if (selectedType in listOf(TxType.INVESTMENT, TxType.WITHDRAWAL)) selectedMember?.fullName ?: "" else ""
                            )
                            showNewTxDialog = false
                            onConsumeInitialDialog()
                        }
                    }
                ) { Text("দাখিল করুন") }
            },
            dismissButton = {
                TextButton(onClick = {
                    showNewTxDialog = false
                    onConsumeInitialDialog()
                }) { Text("বাতিল") }
            }
        )
    }

    // New Cash / Bank Account Dialog
    if (showNewAccountDialog) {
        var name by remember { mutableStateOf("") }
        var type by remember { mutableStateOf("BANK") }
        var bankName by remember { mutableStateOf("") }
        var accountNumber by remember { mutableStateOf("") }
        var branch by remember { mutableStateOf("") }

        AlertDialog(
            onDismissRequest = { showNewAccountDialog = false },
            title = { Text("নতুন ক্যাশ / ব্যাংক হিসাব") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(selected = type == "CASH", onClick = { type = "CASH" }, label = { Text("নগদ (CASH)") })
                        FilterChip(selected = type == "BANK", onClick = { type = "BANK" }, label = { Text("ব্যাংক (BANK)") })
                    }
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("হিসাবের নাম *") }, singleLine = true)
                    if (type == "BANK") {
                        OutlinedTextField(value = bankName, onValueChange = { bankName = it }, label = { Text("ব্যাংকের নাম") }, singleLine = true)
                        OutlinedTextField(value = accountNumber, onValueChange = { accountNumber = it }, label = { Text("হিসাব নম্বর") }, singleLine = true)
                        OutlinedTextField(value = branch, onValueChange = { branch = it }, label = { Text("শাখা") }, singleLine = true)
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.createAccount(name, type, bankName, accountNumber, branch, "")
                        showNewAccountDialog = false
                    },
                    enabled = name.isNotBlank()
                ) { Text("তৈরি করুন") }
            },
            dismissButton = { TextButton(onClick = { showNewAccountDialog = false }) { Text("বাতিল") } }
        )
    }

    // Bank Reconciliation Dialog
    reconcileTarget?.let { acc ->
        var stmtDate by remember { mutableStateOf("") }
        var stmtBalStr by remember { mutableStateOf("") }
        var notes by remember { mutableStateOf("") }

        AlertDialog(
            onDismissRequest = { reconcileTarget = null },
            title = { Text("ব্যাংক রিকনসিলিয়েশন: ${acc.name}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("বই অনুযায়ী ব্যালেন্স: ${PoishaUtils.formatTaka(acc.balancePoisha)}", fontWeight = FontWeight.Bold)
                    OutlinedTextField(value = stmtDate, onValueChange = { stmtDate = it }, label = { Text("স্টেটমেন্ট তারিখ (YYYY-MM-DD)") }, singleLine = true)
                    TakaTextField(value = stmtBalStr, onValueChange = { stmtBalStr = it }, label = "ব্যাংক স্টেটমেন্ট ব্যালেন্স")
                    OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("মন্তব্য / পার্থক্যের কারণ") })
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val bankPoisha = PoishaUtils.parseTakaToPoisha(stmtBalStr) ?: 0L
                        viewModel.recordReconciliation(acc.id, acc.name, stmtDate, bankPoisha, acc.balancePoisha, notes)
                        reconcileTarget = null
                    }
                ) { Text("সংরক্ষণ করুন") }
            },
            dismissButton = { TextButton(onClick = { reconcileTarget = null }) { Text("বাতিল") } }
        )
    }

    rejectTargetId?.let { txId ->
        var reason by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { rejectTargetId = null },
            title = { Text("লেনদেন বাতিলের কারণ") },
            text = { OutlinedTextField(value = reason, onValueChange = { reason = it }, label = { Text("কারণ লিখুন") }) },
            confirmButton = {
                Button(onClick = {
                    viewModel.rejectTransaction(txId, reason.ifBlank { "তথ্য সঠিক নয়" })
                    rejectTargetId = null
                }) { Text("বাতিল নিশ্চিত করুন") }
            },
            dismissButton = { TextButton(onClick = { rejectTargetId = null }) { Text("ফিরে যান") } }
        )
    }

    reverseTargetId?.let { txId ->
        var reason by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { reverseTargetId = null },
            title = { Text("রিভার্সাল এন্ট্রি নিশ্চিতকরণ") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("মূল পোস্টেড এন্ট্রি অপরিবর্তিত থাকবে এবং একটি নতুন রিভার্সাল এন্ট্রি যুক্ত হবে।")
                    OutlinedTextField(value = reason, onValueChange = { reason = it }, label = { Text("সংশোধনের কারণ") })
                }
            },
            confirmButton = {
                Button(onClick = {
                    viewModel.reverseTransaction(txId, reason.ifBlank { "হিসাব সংশোধন" })
                    reverseTargetId = null
                }) { Text("রিভার্স করুন") }
            },
            dismissButton = { TextButton(onClick = { reverseTargetId = null }) { Text("বাতিল") } }
        )
    }
}

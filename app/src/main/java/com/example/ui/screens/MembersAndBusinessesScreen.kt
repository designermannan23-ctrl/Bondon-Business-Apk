package com.example.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.Business
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Search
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.core.PoishaUtils
import com.example.data.model.Member
import com.example.data.model.TxType
import com.example.data.model.UserProfile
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

@Composable
fun MembersAndBusinessesScreen(viewModel: BondhonViewModel) {
    val perms by viewModel.permissions.collectAsStateWithLifecycle()
    val members by viewModel.members.collectAsStateWithLifecycle()
    val committee by viewModel.committeeMembers.collectAsStateWithLifecycle()
    val businesses by viewModel.businesses.collectAsStateWithLifecycle()
    val accounts by viewModel.accounts.collectAsStateWithLifecycle()
    val transactions by viewModel.transactions.collectAsStateWithLifecycle()
    val users by viewModel.allUsers.collectAsStateWithLifecycle()

    var selectedTab by remember { mutableIntStateOf(0) }
    var searchQuery by remember { mutableStateOf("") }
    var statusFilter by remember { mutableStateOf("ALL") }

    var showAddMemberDialog by remember { mutableStateOf(false) }
    var showAddCommitteeDialog by remember { mutableStateOf(false) }
    var showAddBusinessDialog by remember { mutableStateOf(false) }
    var selectedMemberDetail by remember { mutableStateOf<Member?>(null) }
    var capitalActionMember by remember { mutableStateOf<Pair<Member, TxType>?>(null) }

    Scaffold(
        floatingActionButton = {
            when (selectedTab) {
                0 -> if (perms.canManageMembersAndCommittee) {
                    FloatingActionButton(
                        onClick = { showAddMemberDialog = true },
                        modifier = Modifier.testTag("add_member_fab")
                    ) { Icon(Icons.Default.Add, contentDescription = "নতুন সদস্য") }
                }
                1 -> if (perms.canManageMembersAndCommittee) {
                    FloatingActionButton(
                        onClick = { showAddCommitteeDialog = true },
                        modifier = Modifier.testTag("add_committee_fab")
                    ) { Icon(Icons.Default.Add, contentDescription = "নতুন কমিটি সদস্য") }
                }
                2 -> if (perms.canManageBusinesses) {
                    FloatingActionButton(
                        onClick = { showAddBusinessDialog = true },
                        modifier = Modifier.testTag("add_business_fab")
                    ) { Icon(Icons.Default.Add, contentDescription = "নতুন ব্যবসা") }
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
                Tab(selected = selectedTab == 0, onClick = { selectedTab = 0 }, text = { Text("সদস্যবৃন্দ") })
                Tab(selected = selectedTab == 1, onClick = { selectedTab = 1 }, text = { Text("কমিটি") })
                Tab(selected = selectedTab == 2, onClick = { selectedTab = 2 }, text = { Text("ব্যবসা সমূহ") })
            }

            when (selectedTab) {
                0 -> {
                    val filtered = remember(members, searchQuery, statusFilter) {
                        members.filter { m ->
                            val matchesSearch = searchQuery.isBlank() ||
                                m.fullName.contains(searchQuery, ignoreCase = true) ||
                                m.memberCode.contains(searchQuery, ignoreCase = true) ||
                                m.phone.contains(searchQuery, ignoreCase = true)
                            val matchesStatus = statusFilter == "ALL" || m.status == statusFilter
                            matchesSearch && matchesStatus
                        }
                    }

                    LazyColumn(
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        item {
                            OutlinedTextField(
                                value = searchQuery,
                                onValueChange = { searchQuery = it },
                                label = { Text("নাম, কোড বা মোবাইল দিয়ে খুঁজুন") },
                                leadingIcon = { Icon(Icons.Default.Search, contentDescription = "খুঁজুন") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Spacer(Modifier.height(8.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                FilterChip(selected = statusFilter == "ALL", onClick = { statusFilter = "ALL" }, label = { Text("সকল") })
                                FilterChip(selected = statusFilter == "ACTIVE", onClick = { statusFilter = "ACTIVE" }, label = { Text("সক্রিয়") })
                                FilterChip(selected = statusFilter == "INACTIVE", onClick = { statusFilter = "INACTIVE" }, label = { Text("নিষ্ক্রিয়") })
                            }
                        }

                        if (filtered.isEmpty()) {
                            item {
                                EmptyStateCard(
                                    message = "কোনো সদস্য পাওয়া যায়নি",
                                    hint = "কমিটি বা অ্যাডমিন নতুন সদস্য নিবন্ধন করতে পারবেন",
                                    icon = Icons.Default.Group
                                )
                            }
                        } else {
                            items(filtered, key = { it.id }) { member ->
                                SectionCard(modifier = Modifier.clickable { selectedMemberDetail = member }) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        if (member.photoUrl.isNotBlank()) {
                                            AsyncImage(
                                                model = member.photoUrl,
                                                contentDescription = member.fullName,
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier
                                                    .size(50.dp)
                                                    .clip(CircleShape)
                                            )
                                        } else {
                                            Icon(
                                                Icons.Default.Person,
                                                contentDescription = member.fullName,
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(44.dp)
                                            )
                                        }
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(member.fullName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                            Text(
                                                "কোড: ${member.memberCode} • ${member.phone}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                            Text(
                                                "এনআইডি: ${PoishaUtils.maskNid(member.nidNumber)}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        StatusPill(member.status, if (member.status == "ACTIVE") "সক্রিয়" else "নিষ্ক্রিয়")
                                    }
                                    Spacer(Modifier.height(10.dp))
                                    HorizontalDivider()
                                    Spacer(Modifier.height(8.dp))
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                        Column {
                                            Text("মোট মূলধন", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            Text(PoishaUtils.formatTaka(member.totalCapitalPoisha), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                        }
                                        Column(horizontalAlignment = Alignment.End) {
                                            Text("অর্জিত মুনাফা", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            Text(
                                                PoishaUtils.formatTaka(member.totalProfitEarnedPoisha),
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = BondhonSemanticColors.IncomeGreen
                                            )
                                        }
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
                        if (committee.isEmpty()) {
                            item {
                                EmptyStateCard(
                                    message = "কার্যনির্বাহী কমিটি তালিকা খালি",
                                    hint = "কমিটি বা অ্যাডমিন পদবিসহ সদস্য যুক্ত করতে পারবেন",
                                    icon = Icons.Default.Badge
                                )
                            }
                        } else {
                            items(committee, key = { it.id }) { cm ->
                                SectionCard {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(cm.memberName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                            Text("পদবি: ${cm.designation}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
                                            Text(
                                                "মেয়াদ: ${cm.tenureStart} হতে ${cm.tenureEnd.ifBlank { "চলমান" }}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        StatusPill(if (cm.active) "ACTIVE" else "INACTIVE", if (cm.active) "সক্রিয়" else "সাবেক")
                                    }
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
                        if (businesses.isEmpty()) {
                            item {
                                EmptyStateCard(
                                    message = "কোনো ব্যবসা নিবন্ধিত নেই",
                                    hint = "অ্যাডমিন নতুন ব্যবসায়িক ইউনিট যুক্ত করতে পারবেন",
                                    icon = Icons.Default.Business
                                )
                            }
                        } else {
                            items(businesses, key = { it.id }) { biz ->
                                SectionCard {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(biz.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                            Text(
                                                "ধরন: ${biz.category} • ব্যবস্থাপক: ${biz.managerName.ifBlank { "নির্ধারিত নয়" }}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        StatusPill(biz.status, if (biz.status == "ACTIVE") "সক্রিয়" else "বন্ধ")
                                    }
                                    Spacer(Modifier.height(10.dp))
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                        Column {
                                            Text("বরাদ্দ মূলধন", style = MaterialTheme.typography.labelSmall)
                                            Text(PoishaUtils.formatTaka(biz.allocatedCapitalPoisha, false), fontWeight = FontWeight.Bold)
                                        }
                                        Column {
                                            Text("মোট আয়", style = MaterialTheme.typography.labelSmall)
                                            Text(PoishaUtils.formatTaka(biz.totalIncomePoisha, false), color = BondhonSemanticColors.IncomeGreen, fontWeight = FontWeight.Bold)
                                        }
                                        Column {
                                            Text("মোট ব্যয়", style = MaterialTheme.typography.labelSmall)
                                            Text(PoishaUtils.formatTaka(biz.totalExpensePoisha, false), color = BondhonSemanticColors.ExpenseRed, fontWeight = FontWeight.Bold)
                                        }
                                        Column(horizontalAlignment = Alignment.End) {
                                            Text("নিট লাভ/ক্ষতি", style = MaterialTheme.typography.labelSmall)
                                            Text(
                                                PoishaUtils.formatTaka(biz.netProfitPoisha, false),
                                                color = if (biz.netProfitPoisha >= 0) BondhonSemanticColors.IncomeGreen else BondhonSemanticColors.ExpenseRed,
                                                fontWeight = FontWeight.Bold
                                            )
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

    // Member Detail + Personal Statement + Capital Addition/Withdrawal Dialog
    selectedMemberDetail?.let { member ->
        val context = LocalContext.current
        val memberTxs = transactions.filter { it.memberId == member.id }
        AlertDialog(
            onDismissRequest = { selectedMemberDetail = null },
            title = { Text("${member.fullName} (${member.memberCode})") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("মোবাইল: ${member.phone}")
                    Text("ইমেইল: ${member.email.ifBlank { "—" }}")
                    Text("ঠিকানা: ${member.address.ifBlank { "—" }}")
                    Text("যোগদান: ${member.joiningDate.ifBlank { "—" }}")
                    Text(
                        "এনআইডি: ${if (perms.canManageMembersAndCommittee) member.nidNumber.ifBlank { "—" } else PoishaUtils.maskNid(member.nidNumber)}"
                    )
                    HorizontalDivider()
                    Text("মোট মূলধন: ${PoishaUtils.formatTaka(member.totalCapitalPoisha)}", fontWeight = FontWeight.Bold)
                    Text("অর্জিত মুনাফা: ${PoishaUtils.formatTaka(member.totalProfitEarnedPoisha)}", fontWeight = FontWeight.Bold)
                    Text("অগ্রিম জমা: ${PoishaUtils.formatTaka(member.advanceDepositPoisha)}")
                    Text("সাম্প্রতিক লেনদেন: ${PoishaUtils.toBengaliDigits(memberTxs.size.toString())}টি")

                    if (perms.canViewAccountingAndReconcile || perms.canCollectDuesAndInstallments) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = { capitalActionMember = member to TxType.INVESTMENT },
                                modifier = Modifier.weight(1f)
                            ) { Text("মূলধন যোগ") }
                            if (perms.canViewAccountingAndReconcile) {
                                OutlinedButton(
                                    onClick = { capitalActionMember = member to TxType.WITHDRAWAL },
                                    modifier = Modifier.weight(1f)
                                ) { Text("মূলধন উত্তোলন") }
                            }
                        }
                    }

                    if (perms.canManageMembersAndCommittee) {
                        OutlinedButton(
                            onClick = {
                                viewModel.toggleMemberStatus(member.id, member.status)
                                selectedMemberDetail = null
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(if (member.status == "ACTIVE") "নিষ্ক্রিয় করুন" else "সক্রিয় করুন")
                        }
                    }

                    val statementTable = ReportTable(
                        title = "সদস্য ব্যক্তিগত বিবরণী",
                        subtitle = "${member.fullName} (${member.memberCode})",
                        summaryLines = listOf(
                            "মোট মূলধন" to PoishaUtils.formatTaka(member.totalCapitalPoisha),
                            "অর্জিত মুনাফা" to PoishaUtils.formatTaka(member.totalProfitEarnedPoisha)
                        ),
                        headers = listOf("তারিখ", "ধরন", "বিবরণ", "পরিমাণ", "অবস্থা"),
                        rows = memberTxs.map {
                            listOf(
                                PoishaUtils.formatShortDateBn(it.createdAt),
                                it.typeEnum.labelBn,
                                it.description.ifBlank { it.category },
                                PoishaUtils.formatTaka(it.amountPoisha),
                                it.statusEnum.labelBn
                            )
                        }
                    )
                    ExportActionRow(
                        onPdfClick = {
                            val file = ReportExportManager.generateBengaliPdf(context, "member_${member.memberCode}", statementTable)
                            ReportExportManager.shareFile(context, file, "application/pdf", "PDF শেয়ার করুন")
                        },
                        onExcelClick = {
                            val file = ReportExportManager.generateExcelXlsx(context, "member_${member.memberCode}", statementTable)
                            ReportExportManager.shareFile(context, file, "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet", "Excel শেয়ার করুন")
                        },
                        onCsvClick = {
                            val file = ReportExportManager.generateCsv(context, "member_${member.memberCode}", statementTable)
                            ReportExportManager.shareFile(context, file, "text/csv", "CSV শেয়ার করুন")
                        },
                        onPrintClick = { ReportExportManager.printReport(context, statementTable) }
                    )
                }
            },
            confirmButton = { TextButton(onClick = { selectedMemberDetail = null }) { Text("বন্ধ করুন") } }
        )
    }

    // Capital Addition / Withdrawal Dialog
    capitalActionMember?.let { (member, txType) ->
        var amountStr by remember { mutableStateOf("") }
        var voucher by remember { mutableStateOf("") }
        var note by remember { mutableStateOf("") }
        var selectedAcc by remember { mutableStateOf(accounts.firstOrNull()) }

        AlertDialog(
            onDismissRequest = { capitalActionMember = null },
            title = { Text("${txType.labelBn} - ${member.fullName}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    TakaTextField(value = amountStr, onValueChange = { amountStr = it }, label = "টাকার পরিমাণ")
                    DropdownSelector(
                        label = if (txType == TxType.INVESTMENT) "জমার হিসাব" else "উত্তোলনের হিসাব",
                        options = accounts,
                        selected = selectedAcc,
                        labelProvider = { "${it.name} (${PoishaUtils.formatTaka(it.balancePoisha)})" },
                        onSelected = { selectedAcc = it }
                    )
                    OutlinedTextField(value = voucher, onValueChange = { voucher = it }, label = { Text("ভাউচার নম্বর") }, singleLine = true)
                    OutlinedTextField(value = note, onValueChange = { note = it }, label = { Text("মন্তব্য") })
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val poisha = PoishaUtils.parseTakaToPoisha(amountStr) ?: 0L
                        val acc = selectedAcc
                        if (poisha > 0 && acc != null) {
                            viewModel.submitTransaction(
                                txType = txType,
                                amountPoisha = poisha,
                                category = txType.labelBn,
                                voucherNumber = voucher,
                                description = note.ifBlank { "${member.fullName} এর ${txType.labelBn}" },
                                receiptUrl = "",
                                businessId = "",
                                debitAccountId = if (txType == TxType.INVESTMENT) acc.id else "",
                                debitAccountName = if (txType == TxType.INVESTMENT) acc.name else "",
                                creditAccountId = if (txType == TxType.WITHDRAWAL) acc.id else "",
                                creditAccountName = if (txType == TxType.WITHDRAWAL) acc.name else "",
                                memberId = member.id,
                                memberName = member.fullName
                            )
                            capitalActionMember = null
                            selectedMemberDetail = null
                        }
                    }
                ) { Text("দাখিল করুন") }
            },
            dismissButton = { TextButton(onClick = { capitalActionMember = null }) { Text("বাতিল") } }
        )
    }

    if (showAddMemberDialog) {
        var code by remember { mutableStateOf("") }
        var name by remember { mutableStateOf("") }
        var phone by remember { mutableStateOf("") }
        var email by remember { mutableStateOf("") }
        var nid by remember { mutableStateOf("") }
        var address by remember { mutableStateOf("") }
        var joinDate by remember { mutableStateOf("") }
        var photoUrl by remember { mutableStateOf("") }
        var linkedUid by remember { mutableStateOf("") }

        AlertDialog(
            onDismissRequest = { showAddMemberDialog = false },
            title = { Text("নতুন সদস্য নিবন্ধন") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(value = code, onValueChange = { code = it }, label = { Text("সদস্য কোড *") }, singleLine = true)
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("পূর্ণ নাম *") }, singleLine = true)
                    OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text("মোবাইল নম্বর *") }, singleLine = true)
                    OutlinedTextField(value = email, onValueChange = { email = it }, label = { Text("ইমেইল") }, singleLine = true)
                    OutlinedTextField(value = nid, onValueChange = { nid = it }, label = { Text("এনআইডি নম্বর") }, singleLine = true)
                    OutlinedTextField(value = address, onValueChange = { address = it }, label = { Text("ঠিকানা") })
                    OutlinedTextField(value = joinDate, onValueChange = { joinDate = it }, label = { Text("যোগদানের তারিখ (YYYY-MM-DD)") }, singleLine = true)
                    OutlinedTextField(value = photoUrl, onValueChange = { photoUrl = it }, label = { Text("ছবির লিংক (URL)") }, singleLine = true)
                    OutlinedTextField(value = linkedUid, onValueChange = { linkedUid = it }, label = { Text("Firebase Auth UID (ঐচ্ছিক)") }, singleLine = true)
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.registerMember(code, name, phone, email, nid, address, joinDate, photoUrl, linkedUid)
                        showAddMemberDialog = false
                    },
                    enabled = code.isNotBlank() && name.isNotBlank() && phone.isNotBlank()
                ) { Text("সংরক্ষণ করুন") }
            },
            dismissButton = { TextButton(onClick = { showAddMemberDialog = false }) { Text("বাতিল") } }
        )
    }

    if (showAddCommitteeDialog) {
        var selectedMember by remember { mutableStateOf(members.firstOrNull()) }
        var designation by remember { mutableStateOf("") }
        var tenureStart by remember { mutableStateOf("") }
        var tenureEnd by remember { mutableStateOf("") }

        AlertDialog(
            onDismissRequest = { showAddCommitteeDialog = false },
            title = { Text("কমিটি সদস্য যুক্ত করুন") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    DropdownSelector(
                        label = "সদস্য নির্বাচন করুন",
                        options = members,
                        selected = selectedMember,
                        labelProvider = { "${it.fullName} (${it.memberCode})" },
                        onSelected = { selectedMember = it }
                    )
                    OutlinedTextField(value = designation, onValueChange = { designation = it }, label = { Text("পদবি (যেমন: সভাপতি / কোষাধ্যক্ষ)") }, singleLine = true)
                    OutlinedTextField(value = tenureStart, onValueChange = { tenureStart = it }, label = { Text("মেয়াদ শুরু (YYYY-MM-DD)") }, singleLine = true)
                    OutlinedTextField(value = tenureEnd, onValueChange = { tenureEnd = it }, label = { Text("মেয়াদ শেষ (ঐচ্ছিক)") }, singleLine = true)
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val m = selectedMember
                        if (m != null && designation.isNotBlank()) {
                            viewModel.addCommitteeMember(m.id, m.fullName, designation, tenureStart, tenureEnd)
                            showAddCommitteeDialog = false
                        }
                    }
                ) { Text("যুক্ত করুন") }
            },
            dismissButton = { TextButton(onClick = { showAddCommitteeDialog = false }) { Text("বাতিল") } }
        )
    }

    if (showAddBusinessDialog) {
        var name by remember { mutableStateOf("") }
        var category by remember { mutableStateOf("") }
        var capitalStr by remember { mutableStateOf("") }
        var selectedManager by remember { mutableStateOf<UserProfile?>(users.firstOrNull()) }

        AlertDialog(
            onDismissRequest = { showAddBusinessDialog = false },
            title = { Text("নতুন ব্যবসা যোগ করুন") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("ব্যবসার নাম *") }, singleLine = true)
                    OutlinedTextField(value = category, onValueChange = { category = it }, label = { Text("ব্যবসার ধরন") }, singleLine = true)
                    TakaTextField(value = capitalStr, onValueChange = { capitalStr = it }, label = "বরাদ্দ মূলধন")
                    if (users.isNotEmpty()) {
                        DropdownSelector(
                            label = "ব্যবসা ব্যবস্থাপক",
                            options = users,
                            selected = selectedManager,
                            labelProvider = { "${it.displayName} (${it.userRole.labelBn})" },
                            onSelected = { selectedManager = it }
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val cap = PoishaUtils.parseTakaToPoisha(capitalStr) ?: 0L
                        if (name.isNotBlank()) {
                            viewModel.createBusiness(
                                name = name,
                                category = category,
                                managerUid = selectedManager?.uid ?: "",
                                managerName = selectedManager?.displayName ?: "",
                                allocatedCapitalPoisha = cap
                            )
                            showAddBusinessDialog = false
                        }
                    }
                ) { Text("তৈরি করুন") }
            },
            dismissButton = { TextButton(onClick = { showAddBusinessDialog = false }) { Text("বাতিল") } }
        )
    }
}

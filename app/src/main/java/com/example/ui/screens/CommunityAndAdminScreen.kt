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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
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
import com.example.data.model.FeedbackType
import com.example.data.model.Meeting
import com.example.data.model.MemberFeedback
import com.example.data.model.UserProfile
import com.example.data.model.UserRole
import com.example.ui.components.DropdownSelector
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.SectionCard
import com.example.ui.components.StatusPill
import com.example.ui.components.TakaTextField
import com.example.ui.viewmodel.BondhonViewModel

@Composable
fun CommunityAndAdminScreen(
    viewModel: BondhonViewModel,
    openPublishNoticeOnStart: Boolean = false,
    onConsumeQuickAction: () -> Unit = {}
) {
    val perms by viewModel.permissions.collectAsStateWithLifecycle()
    val notices by viewModel.notices.collectAsStateWithLifecycle()
    val meetings by viewModel.meetings.collectAsStateWithLifecycle()
    val feedbackList by viewModel.feedbackList.collectAsStateWithLifecycle()
    val members by viewModel.members.collectAsStateWithLifecycle()
    val businesses by viewModel.businesses.collectAsStateWithLifecycle()
    val users by viewModel.allUsers.collectAsStateWithLifecycle()
    val auditLogs by viewModel.auditLogs.collectAsStateWithLifecycle()
    val org by viewModel.organization.collectAsStateWithLifecycle()

    var selectedTab by remember { mutableIntStateOf(0) }
    var showNoticeDialog by remember(openPublishNoticeOnStart) { mutableStateOf(openPublishNoticeOnStart) }
    var editingMeeting by remember { mutableStateOf<Meeting?>(null) }
    var showNewMeetingDialog by remember { mutableStateOf(false) }
    var showFeedbackDialog by remember { mutableStateOf(false) }
    var replyTarget by remember { mutableStateOf<MemberFeedback?>(null) }
    var roleTargetUser by remember { mutableStateOf<UserProfile?>(null) }

    Scaffold(
        floatingActionButton = {
            when (selectedTab) {
                0 -> if (perms.canManageMeetingsAndNotices) {
                    FloatingActionButton(
                        onClick = { showNoticeDialog = true },
                        modifier = Modifier.testTag("publish_notice_fab")
                    ) { Icon(Icons.Default.Add, contentDescription = "নতুন নোটিশ") }
                }
                1 -> if (perms.canManageMeetingsAndNotices) {
                    FloatingActionButton(
                        onClick = { showNewMeetingDialog = true },
                        modifier = Modifier.testTag("new_meeting_fab")
                    ) { Icon(Icons.Default.Add, contentDescription = "নতুন সভা") }
                }
                2 -> FloatingActionButton(
                    onClick = { showFeedbackDialog = true },
                    modifier = Modifier.testTag("new_feedback_fab")
                ) { Icon(Icons.Default.Add, contentDescription = "নতুন মতামত") }
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            TabRow(selectedTabIndex = selectedTab) {
                Tab(selected = selectedTab == 0, onClick = { selectedTab = 0 }, text = { Text("নোটিশ") })
                Tab(selected = selectedTab == 1, onClick = { selectedTab = 1 }, text = { Text("সভা") })
                Tab(selected = selectedTab == 2, onClick = { selectedTab = 2 }, text = { Text("অভিযোগ/মতামত") })
                if (perms.canManageRolesAndSystem) {
                    Tab(selected = selectedTab == 3, onClick = { selectedTab = 3 }, text = { Text("সুপার অ্যাডমিন") })
                }
            }

            when (selectedTab) {
                0 -> {
                    LazyColumn(
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (notices.isEmpty()) {
                            item {
                                EmptyStateCard("কোনো নোটিশ নেই", icon = Icons.Default.Campaign)
                            }
                        } else {
                            items(notices.sortedByDescending { it.createdAt?.seconds ?: 0L }, key = { it.id }) { n ->
                                SectionCard {
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                        Text(n.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                                        StatusPill(if (n.priority == "URGENT") "DUE" else "POSTED", if (n.priority == "URGENT") "জরুরি" else "সাধারণ")
                                    }
                                    Spacer(Modifier.height(6.dp))
                                    Text(n.body, style = MaterialTheme.typography.bodyMedium)
                                    Spacer(Modifier.height(6.dp))
                                    Text(
                                        "${n.publishedByName} • ${PoishaUtils.formatDateBn(n.createdAt)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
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
                        if (meetings.isEmpty()) {
                            item { EmptyStateCard("কোনো সভার সূচি নেই", icon = Icons.Default.Event) }
                        } else {
                            items(meetings, key = { it.id }) { m ->
                                SectionCard {
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                        Text(m.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                                        StatusPill(m.status, if (m.status == "COMPLETED") "সম্পন্ন" else "নির্ধারিত")
                                    }
                                    Spacer(Modifier.height(4.dp))
                                    Text("সময় ও স্থান: ${m.scheduledAt} • ${m.location}", style = MaterialTheme.typography.bodySmall)
                                    Text("আলোচ্যসূচি: ${m.agenda}", style = MaterialTheme.typography.bodySmall)
                                    Text("উপস্থিতি: ${PoishaUtils.toBengaliDigits(m.attendeeMemberIds.size.toString())} জন", style = MaterialTheme.typography.labelSmall)
                                    if (m.decisions.isNotBlank()) {
                                        Spacer(Modifier.height(4.dp))
                                        Text("গৃহীত সিদ্ধান্ত: ${m.decisions}", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                                    }
                                    if (perms.canManageMeetingsAndNotices) {
                                        Spacer(Modifier.height(8.dp))
                                        OutlinedButton(onClick = { editingMeeting = m }) { Text("উপস্থিতি ও কার্যবিবরণী হালনাগাদ") }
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
                        if (feedbackList.isEmpty()) {
                            item { EmptyStateCard("কোনো প্রশ্ন বা অভিযোগ নেই", icon = Icons.Default.Forum) }
                        } else {
                            items(feedbackList, key = { it.id }) { fb ->
                                SectionCard {
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                        Text(
                                            "${FeedbackType.fromKey(fb.feedbackType).labelBn}: ${fb.subject}",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.weight(1f)
                                        )
                                        StatusPill(fb.status, fb.status)
                                    }
                                    Spacer(Modifier.height(4.dp))
                                    Text(fb.message, style = MaterialTheme.typography.bodyMedium)
                                    Text(
                                        "${fb.authorName} • ${if (fb.visibilityPublic) "প্রকাশ্য (Public)" else "ব্যক্তিগত (Private)"}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    if (fb.adminReply.isNotBlank()) {
                                        HorizontalDivider(Modifier.padding(vertical = 6.dp))
                                        Text("কর্তৃপক্ষের উত্তর: ${fb.adminReply}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                                    }
                                    if (perms.canManageMeetingsAndNotices) {
                                        Spacer(Modifier.height(6.dp))
                                        OutlinedButton(onClick = { replyTarget = fb }) { Text("উত্তর দিন") }
                                    }
                                }
                            }
                        }
                    }
                }

                3 -> if (perms.canManageRolesAndSystem) {
                    var orgName by remember(org) { mutableStateOf(org.name) }
                    var orgTagline by remember(org) { mutableStateOf(org.tagline) }
                    var monthlyDueStr by remember(org) { mutableStateOf((org.monthlyDueAmountPoisha / 100.0).toString()) }

                    LazyColumn(
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        item {
                            SectionCard {
                                Text("সংগঠনের মূল সেটিংস", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Spacer(Modifier.height(8.dp))
                                OutlinedTextField(value = orgName, onValueChange = { orgName = it }, label = { Text("সংগঠনের নাম") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                                Spacer(Modifier.height(8.dp))
                                OutlinedTextField(value = orgTagline, onValueChange = { orgTagline = it }, label = { Text("ট্যাগলাইন") }, modifier = Modifier.fillMaxWidth())
                                Spacer(Modifier.height(8.dp))
                                TakaTextField(value = monthlyDueStr, onValueChange = { monthlyDueStr = it }, label = "মাসিক চাঁদার হার")
                                Spacer(Modifier.height(10.dp))
                                Button(
                                    onClick = {
                                        val dueP = PoishaUtils.parseTakaToPoisha(monthlyDueStr) ?: 100000L
                                        viewModel.saveOrganizationSettings(orgName, orgTagline, dueP)
                                    },
                                    modifier = Modifier.fillMaxWidth()
                                ) { Text("সংরক্ষণ করুন") }
                            }
                        }

                        item {
                            Text("ব্যবহারকারী ও রোল ব্যবস্থাপনা (RBAC)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        }
                        items(users, key = { it.uid }) { user ->
                            SectionCard {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(user.displayName.ifBlank { user.email }, fontWeight = FontWeight.Bold)
                                        Text("${user.email} • রোল: ${user.userRole.labelBn}", style = MaterialTheme.typography.bodySmall)
                                    }
                                    OutlinedButton(onClick = { roleTargetUser = user }) { Text("রোল পরিবর্তন") }
                                }
                            }
                        }

                        item {
                            Text("অপরিবর্তনীয় অডিট লগ (Audit Logs)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        }
                        if (auditLogs.isEmpty()) {
                            item { EmptyStateCard("কোনো অডিট লগ নেই", icon = Icons.Default.AdminPanelSettings) }
                        } else {
                            items(auditLogs.take(40), key = { it.id }) { log ->
                                SectionCard {
                                    Text("${log.action} • ${log.targetCollection}", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelLarge)
                                    Text(log.details, style = MaterialTheme.typography.bodySmall)
                                    Text(
                                        "${log.actorName} (${log.actorRole}) • ${PoishaUtils.formatDateBn(log.createdAt)}",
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

    // Publish Notice Dialog
    if (showNoticeDialog) {
        var title by remember { mutableStateOf("") }
        var body by remember { mutableStateOf("") }
        var isUrgent by remember { mutableStateOf(false) }

        AlertDialog(
            onDismissRequest = {
                showNoticeDialog = false
                onConsumeQuickAction()
            },
            title = { Text("নতুন নোটিশ প্রকাশ করুন") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("শিরোনাম *") }, singleLine = true)
                    OutlinedTextField(value = body, onValueChange = { body = it }, label = { Text("বিস্তারিত বার্তা *") }, minLines = 3)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = isUrgent, onCheckedChange = { isUrgent = it })
                        Text("জরুরি বিজ্ঞপ্তি হিসেবে চিহ্নিত করুন")
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.publishNotice(title, body, if (isUrgent) "URGENT" else "NORMAL")
                        showNoticeDialog = false
                        onConsumeQuickAction()
                    },
                    enabled = title.isNotBlank() && body.isNotBlank()
                ) { Text("প্রকাশ করুন") }
            },
            dismissButton = {
                TextButton(onClick = {
                    showNoticeDialog = false
                    onConsumeQuickAction()
                }) { Text("বাতিল") }
            }
        )
    }

    // Create or Edit Meeting Dialog
    val meetingToEdit = editingMeeting
    if (showNewMeetingDialog || meetingToEdit != null) {
        var title by remember(meetingToEdit) { mutableStateOf(meetingToEdit?.title ?: "") }
        var agenda by remember(meetingToEdit) { mutableStateOf(meetingToEdit?.agenda ?: "") }
        var scheduledAt by remember(meetingToEdit) { mutableStateOf(meetingToEdit?.scheduledAt ?: "") }
        var location by remember(meetingToEdit) { mutableStateOf(meetingToEdit?.location ?: "") }
        var minutes by remember(meetingToEdit) { mutableStateOf(meetingToEdit?.minutes ?: "") }
        var decisions by remember(meetingToEdit) { mutableStateOf(meetingToEdit?.decisions ?: "") }
        var status by remember(meetingToEdit) { mutableStateOf(meetingToEdit?.status ?: "SCHEDULED") }
        var attendees by remember(meetingToEdit) { mutableStateOf(meetingToEdit?.attendeeMemberIds?.toSet() ?: emptySet()) }

        AlertDialog(
            onDismissRequest = {
                showNewMeetingDialog = false
                editingMeeting = null
            },
            title = { Text(if (meetingToEdit == null) "নতুন সভা আহ্বান" else "সভা ও উপস্থিতি হালনাগাদ") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("সভার শিরোনাম *") }, singleLine = true)
                    OutlinedTextField(value = scheduledAt, onValueChange = { scheduledAt = it }, label = { Text("তারিখ ও সময়") }, singleLine = true)
                    OutlinedTextField(value = location, onValueChange = { location = it }, label = { Text("স্থান / অনলাইন লিংক") }, singleLine = true)
                    OutlinedTextField(value = agenda, onValueChange = { agenda = it }, label = { Text("আলোচ্যসূচি") })
                    OutlinedTextField(value = minutes, onValueChange = { minutes = it }, label = { Text("কার্যবিবরণী (Minutes)") })
                    OutlinedTextField(value = decisions, onValueChange = { decisions = it }, label = { Text("গৃহীত সিদ্ধান্ত") })
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(selected = status == "SCHEDULED", onClick = { status = "SCHEDULED" }, label = { Text("নির্ধারিত") })
                        FilterChip(selected = status == "COMPLETED", onClick = { status = "COMPLETED" }, label = { Text("সম্পন্ন") })
                    }
                    if (members.isNotEmpty()) {
                        Text("উপস্থিত সদস্যবৃন্দ:", fontWeight = FontWeight.Bold)
                        members.forEach { m ->
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Checkbox(
                                    checked = m.id in attendees,
                                    onCheckedChange = { checked ->
                                        attendees = if (checked) attendees + m.id else attendees - m.id
                                    }
                                )
                                Text(m.fullName, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.saveMeeting(title, agenda, scheduledAt, location, minutes, decisions, attendees.toList(), status, meetingToEdit?.id)
                        showNewMeetingDialog = false
                        editingMeeting = null
                    },
                    enabled = title.isNotBlank()
                ) { Text("সংরক্ষণ করুন") }
            },
            dismissButton = {
                TextButton(onClick = {
                    showNewMeetingDialog = false
                    editingMeeting = null
                }) { Text("বাতিল") }
            }
        )
    }

    // Submit Feedback Dialog
    if (showFeedbackDialog) {
        var type by remember { mutableStateOf(FeedbackType.QUESTION) }
        var subject by remember { mutableStateOf("") }
        var message by remember { mutableStateOf("") }
        var isPublic by remember { mutableStateOf(true) }

        AlertDialog(
            onDismissRequest = { showFeedbackDialog = false },
            title = { Text("প্রশ্ন, অভিযোগ বা পরামর্শ") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    DropdownSelector(
                        label = "ধরন",
                        options = FeedbackType.entries,
                        selected = type,
                        labelProvider = { it.labelBn },
                        onSelected = { type = it }
                    )
                    OutlinedTextField(value = subject, onValueChange = { subject = it }, label = { Text("বিষয় *") }, singleLine = true)
                    OutlinedTextField(value = message, onValueChange = { message = it }, label = { Text("বিস্তারিত *") }, minLines = 3)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(if (isPublic) "সবার জন্য প্রকাশ্য (Public)" else "গোপনীয় (Private)")
                        Switch(checked = isPublic, onCheckedChange = { isPublic = it })
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.submitFeedback(type, subject, message, isPublic)
                        showFeedbackDialog = false
                    },
                    enabled = subject.isNotBlank() && message.isNotBlank()
                ) { Text("পাঠান") }
            },
            dismissButton = { TextButton(onClick = { showFeedbackDialog = false }) { Text("বাতিল") } }
        )
    }

    // Admin Reply Feedback
    replyTarget?.let { fb ->
        var replyText by remember { mutableStateOf(fb.adminReply) }
        var status by remember { mutableStateOf("REPLIED") }
        AlertDialog(
            onDismissRequest = { replyTarget = null },
            title = { Text("মতামতের উত্তর: ${fb.subject}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = replyText, onValueChange = { replyText = it }, label = { Text("উত্তর লিখুন") }, minLines = 2)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(selected = status == "REPLIED", onClick = { status = "REPLIED" }, label = { Text("উত্তরিত") })
                        FilterChip(selected = status == "RESOLVED", onClick = { status = "RESOLVED" }, label = { Text("সমাধানকৃত") })
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    viewModel.replyFeedback(fb.id, replyText, status)
                    replyTarget = null
                }) { Text("সংরক্ষণ করুন") }
            },
            dismissButton = { TextButton(onClick = { replyTarget = null }) { Text("বাতিল") } }
        )
    }

    // Super Admin Role Assignment Dialog
    roleTargetUser?.let { target ->
        var selectedRole by remember { mutableStateOf(target.userRole) }
        var isActive by remember { mutableStateOf(target.active) }
        var selectedBizIds by remember { mutableStateOf(target.assignedBusinessIds.toSet()) }

        AlertDialog(
            onDismissRequest = { roleTargetUser = null },
            title = { Text("রোল নির্ধারণ: ${target.displayName.ifBlank { target.email }}") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    DropdownSelector(
                        label = "ব্যবহারকারীর ভূমিকা",
                        options = UserRole.entries,
                        selected = selectedRole,
                        labelProvider = { "${it.labelBn} (${it.key})" },
                        onSelected = { selectedRole = it }
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("অ্যাকাউন্ট সক্রিয়")
                        Switch(checked = isActive, onCheckedChange = { isActive = it })
                    }
                    if (selectedRole == UserRole.BUSINESS_MANAGER && businesses.isNotEmpty()) {
                        Text("দায়িত্বপ্রাপ্ত ব্যবসা:", fontWeight = FontWeight.Bold)
                        businesses.forEach { biz ->
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Checkbox(
                                    checked = biz.id in selectedBizIds,
                                    onCheckedChange = { checked ->
                                        selectedBizIds = if (checked) selectedBizIds + biz.id else selectedBizIds - biz.id
                                    }
                                )
                                Text(biz.name)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    viewModel.assignUserRole(target.uid, selectedRole, isActive, selectedBizIds.toList(), target.memberId)
                    roleTargetUser = null
                }) { Text("আপডেট করুন") }
            },
            dismissButton = { TextButton(onClick = { roleTargetUser = null }) { Text("বাতিল") } }
        )
    }
}

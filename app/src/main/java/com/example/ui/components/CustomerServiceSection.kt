package com.example.ui.components

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.HeadsetMic
import androidx.compose.material.icons.filled.MarkChatRead
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.SupportAgent
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.widthIn
import com.example.data.CloudHelplineConfig
import com.example.data.CloudSupportTicket
import com.example.data.SupportChatEntry
import com.example.data.SupportTicketStatus
import com.example.data.decodeSupportChatThread
import com.example.model.UiState
import com.example.ui.theme.AmberAccent
import com.example.ui.theme.CoralAlert
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.IndigoDeep
import com.example.ui.theme.IndigoPrimary
import com.example.ui.theme.JetBrainsMono

private val SUPPORT_CATEGORIES = listOf(
    "Course / Payment",
    "Technical / Video",
    "Live Class / Batch",
    "General Query"
)

fun openDialerForNumber(context: Context, rawPhone: String) {
    val sanitized = rawPhone.trim().filter { it.isDigit() || it == '+' }
    if (sanitized.isBlank()) return
    runCatching {
        val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:$sanitized"))
        context.startActivity(intent)
    }
}

@Composable
fun StudentHomeHelplineBanner(
    helplineConfig: CloudHelplineConfig?,
    ticketsState: UiState<List<CloudSupportTicket>>,
    onOpenCustomerService: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val phoneNumber = helplineConfig?.phoneNumber?.trim().orEmpty()
    val supportHours = helplineConfig?.supportHours?.trim()
        ?.takeIf { it.isNotEmpty() } ?: "Mon–Sat, 9 AM – 8 PM"
    val supportNote = helplineConfig?.supportNote?.trim()
        ?.takeIf { it.isNotEmpty() } ?: "Call our official helpline or ask Staff & Admin in Customer Service"

    val tickets = (ticketsState as? UiState.Success)?.data.orEmpty()
    val repliedCount = tickets.count {
        SupportTicketStatus.fromRaw(it.status) == SupportTicketStatus.REPLIED
    }
    val openCount = tickets.count {
        SupportTicketStatus.fromRaw(it.status) == SupportTicketStatus.OPEN
    }

    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
        modifier = modifier
            .fillMaxWidth()
            .testTag("home_helpline_banner")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Surface(
                        color = IndigoPrimary.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.size(42.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.SupportAgent,
                            contentDescription = "Customer Support",
                            tint = IndigoPrimary,
                            modifier = Modifier.padding(9.dp)
                        )
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "HELPLINE NO. & CUSTOMER SUPPORT CHAT",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = IndigoPrimary
                        )
                        Text(
                            text = if (phoneNumber.isNotEmpty()) {
                                "Helpline No: $phoneNumber"
                            } else {
                                "Helpline: Chat Support Online 24/7"
                            },
                            style = MaterialTheme.typography.titleMedium,
                            fontFamily = if (phoneNumber.isNotEmpty()) JetBrainsMono else MaterialTheme.typography.titleMedium.fontFamily,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                if (repliedCount > 0) {
                    Surface(
                        color = EmeraldSuccess.copy(alpha = 0.16f),
                        shape = RoundedCornerShape(50)
                    ) {
                        Text(
                            text = "$repliedCount Reply",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = EmeraldSuccess,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                } else if (openCount > 0) {
                    Surface(
                        color = AmberAccent.copy(alpha = 0.18f),
                        shape = RoundedCornerShape(50)
                    ) {
                        Text(
                            text = "$openCount Open",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = IndigoDeep,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }
            }

            Text(
                text = if (phoneNumber.isNotEmpty()) {
                    "$supportHours • $supportNote"
                } else {
                    supportNote
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (phoneNumber.isNotEmpty()) {
                    OutlinedButton(
                        onClick = { openDialerForNumber(context, phoneNumber) },
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("home_call_helpline_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Call,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Call Helpline", maxLines = 1)
                    }
                }
                Button(
                    onClick = onOpenCustomerService,
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("home_open_customer_service_btn")
                ) {
                    Icon(
                        imageVector = Icons.Filled.HeadsetMic,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (tickets.isNotEmpty()) "Support Chat (${tickets.size})" else "Chat Customer Support",
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StudentCustomerServiceSheet(
    helplineConfig: CloudHelplineConfig?,
    savedPhone: String,
    ticketsState: UiState<List<CloudSupportTicket>>,
    onDismiss: () -> Unit,
    onSubmitTicket: (category: String, subject: String, message: String, phoneOverride: String) -> Unit,
    onSendFollowUp: (ticketId: String, followUpText: String) -> Unit,
    onMarkResolved: (ticketId: String) -> Unit
) {
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var selectedCategory by remember { mutableStateOf(SUPPORT_CATEGORIES.first()) }
    var subject by remember { mutableStateOf("") }
    var message by remember { mutableStateOf("") }
    var phoneInput by remember(savedPhone) { mutableStateOf(savedPhone) }
    var formError by remember { mutableStateOf<String?>(null) }

    val phoneNumber = helplineConfig?.phoneNumber?.trim().orEmpty()
    val supportHours = helplineConfig?.supportHours?.trim()
        ?.takeIf { it.isNotEmpty() } ?: "Mon–Sat, 9 AM – 8 PM"

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.background
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 680.dp),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Kolistefre Customer Service",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Staff & Master Admin reply directly to your query here.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    TextButton(onClick = onDismiss) {
                        Text("Close")
                    }
                }
            }

            if (phoneNumber.isNotEmpty()) {
                item {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Official Helpline: $phoneNumber",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontFamily = JetBrainsMono,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                                Text(
                                    text = supportHours,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                                )
                            }
                            Button(
                                onClick = { openDialerForNumber(context, phoneNumber) },
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.height(48.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Call,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Call")
                            }
                        }
                    }
                }
            }

            item {
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "Raise a New Support Request",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(SUPPORT_CATEGORIES) { cat ->
                                FilterChip(
                                    selected = selectedCategory == cat,
                                    onClick = { selectedCategory = cat },
                                    label = { Text(cat) }
                                )
                            }
                        }
                        OutlinedTextField(
                            value = subject,
                            onValueChange = { subject = it },
                            label = { Text("Subject (e.g. Course unlock / Fee receipt)") },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("student_support_subject_input")
                        )
                        OutlinedTextField(
                            value = phoneInput,
                            onValueChange = { phoneInput = it },
                            label = { Text("Your Phone / WhatsApp No (optional)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = message,
                            onValueChange = { message = it },
                            label = { Text("Describe your issue or question...") },
                            minLines = 3,
                            maxLines = 5,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("student_support_message_input")
                        )
                        if (formError != null) {
                            Text(
                                text = formError ?: "",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                        Button(
                            onClick = {
                                val cleanSubject = subject.trim()
                                val cleanMsg = message.trim()
                                when {
                                    cleanSubject.isEmpty() -> formError = "Enter a short subject."
                                    cleanMsg.isEmpty() -> formError = "Write your message for Support."
                                    else -> {
                                        formError = null
                                        onSubmitTicket(selectedCategory, cleanSubject, cleanMsg, phoneInput.trim())
                                        subject = ""
                                        message = ""
                                    }
                                }
                            },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("student_support_submit_btn")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Send,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Send to Staff & Admin Support")
                        }
                    }
                }
            }

            when (ticketsState) {
                is UiState.Loading -> {
                    item { LoadingStateView(message = "Loading your support tickets...") }
                }
                is UiState.Error -> {
                    item { ErrorBanner(message = ticketsState.message) }
                }
                is UiState.Success -> {
                    val tickets = ticketsState.data
                    item {
                        Text(
                            text = "Your Support Tickets & Replies (${tickets.size})",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    if (tickets.isEmpty()) {
                        item {
                            EmptyStateCard(
                                icon = Icons.Filled.HeadsetMic,
                                title = "No support tickets yet",
                                subtitle = "Ask any question above about courses, fees, batches, or technical issues. Staff & Admin will reply right here."
                            )
                        }
                    } else {
                        items(tickets, key = { "stu_tkt_${it.id}" }) { ticket ->
                            StudentTicketCard(
                                ticket = ticket,
                                onSendFollowUp = { text -> onSendFollowUp(ticket.id, text) },
                                onMarkResolved = { onMarkResolved(ticket.id) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StudentTicketCard(
    ticket: CloudSupportTicket,
    onSendFollowUp: (String) -> Unit,
    onMarkResolved: () -> Unit
) {
    val status = SupportTicketStatus.fromRaw(ticket.status)
    val chatEntries = remember(ticket.id, ticket.chatMessages, ticket.message, ticket.replyText) {
        decodeSupportChatThread(ticket)
    }
    var followUpText by remember(ticket.id) { mutableStateOf("") }

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(
                        text = ticket.category,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
                SupportStatusBadge(status = status)
            }

            Text(
                text = ticket.subject,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )

            SupportChatBubbleList(entries = chatEntries, viewerIsStudent = true)

            if (status != SupportTicketStatus.RESOLVED) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = followUpText,
                        onValueChange = { followUpText = it },
                        label = { Text("Reply in chat...") },
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("student_chat_followup_input_${ticket.id}")
                    )
                    Button(
                        onClick = {
                            val clean = followUpText.trim()
                            if (clean.isNotEmpty()) {
                                onSendFollowUp(clean)
                                followUpText = ""
                            }
                        },
                        enabled = followUpText.trim().isNotEmpty(),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("student_chat_followup_send_${ticket.id}")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Send,
                            contentDescription = "Send chat reply",
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(onClick = onMarkResolved) {
                        Icon(
                            imageVector = Icons.Filled.CheckCircle,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Mark Issue Resolved")
                    }
                }
            }
        }
    }
}

@Composable
private fun SupportChatBubbleList(
    entries: List<SupportChatEntry>,
    viewerIsStudent: Boolean
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        entries.forEach { entry ->
            val isFromStudent = entry.role.equals("STUDENT", ignoreCase = true)
            val alignRight = if (viewerIsStudent) isFromStudent else !isFromStudent
            val bubbleBg = when {
                isFromStudent -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f)
                entry.role.equals("ADMIN", ignoreCase = true) -> EmeraldSuccess.copy(alpha = 0.14f)
                else -> MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.75f)
            }
            val senderLabel = when {
                isFromStudent -> "${entry.senderName} (Student)"
                entry.role.equals("ADMIN", ignoreCase = true) -> "${entry.senderName} (Admin)"
                else -> "${entry.senderName} (Staff)"
            }
            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = if (alignRight) Alignment.CenterEnd else Alignment.CenterStart
            ) {
                Surface(
                    color = bubbleBg,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.widthIn(max = 310.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = senderLabel,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = if (isFromStudent) IndigoPrimary else EmeraldSuccess
                        )
                        Text(
                            text = entry.text,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }
    }
}

fun LazyListScope.adminHelplineConfigItem(
    helplineConfig: CloudHelplineConfig?,
    onSaveHelplineConfig: (phoneNumber: String, supportHours: String, supportNote: String) -> Unit
) {
    item(key = "admin_helpline_editor") {
        AdminHelplineEditorCard(
            helplineConfig = helplineConfig,
            onSaveHelplineConfig = onSaveHelplineConfig
        )
    }
}

@Composable
private fun AdminHelplineEditorCard(
    helplineConfig: CloudHelplineConfig?,
    onSaveHelplineConfig: (phoneNumber: String, supportHours: String, supportNote: String) -> Unit
) {
    var phone by remember { mutableStateOf(helplineConfig?.phoneNumber.orEmpty()) }
    var hours by remember {
        mutableStateOf(
            helplineConfig?.supportHours?.ifBlank { "Mon–Sat, 9 AM – 8 PM" }
                ?: "Mon–Sat, 9 AM – 8 PM"
        )
    }
    var note by remember {
        mutableStateOf(
            helplineConfig?.supportNote?.ifBlank { "Call helpline or chat with Kolistefre Support" }
                ?: "Call helpline or chat with Kolistefre Support"
        )
    }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(helplineConfig) {
        if (helplineConfig != null) {
            phone = helplineConfig.phoneNumber
            if (helplineConfig.supportHours.isNotBlank()) hours = helplineConfig.supportHours
            if (helplineConfig.supportNote.isNotBlank()) note = helplineConfig.supportNote
        }
    }

    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.Phone,
                    contentDescription = null,
                    tint = IndigoPrimary
                )
                Column {
                    Text(
                        text = "Student Home Helpline Number",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Whatever number you save here appears on the front of the Student Home Page.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            OutlinedTextField(
                value = phone,
                onValueChange = { phone = it },
                label = { Text("Helpline Phone Number (e.g. +91 98765 43210)") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("admin_helpline_phone_input")
            )

            OutlinedTextField(
                value = hours,
                onValueChange = { hours = it },
                label = { Text("Support Timing (e.g. Mon–Sat, 9 AM – 8 PM)") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("admin_helpline_hours_input")
            )

            OutlinedTextField(
                value = note,
                onValueChange = { note = it },
                label = { Text("Banner Subtitle on Student Home") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("admin_helpline_note_input")
            )

            if (errorMsg != null) {
                Text(
                    text = errorMsg ?: "",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }

            Button(
                onClick = {
                    val clean = phone.trim()
                    if (clean.isNotEmpty() && clean.count { it.isDigit() } < 6) {
                        errorMsg = "Enter a valid phone number (at least 6 digits), or leave blank to hide call button."
                    } else {
                        errorMsg = null
                        onSaveHelplineConfig(clean, hours.trim(), note.trim())
                    }
                },
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("admin_save_helpline_btn")
            ) {
                Icon(
                    imageVector = Icons.Filled.Call,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text("Save Helpline Number for Students")
            }
        }
    }
}

fun LazyListScope.supportInboxSectionItems(
    roleLabel: String,
    roleTag: String,
    ticketsState: UiState<List<CloudSupportTicket>>,
    selectedFilter: SupportTicketStatus?,
    onSelectFilter: (SupportTicketStatus?) -> Unit,
    onReplyTicket: (ticketId: String, replyText: String, roleLabel: String, status: SupportTicketStatus) -> Unit
) {
    when (ticketsState) {
        is UiState.Loading -> {
            item(key = "${roleTag}_support_loading") {
                LoadingStateView(message = "Loading customer service inbox...")
            }
        }
        is UiState.Error -> {
            item(key = "${roleTag}_support_error") {
                ErrorBanner(message = ticketsState.message)
            }
        }
        is UiState.Success -> {
            val allTickets = ticketsState.data
            val openCount = allTickets.count {
                SupportTicketStatus.fromRaw(it.status) == SupportTicketStatus.OPEN
            }
            val repliedCount = allTickets.count {
                SupportTicketStatus.fromRaw(it.status) == SupportTicketStatus.REPLIED
            }
            val filtered = if (selectedFilter == null) {
                allTickets
            } else {
                allTickets.filter { SupportTicketStatus.fromRaw(it.status) == selectedFilter }
            }

            item(key = "${roleTag}_support_kpis") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    StatTile(
                        icon = Icons.Filled.HeadsetMic,
                        label = "Open",
                        value = "$openCount",
                        accentColor = CoralAlert,
                        modifier = Modifier.weight(1f)
                    )
                    StatTile(
                        icon = Icons.Filled.MarkChatRead,
                        label = "Replied",
                        value = "$repliedCount",
                        accentColor = IndigoPrimary,
                        modifier = Modifier.weight(1f)
                    )
                    StatTile(
                        icon = Icons.Filled.SupportAgent,
                        label = "Total",
                        value = "${allTickets.size}",
                        accentColor = EmeraldSuccess,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            item(key = "${roleTag}_support_filters") {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                        FilterChip(
                            selected = selectedFilter == null,
                            onClick = { onSelectFilter(null) },
                            label = { Text("All (${allTickets.size})") }
                        )
                    }
                    items(SupportTicketStatus.entries) { st ->
                        val cnt = allTickets.count { SupportTicketStatus.fromRaw(it.status) == st }
                        FilterChip(
                            selected = selectedFilter == st,
                            onClick = { onSelectFilter(st) },
                            label = { Text("${st.label} ($cnt)") }
                        )
                    }
                }
            }

            if (filtered.isEmpty()) {
                item(key = "${roleTag}_support_empty") {
                    EmptyStateCard(
                        icon = Icons.Filled.SupportAgent,
                        title = if (allTickets.isEmpty()) {
                            "No student support requests yet"
                        } else {
                            "No ${selectedFilter?.label ?: ""} tickets"
                        },
                        subtitle = "When students submit a question from Student Home Customer Service, $roleLabel can read and reply right here."
                    )
                }
            } else {
                items(filtered, key = { "${roleTag}_ticket_${it.id}" }) { ticket ->
                    SupportTicketReplyCard(
                        ticket = ticket,
                        roleLabel = roleLabel,
                        roleTag = roleTag,
                        onReply = { replyText, newStatus ->
                            onReplyTicket(ticket.id, replyText, roleLabel, newStatus)
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun SupportTicketReplyCard(
    ticket: CloudSupportTicket,
    roleLabel: String,
    roleTag: String,
    onReply: (replyText: String, newStatus: SupportTicketStatus) -> Unit
) {
    val context = LocalContext.current
    val status = SupportTicketStatus.fromRaw(ticket.status)
    var replyDraft by remember(ticket.id, ticket.replyText) {
        mutableStateOf(ticket.replyText)
    }

    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("${roleTag}_support_card_${ticket.id}")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = ticket.studentName.ifBlank { "Student" },
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = ticket.category,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                SupportStatusBadge(status = status)
            }

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                if (ticket.studentEmail.isNotBlank()) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Email,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = ticket.studentEmail,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                if (ticket.studentPhone.isNotBlank()) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Phone,
                                contentDescription = null,
                                tint = EmeraldSuccess,
                                modifier = Modifier.size(15.dp)
                            )
                            Text(
                                text = ticket.studentPhone,
                                style = MaterialTheme.typography.bodySmall,
                                fontFamily = JetBrainsMono
                            )
                        }
                        TextButton(onClick = { openDialerForNumber(context, ticket.studentPhone) }) {
                            Text("Call Student")
                        }
                    }
                }
            }

            val threadEntries = remember(ticket.id, ticket.chatMessages, ticket.message, ticket.replyText) {
                decodeSupportChatThread(ticket)
            }
            Text(
                text = ticket.subject,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )
            SupportChatBubbleList(entries = threadEntries, viewerIsStudent = false)

            OutlinedTextField(
                value = replyDraft,
                onValueChange = { replyDraft = it },
                label = { Text("Write reply to student ($roleLabel)") },
                minLines = 2,
                maxLines = 4,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("${roleTag}_support_reply_input_${ticket.id}")
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = {
                        val clean = replyDraft.trim()
                        if (clean.isNotEmpty()) {
                            onReply(clean, SupportTicketStatus.REPLIED)
                        }
                    },
                    enabled = replyDraft.trim().isNotEmpty(),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("${roleTag}_support_send_reply_${ticket.id}")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Send,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Send Reply")
                }

                OutlinedButton(
                    onClick = {
                        val clean = replyDraft.trim().ifBlank {
                            ticket.replyText.ifBlank { "Issue resolved by $roleLabel." }
                        }
                        onReply(clean, SupportTicketStatus.RESOLVED)
                    },
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = EmeraldSuccess),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("${roleTag}_support_resolve_${ticket.id}")
                ) {
                    Icon(
                        imageVector = Icons.Filled.CheckCircle,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Resolve")
                }
            }
        }
    }
}

@Composable
private fun SupportStatusBadge(status: SupportTicketStatus) {
    val bgColor: Color
    val fgColor: Color
    when (status) {
        SupportTicketStatus.OPEN -> {
            bgColor = CoralAlert.copy(alpha = 0.14f)
            fgColor = CoralAlert
        }
        SupportTicketStatus.REPLIED -> {
            bgColor = IndigoPrimary.copy(alpha = 0.14f)
            fgColor = IndigoPrimary
        }
        SupportTicketStatus.RESOLVED -> {
            bgColor = EmeraldSuccess.copy(alpha = 0.14f)
            fgColor = EmeraldSuccess
        }
    }
    Surface(
        color = bgColor,
        shape = RoundedCornerShape(50)
    ) {
        Text(
            text = status.label.uppercase(),
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = fgColor,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
        )
    }
}

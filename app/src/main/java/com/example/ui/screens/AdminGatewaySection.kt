package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.example.data.GatewayConfigStatus
import com.example.model.GatewayConfigEntity
import com.example.model.PaymentStatus
import com.example.model.PaymentTransactionEntity
import com.example.ui.theme.AmberAccent
import com.example.ui.theme.CoralAlert
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.JetBrainsMono

fun LazyListScope.adminGatewaySectionItems(
    gatewayStatus: GatewayConfigStatus,
    gatewayConfigEntity: GatewayConfigEntity?,
    paymentTransactions: List<PaymentTransactionEntity>,
    onSaveGatewayConfig: (publicKeyId: String, backendUrl: String, serverSecretNote: String) -> Unit,
    onResetGatewayConfig: () -> Unit
) {
    item {
        MasterAdminGatewayEditorCard(
            gatewayStatus = gatewayStatus,
            gatewayConfigEntity = gatewayConfigEntity,
            onSaveGatewayConfig = onSaveGatewayConfig,
            onResetGatewayConfig = onResetGatewayConfig
        )
    }

    item {
        MasterAdminGatewayInspectorCard(
            gatewayStatus = gatewayStatus,
            gatewayConfigEntity = gatewayConfigEntity
        )
    }

    item {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Gateway Transaction Ledger (${paymentTransactions.size})",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onBackground
            )
            Icon(
                imageVector = Icons.Filled.ReceiptLong,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary
            )
        }
    }

    if (paymentTransactions.isEmpty()) {
        item {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "No student payment orders yet. Once a student initiates Razorpay checkout, every order ID, payment ID, and verification status appears here for Master Admin review.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(16.dp)
                )
            }
        }
    } else {
        items(paymentTransactions, key = { it.id }) { tx ->
            AdminPaymentTransactionCard(tx = tx)
        }
    }
}

@Composable
private fun MasterAdminGatewayInspectorCard(
    gatewayStatus: GatewayConfigStatus,
    gatewayConfigEntity: GatewayConfigEntity?
) {
    var revealKey by remember { mutableStateOf(false) }

    val maskedOrFullKey = when {
        gatewayStatus.activeKeyId.isBlank() -> "Not configured"
        revealKey -> gatewayStatus.activeKeyId
        gatewayStatus.activeKeyId.length <= 8 -> "••••••••"
        else -> "${gatewayStatus.activeKeyId.take(8)}••••${gatewayStatus.activeKeyId.takeLast(4)}"
    }

    val backendText = gatewayStatus.activeBackendUrl.ifBlank { "Optional (Instant Batch Unlock active)" }
    val secretNote = gatewayConfigEntity?.serverSecretNote?.takeIf { it.isNotBlank() }
        ?: "Protected on your backend server only — never stored inside the APK"

    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("admin_gateway_inspector_card")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Security,
                        contentDescription = null,
                        tint = if (gatewayStatus.isReady) EmeraldSuccess else AmberAccent
                    )
                    Column {
                        Text(
                            text = "Active Gateway Status & Vault",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Source: ${gatewayStatus.sourceLabel}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Surface(
                    color = if (gatewayStatus.isReady) {
                        EmeraldSuccess.copy(alpha = 0.14f)
                    } else {
                        AmberAccent.copy(alpha = 0.16f)
                    },
                    shape = RoundedCornerShape(50)
                ) {
                    Text(
                        text = when {
                            gatewayStatus.hasServerVerification -> "LIVE READY"
                            gatewayStatus.isReady -> "INSTANT READY"
                            else -> "SETUP NEEDED"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = if (gatewayStatus.isReady) EmeraldSuccess else AmberAccent,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            HorizontalDivider()

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Public API Key (RAZORPAY_KEY_ID)",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = maskedOrFullKey,
                        style = MaterialTheme.typography.bodyMedium,
                        fontFamily = JetBrainsMono,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                IconButton(
                    onClick = { revealKey = !revealKey },
                    modifier = Modifier.testTag("admin_toggle_reveal_key")
                ) {
                    Icon(
                        imageVector = if (revealKey) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                        contentDescription = if (revealKey) "Hide API Key" else "Show API Key"
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "Backend Verification URL (HTTPS)",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = backendText,
                    style = MaterialTheme.typography.bodySmall,
                    fontFamily = JetBrainsMono,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "Endpoints: POST /api/payments/create-order  •  POST /api/payments/verify",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            Surface(
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Icon(
                        imageVector = Icons.Filled.Lock,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "RAZORPAY_KEY_SECRET (Server-Side Protected)",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = secretNote,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MasterAdminGatewayEditorCard(
    gatewayStatus: GatewayConfigStatus,
    gatewayConfigEntity: GatewayConfigEntity?,
    onSaveGatewayConfig: (publicKeyId: String, backendUrl: String, serverSecretNote: String) -> Unit,
    onResetGatewayConfig: () -> Unit
) {
    var keyInput by remember(gatewayConfigEntity?.publicKeyId, gatewayStatus.activeKeyId) {
        mutableStateOf(
            gatewayConfigEntity?.publicKeyId?.takeIf { it.isNotBlank() }
                ?: gatewayStatus.activeKeyId
        )
    }
    var urlInput by remember(gatewayConfigEntity?.backendBaseUrl, gatewayStatus.activeBackendUrl) {
        mutableStateOf(
            gatewayConfigEntity?.backendBaseUrl?.takeIf { it.isNotBlank() }
                ?: gatewayStatus.activeBackendUrl
        )
    }
    var secretNoteInput by remember(gatewayConfigEntity?.serverSecretNote) {
        mutableStateOf(gatewayConfigEntity?.serverSecretNote ?: "Stored securely on backend server only")
    }
    var showKeyInput by remember { mutableStateOf(true) }
    var inlineError by remember { mutableStateOf<String?>(null) }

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
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Attach Payment Gateway (Admin)",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(
                        text = "RAZORPAY",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }
            Text(
                text = "Enter your public Razorpay Key ID to sync live instant checkout to all students. Optional: add an HTTPS backend URL if you also want server-side order & signature verification.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            OutlinedTextField(
                value = keyInput,
                onValueChange = {
                    keyInput = it
                    inlineError = null
                },
                label = { Text("Public Razorpay Key ID (e.g. rzp_test_...)") },
                leadingIcon = { Icon(Icons.Filled.Key, contentDescription = null) },
                trailingIcon = {
                    IconButton(onClick = { showKeyInput = !showKeyInput }) {
                        Icon(
                            imageVector = if (showKeyInput) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                            contentDescription = if (showKeyInput) "Hide input" else "Reveal input"
                        )
                    }
                },
                visualTransformation = if (showKeyInput) VisualTransformation.None else PasswordVisualTransformation(),
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("admin_gateway_key_input")
            )

            OutlinedTextField(
                value = urlInput,
                onValueChange = {
                    urlInput = it
                    inlineError = null
                },
                label = { Text("HTTPS Verification URL (Optional, e.g. https://pay.yourdomain.com/)") },
                leadingIcon = { Icon(Icons.Filled.Public, contentDescription = null) },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("admin_gateway_url_input")
            )

            OutlinedTextField(
                value = secretNoteInput,
                onValueChange = { secretNoteInput = it },
                label = { Text("Backend Secret Status Note (optional)") },
                leadingIcon = { Icon(Icons.Filled.Lock, contentDescription = null) },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("admin_gateway_secret_note_input")
            )

            if (inlineError != null) {
                Text(
                    text = inlineError ?: "",
                    style = MaterialTheme.typography.bodySmall,
                    color = CoralAlert
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        keyInput = ""
                        urlInput = ""
                        secretNoteInput = "Stored securely on backend server only"
                        inlineError = null
                        onResetGatewayConfig()
                    },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("admin_gateway_reset_btn")
                ) {
                    Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Clear")
                }

                Button(
                    onClick = {
                        val trimmedKey = keyInput.trim()
                        val trimmedUrl = urlInput.trim()
                        when {
                            trimmedKey.isEmpty() -> {
                                inlineError = "Enter your Public Razorpay Key ID (rzp_test_... or rzp_live_...)."
                            }
                            trimmedKey.contains("secret", ignoreCase = true) -> {
                                inlineError = "Never enter a private Secret Key here — use Public Key ID only."
                            }
                            trimmedUrl.isNotEmpty() && !trimmedUrl.startsWith("https://", ignoreCase = true) -> {
                                inlineError = "Optional Backend URL must start with https:// (or leave blank)."
                            }
                            else -> {
                                inlineError = null
                                onSaveGatewayConfig(trimmedKey, trimmedUrl, secretNoteInput)
                            }
                        }
                    },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("admin_gateway_save_btn")
                ) {
                    Icon(Icons.Filled.Save, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Save & Activate")
                }
            }
        }
    }
}

@Composable
private fun AdminPaymentTransactionCard(tx: PaymentTransactionEntity) {
    val status = PaymentStatus.fromRaw(tx.status)
    val statusColor = when (status) {
        PaymentStatus.SUCCESS -> EmeraldSuccess
        PaymentStatus.FAILED -> CoralAlert
        PaymentStatus.VERIFICATION_PENDING, PaymentStatus.CREATED -> AmberAccent
    }
    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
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
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.weight(1f)
            ) {
                Icon(
                    imageVector = if (status == PaymentStatus.SUCCESS) {
                        Icons.Filled.CheckCircle
                    } else {
                        Icons.Filled.ErrorOutline
                    },
                    contentDescription = null,
                    tint = statusColor
                )
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = tx.batchTitle,
                        style = MaterialTheme.typography.titleSmall
                    )
                    Text(
                        text = tx.message,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (tx.orderId.isNotBlank() || tx.paymentId.isNotBlank()) {
                        Text(
                            text = buildString {
                                if (tx.orderId.isNotBlank()) append("Order: ${tx.orderId}")
                                if (tx.paymentId.isNotBlank()) {
                                    if (isNotEmpty()) append(" • ")
                                    append("Pay: ${tx.paymentId}")
                                }
                            },
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = JetBrainsMono,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = "₹${tx.amountPaise / 100L}",
                    style = MaterialTheme.typography.titleSmall,
                    fontFamily = JetBrainsMono,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = status.label,
                    style = MaterialTheme.typography.labelSmall,
                    color = statusColor
                )
            }
        }
    }
}

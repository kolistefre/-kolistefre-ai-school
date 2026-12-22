package com.example.ui.components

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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ConfirmationNumber
import androidx.compose.material.icons.filled.LocalOffer
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.CloudCoupon
import com.example.model.Batch
import com.example.ui.theme.AmberAccent
import com.example.ui.theme.CoralAlert
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.IndigoPrimary
import com.example.ui.theme.JetBrainsMono

fun LazyListScope.couponManagerSectionItems(
    batches: List<Batch>,
    coupons: List<CloudCoupon>,
    onCreateCoupon: (
        rawCode: String,
        discountType: String,
        discountValue: Long,
        targetBatchId: String,
        targetBatchTitle: String
    ) -> Unit,
    onToggleCouponActive: (CloudCoupon, Boolean) -> Unit,
    onDeleteCoupon: (String) -> Unit
) {
    item(key = "admin_coupon_creator_card") {
        CouponCreatorCard(
            batches = batches,
            onCreateCoupon = onCreateCoupon
        )
    }

    item(key = "admin_coupon_list_header") {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Active & Saved Coupons (${coupons.size})",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "Validates per target batch",
                style = MaterialTheme.typography.labelSmall,
                color = IndigoPrimary
            )
        }
    }

    if (coupons.isEmpty()) {
        item(key = "admin_coupon_empty") {
            EmptyStateCard(
                icon = Icons.Filled.ConfirmationNumber,
                title = "No discount coupons created yet",
                subtitle = "Create a coupon code above for a specific batch (or All Batches) and share it with students."
            )
        }
    } else {
        items(coupons, key = { "admin_cpn_${it.id}" }) { coupon ->
            AdminCouponCard(
                coupon = coupon,
                onToggleActive = { active -> onToggleCouponActive(coupon, active) },
                onDelete = { onDeleteCoupon(coupon.id) }
            )
        }
    }
}

@Composable
private fun CouponCreatorCard(
    batches: List<Batch>,
    onCreateCoupon: (
        rawCode: String,
        discountType: String,
        discountValue: Long,
        targetBatchId: String,
        targetBatchTitle: String
    ) -> Unit
) {
    var code by remember { mutableStateOf("") }
    var discountType by remember { mutableStateOf("PERCENT") }
    var valueText by remember { mutableStateOf("20") }
    var selectedBatchId by remember { mutableStateOf(batches.firstOrNull()?.id ?: "ALL") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(batches) {
        if (selectedBatchId != "ALL" && batches.none { it.id == selectedBatchId }) {
            selectedBatchId = batches.firstOrNull()?.id ?: "ALL"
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
                    imageVector = Icons.Filled.LocalOffer,
                    contentDescription = null,
                    tint = IndigoPrimary
                )
                Column {
                    Text(
                        text = "Create Batch Discount Coupon",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Pick the exact batch where this coupon applies — students can only apply it to that batch.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            OutlinedTextField(
                value = code,
                onValueChange = { raw ->
                    code = raw.uppercase().filter { it.isLetterOrDigit() || it == '_' || it == '-' }.take(24)
                },
                label = { Text("Coupon Code (e.g. LAKSHYA20 or FREE500)") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("admin_coupon_code_input")
            )

            Text(
                text = "Discount Type & Amount",
                style = MaterialTheme.typography.labelLarge
            )

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = discountType == "PERCENT",
                    onClick = { discountType = "PERCENT" },
                    label = { Text("% Percentage Off") },
                    modifier = Modifier.testTag("admin_coupon_type_percent")
                )
                FilterChip(
                    selected = discountType == "FLAT_INR",
                    onClick = { discountType = "FLAT_INR" },
                    label = { Text("Flat ₹ Off") },
                    modifier = Modifier.testTag("admin_coupon_type_flat")
                )
            }

            OutlinedTextField(
                value = valueText,
                onValueChange = { valueText = it.filter { c -> c.isDigit() }.take(6) },
                label = {
                    Text(
                        if (discountType == "PERCENT") "Discount Percentage (1 - 100%)"
                        else "Flat Discount Amount in ₹ (1 - 1,00,000)"
                    )
                },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("admin_coupon_value_input")
            )

            Text(
                text = "Applicable Batch (Discount goes ONLY to selected batch)",
                style = MaterialTheme.typography.labelLarge
            )

            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(batches, key = { "cpn_pick_${it.id}" }) { batch ->
                    FilterChip(
                        selected = selectedBatchId == batch.id,
                        onClick = { selectedBatchId = batch.id },
                        label = { Text("${batch.title} (${batch.priceTag})") },
                        modifier = Modifier.testTag("admin_coupon_batch_${batch.id}")
                    )
                }
                item(key = "cpn_pick_all") {
                    FilterChip(
                        selected = selectedBatchId == "ALL",
                        onClick = { selectedBatchId = "ALL" },
                        label = { Text("All Batches") },
                        modifier = Modifier.testTag("admin_coupon_batch_all")
                    )
                }
            }

            if (errorMsg != null) {
                Text(
                    text = errorMsg ?: "",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }

            Button(
                onClick = {
                    val cleanCode = code.trim().uppercase()
                    val numVal = valueText.toLongOrNull() ?: 0L
                    val maxAllowed = if (discountType == "PERCENT") 100L else 100_000L
                    val targetTitle = if (selectedBatchId == "ALL") {
                        "All Batches"
                    } else {
                        batches.firstOrNull { it.id == selectedBatchId }?.title.orEmpty()
                    }
                    when {
                        cleanCode.length < 2 -> errorMsg = "Enter a coupon code of at least 2 characters."
                        numVal < 1L || numVal > maxAllowed -> errorMsg =
                            if (discountType == "PERCENT") "Percentage must be between 1 and 100."
                            else "Flat discount must be between ₹1 and ₹1,00,000."
                        targetTitle.isBlank() -> errorMsg = "Select a target batch."
                        else -> {
                            errorMsg = null
                            onCreateCoupon(cleanCode, discountType, numVal, selectedBatchId, targetTitle)
                            code = ""
                        }
                    }
                },
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("admin_create_coupon_btn")
            ) {
                Icon(
                    imageVector = Icons.Filled.ConfirmationNumber,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text("Create Coupon Code")
            }
        }
    }
}

@Composable
private fun AdminCouponCard(
    coupon: CloudCoupon,
    onToggleActive: (Boolean) -> Unit,
    onDelete: () -> Unit
) {
    val offerText = if (coupon.discountType == "FLAT_INR") {
        "₹${coupon.discountValue} OFF"
    } else {
        "${coupon.discountValue}% OFF"
    }
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("admin_coupon_card_${coupon.code}")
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
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        color = IndigoPrimary.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            text = coupon.code,
                            style = MaterialTheme.typography.titleSmall,
                            fontFamily = JetBrainsMono,
                            fontWeight = FontWeight.Bold,
                            color = IndigoPrimary,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                    Surface(
                        color = EmeraldSuccess.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            text = offerText,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = EmeraldSuccess,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
                IconButton(
                    onClick = onDelete,
                    modifier = Modifier.testTag("admin_delete_coupon_${coupon.code}")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Delete,
                        contentDescription = "Delete coupon ${coupon.code}",
                        tint = CoralAlert
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Applies to: ${coupon.targetBatchTitle}",
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = if (coupon.active) "Active for Student Checkout" else "Paused",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (coupon.active) EmeraldSuccess else AmberAccent
                    )
                }
                Switch(
                    checked = coupon.active,
                    onCheckedChange = onToggleActive
                )
            }
        }
    }
}

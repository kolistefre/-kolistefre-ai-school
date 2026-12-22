package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.SupervisedUserCircle
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.VideoCall
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.AppPortal
import com.example.model.MAX_BATCHES_PER_STUDENT
import com.example.ui.theme.AmberAccent
import com.example.ui.theme.AmberGlow
import com.example.ui.theme.CoralAlert
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.IndigoDeep
import com.example.ui.theme.IndigoPrimary

@Composable
fun PortalGatewayScreen(
    currentUserName: String,
    currentUserEmail: String,
    enrolledBatchCount: Int,
    liveClassCount: Int,
    teacherCount: Int,
    staffCount: Int,
    batchManagerCount: Int,
    studentDataViewerCount: Int = 0,
    pendingRequestsCount: Int,
    totalBatchesCount: Int,
    teamCount: Int,
    batchGrantsCount: Int,
    gatewayReady: Boolean,
    onSelectPortal: (AppPortal) -> Unit,
    onSignOut: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding(),
        contentAlignment = Alignment.TopCenter
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .widthIn(max = 860.dp)
                .fillMaxSize()
        ) {
            val isWide = maxWidth >= 600.dp

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                item {
                    Card(
                        shape = RoundedCornerShape(24.dp),
                        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(
                                    Brush.horizontalGradient(
                                        colors = listOf(
                                            IndigoDeep,
                                            Color(0xFF162417)
                                        )
                                    )
                                )
                                .padding(18.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(16.dp)
                            ) {
                                Surface(
                                    color = Color.White,
                                    shape = RoundedCornerShape(20.dp),
                                    border = BorderStroke(2.dp, AmberGlow),
                                    shadowElevation = 4.dp,
                                    modifier = Modifier.size(92.dp)
                                ) {
                                    Image(
                                        painter = painterResource(id = R.drawable.kolistefre_logo),
                                        contentDescription = "Kolistefre AI School Logo",
                                        contentScale = ContentScale.Fit,
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .padding(6.dp)
                                    )
                                }

                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Surface(
                                        color = AmberGlow,
                                        shape = RoundedCornerShape(50)
                                    ) {
                                        Text(
                                            text = "LEARN • BUILD • GROW",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = IndigoDeep,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                        )
                                    }
                                    Text(
                                        text = stringResource(R.string.app_name),
                                        style = MaterialTheme.typography.headlineMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White
                                    )
                                    Text(
                                        text = "Choose a dedicated workspace below — Student, Teacher, Staff, or Admin.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Color.White.copy(alpha = 0.86f)
                                    )
                                }
                            }
                        }
                    }
                }

                item {
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.VerifiedUser,
                                    contentDescription = "Google verified account",
                                    tint = IndigoPrimary,
                                    modifier = Modifier.size(20.dp)
                                )
                                Column {
                                    Text(
                                        text = currentUserName.ifBlank { "Google Account" },
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = currentUserEmail.ifBlank { "Signed in via Google" },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            OutlinedButton(
                                onClick = onSignOut,
                                shape = RoundedCornerShape(50),
                                modifier = Modifier.testTag("gateway_sign_out_btn")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.Logout,
                                    contentDescription = "Sign out",
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Sign Out", style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }
                }

                item {
                    Text(
                        text = "Student Learning App",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                }

                item {
                    PortalRoleCard(
                        portal = AppPortal.STUDENT,
                        title = "Student Portal",
                        subtitle = "Batches, Live Classes & Chat, Recorded Videos, DPPs & Doubts",
                        badgeText = "$enrolledBatchCount/$MAX_BATCHES_PER_STUDENT Batches • $liveClassCount Live",
                        icon = Icons.Filled.School,
                        accentColor = IndigoPrimary,
                        onClick = { onSelectPortal(AppPortal.STUDENT) }
                    )
                }

                item {
                    Text(
                        text = "Teacher, Staff & Admin Panels",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                }

                val adminBadge = "$teamCount Team • $batchGrantsCount Grants • ${if (gatewayReady) "Gateway Ready" else "Setup Gateway"}"

                if (isWide) {
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                PortalRoleCard(
                                    portal = AppPortal.TEACHER,
                                    title = "Teacher Panel",
                                    subtitle = "Go Live, Live Chat, Save Recorded Classes, Upload Lectures & DPPs",
                                    badgeText = "$teacherCount Teachers • $liveClassCount Live",
                                    icon = Icons.Filled.VideoCall,
                                    accentColor = EmeraldSuccess,
                                    onClick = { onSelectPortal(AppPortal.TEACHER) },
                                    modifier = Modifier.weight(1f)
                                )
                                PortalRoleCard(
                                    portal = AppPortal.STAFF,
                                    title = "Staff Panel",
                                    subtitle = "Batch Access Locks, Student Approvals, Grant/Revoke & Launch Batches",
                                    badgeText = "$staffCount Staff • $pendingRequestsCount Requests • $totalBatchesCount Batches",
                                    icon = Icons.Filled.Badge,
                                    accentColor = AmberAccent,
                                    onClick = { onSelectPortal(AppPortal.STAFF) },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                PortalRoleCard(
                                    portal = AppPortal.BATCH_MANAGER,
                                    title = "Batch Manager Panel",
                                    subtitle = "1 Batch = 1 Manager • Hire Batch Teachers/Staff & Send Batch Alerts",
                                    badgeText = "$batchManagerCount Managers • 1:1 Batch",
                                    icon = Icons.Filled.SupervisedUserCircle,
                                    accentColor = IndigoPrimary,
                                    onClick = { onSelectPortal(AppPortal.BATCH_MANAGER) },
                                    modifier = Modifier.weight(1f)
                                )
                                PortalRoleCard(
                                    portal = AppPortal.ADMIN,
                                    title = "Master Admin Panel",
                                    subtitle = "Attach Payment Gateway, Assign Roles & Control Teacher Batch Access",
                                    badgeText = adminBadge,
                                    icon = Icons.Filled.AdminPanelSettings,
                                    accentColor = CoralAlert,
                                    onClick = { onSelectPortal(AppPortal.ADMIN) },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            PortalRoleCard(
                                portal = AppPortal.STUDENT_DATA,
                                title = "Student Data Portal",
                                subtitle = "Read-Only Batch Student Directory, Roll Numbers & Progress",
                                badgeText = "$studentDataViewerCount Data Viewers • Read-Only",
                                icon = Icons.Filled.People,
                                accentColor = IndigoPrimary,
                                onClick = { onSelectPortal(AppPortal.STUDENT_DATA) }
                            )
                        }
                    }
                } else {
                    item {
                        PortalRoleCard(
                            portal = AppPortal.TEACHER,
                            title = "Teacher Panel",
                            subtitle = "Go Live, Live Chat, Save Recorded Classes, Upload Lectures & DPPs",
                            badgeText = "$teacherCount Teachers • $liveClassCount Live",
                            icon = Icons.Filled.VideoCall,
                            accentColor = EmeraldSuccess,
                            onClick = { onSelectPortal(AppPortal.TEACHER) }
                        )
                    }
                    item {
                        PortalRoleCard(
                            portal = AppPortal.STAFF,
                            title = "Staff Panel",
                            subtitle = "Batch Access Locks, Student Approvals, Grant/Revoke & Launch Batches",
                            badgeText = "$staffCount Staff • $pendingRequestsCount Requests • $totalBatchesCount Batches",
                            icon = Icons.Filled.Badge,
                            accentColor = AmberAccent,
                            onClick = { onSelectPortal(AppPortal.STAFF) }
                        )
                    }
                    item {
                        PortalRoleCard(
                            portal = AppPortal.BATCH_MANAGER,
                            title = "Batch Manager Panel",
                            subtitle = "1 Batch = 1 Manager • Hire Batch Teachers/Staff & Send Batch Alerts",
                            badgeText = "$batchManagerCount Managers • 1:1 Batch",
                            icon = Icons.Filled.SupervisedUserCircle,
                            accentColor = IndigoPrimary,
                            onClick = { onSelectPortal(AppPortal.BATCH_MANAGER) }
                        )
                    }
                    item {
                        PortalRoleCard(
                            portal = AppPortal.STUDENT_DATA,
                            title = "Student Data Portal",
                            subtitle = "Read-Only Batch Student Directory, Roll Numbers & Progress",
                            badgeText = "$studentDataViewerCount Data Viewers • Read-Only",
                            icon = Icons.Filled.People,
                            accentColor = IndigoPrimary,
                            onClick = { onSelectPortal(AppPortal.STUDENT_DATA) }
                        )
                    }
                    item {
                        PortalRoleCard(
                            portal = AppPortal.ADMIN,
                            title = "Master Admin Panel",
                            subtitle = "Attach Payment Gateway, Assign Roles & Control Teacher Batch Access",
                            badgeText = adminBadge,
                            icon = Icons.Filled.AdminPanelSettings,
                            accentColor = CoralAlert,
                            onClick = { onSelectPortal(AppPortal.ADMIN) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PortalRoleCard(
    portal: AppPortal,
    title: String,
    subtitle: String,
    badgeText: String,
    icon: ImageVector,
    accentColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("gateway_portal_${portal.name}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Surface(
                color = accentColor.copy(alpha = 0.14f),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.size(56.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = title,
                        tint = accentColor,
                        modifier = Modifier.size(28.dp)
                    )
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Surface(
                    color = accentColor.copy(alpha = 0.12f),
                    shape = RoundedCornerShape(50)
                ) {
                    Text(
                        text = badgeText,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = accentColor,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Surface(
                color = accentColor,
                shape = CircleShape,
                modifier = Modifier.size(40.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                        contentDescription = "Open $title",
                        tint = Color.White,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}

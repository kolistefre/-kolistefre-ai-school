package com.example

import android.Manifest
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Quiz
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.SupervisedUserCircle
import androidx.compose.material.icons.filled.SupportAgent
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.VideoCall
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Quiz
import androidx.compose.material.icons.outlined.School
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.height
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.BatchManagerAndNotificationRepository
import com.example.data.CourseCatalogRepository
import com.example.data.CustomerServiceRepository
import com.example.data.LiveClassroomAndAccessRepository
import com.example.data.QuizAndCouponRepository
import com.example.data.ResolvedAppAccess
import com.example.data.RoleAccessRepository
import com.example.data.StudentDirectoryRepository
import com.example.data.VidyaDatabase
import com.example.data.VidyaRepository
import com.example.model.AccessRequestStatus
import com.example.model.AppPortal
import com.example.model.BatchAccessMode
import com.example.model.LiveSessionStatus
import com.example.model.Quiz
import com.example.model.StaffRole
import com.example.model.UiState
import com.example.notifications.BatchLocalNotifier
import com.example.ui.RazorpayLaunchRequest
import com.example.ui.VidyaViewModel
import com.example.ui.components.BatchCheckoutDialog
import com.example.ui.components.StudentCustomerServiceSheet
import com.example.ui.components.StudentNotificationsSheet
import com.razorpay.Checkout
import com.razorpay.PaymentData
import com.razorpay.PaymentResultWithDataListener
import org.json.JSONObject
import com.example.ui.screens.AdminPanelScreen
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.BatchDetailScreen
import com.example.ui.screens.BatchManagerPanelScreen
import com.example.ui.screens.BatchesScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.LecturePlayerScreen
import com.example.ui.screens.LiveClassRoomScreen
import com.example.ui.screens.NotesScreen
import com.example.ui.screens.PortalGatewayScreen
import com.example.ui.screens.ProfileScreen
import com.example.ui.screens.QuizRunnerScreen
import com.example.ui.screens.StaffPanelScreen
import com.example.ui.screens.StudentDataViewerScreen
import com.example.ui.screens.TeacherPanelScreen
import com.example.ui.screens.TestsScreen
import com.example.ui.screens.authStateFlow
import com.example.ui.screens.signOutFromGoogle
import com.example.ui.theme.AmberAccent
import com.example.ui.theme.CoralAlert
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.IndigoPrimary
import com.example.ui.theme.VidyaWallahTheme
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.launch

private enum class MainTab(
    val routeId: String,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    HOME("explore", R.string.nav_home, Icons.Filled.Explore, Icons.Outlined.Explore),
    BATCHES("batches", R.string.nav_batches, Icons.Filled.School, Icons.Outlined.School),
    TESTS("tests", R.string.nav_tests, Icons.Filled.Quiz, Icons.Outlined.Quiz),
    NOTES("notes", R.string.nav_doubts, Icons.Filled.MenuBook, Icons.Outlined.MenuBook),
    PROFILE("profile", R.string.nav_profile, Icons.Filled.Person, Icons.Outlined.Person)
}

private sealed interface DetailRoute {
    data class BatchDetail(val batchId: String) : DetailRoute
    data class LecturePlayer(val lectureId: String, val returnBatchId: String?) : DetailRoute
    data class QuizRunner(val quizId: String) : DetailRoute
    data class LiveRoom(val sessionId: String, val isTeacherHost: Boolean) : DetailRoute
}

class MainActivity : ComponentActivity(), PaymentResultWithDataListener {

    private var boundViewModel: VidyaViewModel? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            VidyaWallahTheme {
                val context = LocalContext.current
                val scope = rememberCoroutineScope()
                val currentUser by remember { Firebase.auth.authStateFlow() }
                    .collectAsStateWithLifecycle(initialValue = Firebase.auth.currentUser)
                var accountDeletedNotice by remember { mutableStateOf<String?>(null) }

                val signedInUser = currentUser
                if (signedInUser == null) {
                    boundViewModel = null
                    AuthScreen()
                } else {
                    key(signedInUser.uid) {
                        VidyaMainScaffold(
                            currentUser = signedInUser,
                            onBindViewModel = { vm -> boundViewModel = vm },
                            onLaunchRazorpay = { req -> launchRazorpayCheckout(req) },
                            onAccountDeletedNotice = { msg -> accountDeletedNotice = msg },
                            onSignOut = {
                                scope.launch {
                                    signOutFromGoogle(context)
                                }
                            }
                        )
                    }
                }

                if (accountDeletedNotice != null) {
                    AlertDialog(
                        onDismissRequest = { accountDeletedNotice = null },
                        title = { Text("Student ID Deleted") },
                        text = { Text(accountDeletedNotice.orEmpty()) },
                        confirmButton = {
                            Button(onClick = { accountDeletedNotice = null }) {
                                Text("OK")
                            }
                        }
                    )
                }
            }
        }
    }

    private fun launchRazorpayCheckout(request: RazorpayLaunchRequest) {
        runCatching {
            val checkout = Checkout()
            checkout.setKeyID(request.keyId)
            val options = JSONObject().apply {
                put("name", getString(R.string.app_name))
                put("description", request.batchTitle)
                if (request.orderId.isNotBlank()) {
                    put("order_id", request.orderId)
                }
                put("currency", request.currency)
                put("amount", request.amountPaise)
                put("prefill", JSONObject().apply {
                    put("name", request.studentName)
                    val email = Firebase.auth.currentUser?.email
                    if (!email.isNullOrBlank()) {
                        put("email", email)
                    }
                })
                put("theme", JSONObject().apply {
                    put("color", "#2E8B00")
                })
            }
            checkout.open(this@MainActivity, options)
        }.onFailure { err ->
            boundViewModel?.onRazorpayPaymentError(
                code = -1,
                response = err.message ?: "Unable to launch Razorpay Checkout",
                orderId = request.orderId
            )
        }
    }

    override fun onPaymentSuccess(razorpayPaymentId: String?, paymentData: PaymentData?) {
        boundViewModel?.onRazorpayPaymentSuccess(
            orderId = paymentData?.orderId,
            paymentId = paymentData?.paymentId ?: razorpayPaymentId,
            signature = paymentData?.signature
        )
    }

    override fun onPaymentError(code: Int, response: String?, paymentData: PaymentData?) {
        boundViewModel?.onRazorpayPaymentError(
            code = code,
            response = response,
            orderId = paymentData?.orderId
        )
    }
}

@Composable
private fun VidyaMainScaffold(
    currentUser: FirebaseUser,
    onBindViewModel: (VidyaViewModel) -> Unit,
    onLaunchRazorpay: (RazorpayLaunchRequest) -> Unit,
    onAccountDeletedNotice: (String) -> Unit,
    onSignOut: () -> Unit
) {
    val viewModel: VidyaViewModel = viewModel(
        key = currentUser.uid,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val db = VidyaDatabase.getInstance(app)
                val firestore = FirebaseFirestore.getInstance(
                    app.getString(R.string.firestore_database_id)
                )
                val studentDirRepo = StudentDirectoryRepository(firestore)
                VidyaViewModel(
                    repository = VidyaRepository(
                        db = db,
                        studentDirectoryRepository = studentDirRepo
                    ),
                    roleAccessRepository = RoleAccessRepository(firestore),
                    studentDirectoryRepository = studentDirRepo,
                    courseCatalogRepository = CourseCatalogRepository(firestore),
                    customerServiceRepository = CustomerServiceRepository(firestore),
                    quizAndCouponRepository = QuizAndCouponRepository(firestore),
                    batchManagerRepository = BatchManagerAndNotificationRepository(firestore),
                    liveClassroomRepository = LiveClassroomAndAccessRepository(firestore),
                    signedInUid = currentUser.uid,
                    signedInEmail = currentUser.email.orEmpty(),
                    isEmailVerified = currentUser.isEmailVerified
                )
            }
        }
    )
    LaunchedEffect(viewModel) {
        onBindViewModel(viewModel)
    }

    val appAccessState by viewModel.appAccessState.collectAsStateWithLifecycle()
    val cloudRoleGrantsState by viewModel.cloudRoleGrantsState.collectAsStateWithLifecycle()
    val studentDirectoryState by viewModel.studentDirectoryState.collectAsStateWithLifecycle()
    val batchScopedStudentsState by viewModel.batchScopedStudentsState.collectAsStateWithLifecycle()
    val helplineConfig by viewModel.helplineConfigState.collectAsStateWithLifecycle()
    val supportTicketsState by viewModel.supportTicketsState.collectAsStateWithLifecycle()
    val cloudCoupons by viewModel.cloudCouponsState.collectAsStateWithLifecycle()
    val studentBatchNotifications by viewModel.studentBatchNotificationsState.collectAsStateWithLifecycle()
    val managerNotifications by viewModel.managerNotificationsState.collectAsStateWithLifecycle()
    val batchManagerHiredGrants by viewModel.batchManagerHiredGrantsState.collectAsStateWithLifecycle()
    val batchTeamAssignments by viewModel.batchTeamAssignmentsState.collectAsStateWithLifecycle()
    val archivedBatches by viewModel.archivedBatchesState.collectAsStateWithLifecycle()
    val managerActivityLogs by viewModel.managerActivityLogsState.collectAsStateWithLifecycle()
    val readNotificationIds by viewModel.readNotificationIds.collectAsStateWithLifecycle()
    val blockedBatchIds by viewModel.blockedBatchIds.collectAsStateWithLifecycle()
    val managedRestrictions by viewModel.managedRestrictionsState.collectAsStateWithLifecycle()
    val adminStudentDeletions by viewModel.adminStudentDeletionsState.collectAsStateWithLifecycle()
    val activeSessionPolls by viewModel.activeSessionPolls.collectAsStateWithLifecycle()
    val activeSessionVotes by viewModel.activeSessionVotes.collectAsStateWithLifecycle()
    val allLiveClassNotes by viewModel.allLiveClassNotes.collectAsStateWithLifecycle()

    val context = LocalContext.current
    var hasNotificationPermission by remember(currentUser.uid) {
        mutableStateOf(BatchLocalNotifier.hasNotificationPermission(context))
    }
    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasNotificationPermission = granted || BatchLocalNotifier.hasNotificationPermission(context)
    }

    LaunchedEffect(currentUser.uid) {
        val savedRead = BatchLocalNotifier.getSavedReadIds(context, currentUser.uid)
        if (savedRead.isNotEmpty()) {
            viewModel.markAllNotificationsRead(savedRead.toList())
        }
    }
    LaunchedEffect(currentUser.uid, readNotificationIds) {
        BatchLocalNotifier.saveReadIds(context, currentUser.uid, readNotificationIds)
    }

    val profileState by viewModel.profileState.collectAsStateWithLifecycle()
    LaunchedEffect(currentUser.uid, profileState) {
        val loadedProfile = (profileState as? UiState.Success)?.data
        val googleName = currentUser.displayName?.trim().orEmpty()
        if (loadedProfile != null &&
            loadedProfile.displayName == "Champion" &&
            googleName.isNotEmpty()
        ) {
            viewModel.updateDisplayName(googleName)
        }
    }
    val enrollmentsState by viewModel.enrollmentsState.collectAsStateWithLifecycle()
    val lectureProgressState by viewModel.lectureProgressState.collectAsStateWithLifecycle()
    val quizAttemptsState by viewModel.quizAttemptsState.collectAsStateWithLifecycle()
    val studyNotesState by viewModel.studyNotesState.collectAsStateWithLifecycle()
    val allBatches by viewModel.allBatches.collectAsStateWithLifecycle()
    val allQuizzes by viewModel.allQuizzes.collectAsStateWithLifecycle()
    val accessPolicies by viewModel.accessPolicies.collectAsStateWithLifecycle()
    val accessRequests by viewModel.accessRequests.collectAsStateWithLifecycle()
    val teamMembers by viewModel.teamMembers.collectAsStateWithLifecycle()
    val teacherBatchAccess by viewModel.teacherBatchAccess.collectAsStateWithLifecycle()
    val selectedTeacherId by viewModel.selectedTeacherId.collectAsStateWithLifecycle()
    val liveSessions by viewModel.liveSessions.collectAsStateWithLifecycle()
    val liveChatMessages by viewModel.liveChatMessages.collectAsStateWithLifecycle()
    val openedLiveSessionId by viewModel.openedLiveSessionId.collectAsStateWithLifecycle()
    val statusMessage by viewModel.statusMessage.collectAsStateWithLifecycle()
    val enrollmentAlert by viewModel.enrollmentAlert.collectAsStateWithLifecycle()
    val forcedSignOutNotice by viewModel.forcedSignOutNotice.collectAsStateWithLifecycle()
    val paymentTransactions by viewModel.paymentTransactions.collectAsStateWithLifecycle()
    val myPaymentTransactions by viewModel.myPaymentTransactions.collectAsStateWithLifecycle()
    val gatewayConfigEntity by viewModel.gatewayConfigEntity.collectAsStateWithLifecycle()
    val gatewayConfigStatus by viewModel.gatewayConfigStatus.collectAsStateWithLifecycle()
    val checkoutSession by viewModel.checkoutSession.collectAsStateWithLifecycle()
    val isPaymentBusy by viewModel.isPaymentBusy.collectAsStateWithLifecycle()
    val isDeletingAccount by viewModel.isDeletingAccount.collectAsStateWithLifecycle()
    val checkoutErrorMessage by viewModel.checkoutErrorMessage.collectAsStateWithLifecycle()
    val razorpayLaunchRequest by viewModel.razorpayLaunchRequest.collectAsStateWithLifecycle()
    val unlockedBatchToOpen by viewModel.unlockedBatchToOpen.collectAsStateWithLifecycle()

    LaunchedEffect(forcedSignOutNotice) {
        val notice = forcedSignOutNotice
        if (notice != null) {
            onAccountDeletedNotice(notice)
            viewModel.clearForcedSignOutNotice()
            onSignOut()
        }
    }

    LaunchedEffect(razorpayLaunchRequest) {
        val req = razorpayLaunchRequest
        if (req != null) {
            viewModel.clearRazorpayLaunchRequest()
            onLaunchRazorpay(req)
        }
    }

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(statusMessage) {
        val msg = statusMessage
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearStatusMessage()
        }
    }

    var adminSelectedPortal by remember(currentUser.uid) { mutableStateOf<AppPortal?>(AppPortal.ADMIN) }
    var dualRolePortal by remember(currentUser.uid) { mutableStateOf(AppPortal.TEACHER) }
    var forceStudentFallback by remember(currentUser.uid) { mutableStateOf(false) }
    var selectedTab by remember(currentUser.uid) { mutableStateOf(MainTab.HOME) }
    var showMyBatchTab by remember(currentUser.uid) { mutableStateOf(false) }
    var myBatchRequestId by remember(currentUser.uid) { mutableIntStateOf(0) }
    var detailRoute by remember(currentUser.uid) { mutableStateOf<DetailRoute?>(null) }
    var showCustomerServiceSheet by remember(currentUser.uid) { mutableStateOf(false) }
    var showNotificationsSheet by remember(currentUser.uid) { mutableStateOf(false) }

    LaunchedEffect(unlockedBatchToOpen) {
        val batchId = unlockedBatchToOpen
        if (batchId != null) {
            showMyBatchTab = true
            myBatchRequestId += 1
            selectedTab = MainTab.BATCHES
            detailRoute = DetailRoute.BatchDetail(batchId)
            viewModel.clearUnlockedBatchToOpen()
        }
    }

    LaunchedEffect(detailRoute) {
        viewModel.setObservedLiveSession((detailRoute as? DetailRoute.LiveRoom)?.sessionId)
    }

    val resolvedAccess: ResolvedAppAccess? = when (val access = appAccessState) {
        is UiState.Loading -> if (forceStudentFallback) ResolvedAppAccess.StudentOnly else null
        is UiState.Error -> if (forceStudentFallback) ResolvedAppAccess.StudentOnly else null
        is UiState.Success -> access.data
    }

    if (resolvedAccess == null) {
        when (val access = appAccessState) {
            is UiState.Loading -> RoleVerificationLoadingScreen(
                email = currentUser.email.orEmpty(),
                onSignOut = onSignOut
            )
            is UiState.Error -> RoleVerificationErrorScreen(
                message = access.message,
                onRetry = { viewModel.retryRoleVerification() },
                onContinueAsStudent = { forceStudentFallback = true },
                onSignOut = onSignOut
            )
            is UiState.Success -> Unit
        }
        return
    }

    val effectivePortal: AppPortal? = when (resolvedAccess) {
        ResolvedAppAccess.Admin -> adminSelectedPortal
        is ResolvedAppAccess.TeacherOnly -> AppPortal.TEACHER
        is ResolvedAppAccess.StaffOnly -> AppPortal.STAFF
        is ResolvedAppAccess.TeacherAndStaff ->
            if (dualRolePortal == AppPortal.STAFF) AppPortal.STAFF else AppPortal.TEACHER
        is ResolvedAppAccess.BatchManagerOnly -> AppPortal.BATCH_MANAGER
        is ResolvedAppAccess.StudentDataOnly -> AppPortal.STUDENT_DATA
        ResolvedAppAccess.StudentOnly -> AppPortal.STUDENT
    }

    BackHandler(
        enabled = resolvedAccess is ResolvedAppAccess.Admin &&
            adminSelectedPortal != null &&
            detailRoute == null
    ) {
        adminSelectedPortal = null
        selectedTab = MainTab.HOME
    }

    LaunchedEffect(openedLiveSessionId) {
        val newId = openedLiveSessionId
        if (newId != null) {
            detailRoute = DetailRoute.LiveRoom(sessionId = newId, isTeacherHost = true)
            viewModel.clearOpenedLiveSessionId()
        }
    }

    val displayName = (profileState as? UiState.Success)?.data?.displayName ?: "Champion"
    val enrollments = (enrollmentsState as? UiState.Success)?.data.orEmpty()
    val enrolledBatchIds = enrollments.map { it.batchId }.toSet()
    val enrolledNotifications = remember(studentBatchNotifications, enrolledBatchIds) {
        studentBatchNotifications.filter { enrolledBatchIds.contains(it.batchId) }
    }
    val unreadNotificationCount = enrolledNotifications.count { !readNotificationIds.contains(it.id) }
    val progressList = (lectureProgressState as? UiState.Success)?.data.orEmpty()

    LaunchedEffect(effectivePortal, enrolledBatchIds, enrolledNotifications) {
        if (effectivePortal == AppPortal.STUDENT && enrolledNotifications.isNotEmpty()) {
            BatchLocalNotifier.notifyNewBatchAlerts(
                context = context,
                uid = currentUser.uid,
                enrolledBatchIds = enrolledBatchIds,
                notifications = enrolledNotifications
            )
        }
    }

    val requestPostNotificationPermissionIfNeeded = {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            !BatchLocalNotifier.hasNotificationPermission(context)
        ) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            snackbarHost = { SnackbarHost(snackbarHostState) },
            contentWindowInsets = WindowInsets.navigationBars,
            topBar = {
                val portal = effectivePortal
                if (detailRoute == null && portal != null) {
                    val dualToggleLabel = if (resolvedAccess is ResolvedAppAccess.TeacherAndStaff) {
                        if (portal == AppPortal.TEACHER) "Staff App" else "Teacher App"
                    } else null
                    PortalWorkspaceTopBar(
                        portal = portal,
                        accountEmail = currentUser.email.orEmpty(),
                        canSwitchAllPortals = resolvedAccess is ResolvedAppAccess.Admin,
                        dualRoleToggleLabel = dualToggleLabel,
                        unreadNotificationCount = if (portal == AppPortal.STUDENT) unreadNotificationCount else 0,
                        onOpenNotifications = if (portal == AppPortal.STUDENT) {
                            {
                                requestPostNotificationPermissionIfNeeded()
                                showNotificationsSheet = true
                            }
                        } else null,
                        onOpenSupportChat = if (portal == AppPortal.STUDENT) {
                            { showCustomerServiceSheet = true }
                        } else null,
                        onBackToGateway = {
                            adminSelectedPortal = null
                            selectedTab = MainTab.HOME
                        },
                        onToggleDualRole = {
                            dualRolePortal = if (dualRolePortal == AppPortal.TEACHER) {
                                AppPortal.STAFF
                            } else {
                                AppPortal.TEACHER
                            }
                        },
                        onSignOut = if (resolvedAccess !is ResolvedAppAccess.StudentOnly) onSignOut else null
                    )
                }
            },
            bottomBar = {
                if (!useRail && detailRoute == null && effectivePortal == AppPortal.STUDENT) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface,
                        windowInsets = WindowInsets.navigationBars
                    ) {
                        MainTab.entries.forEach { tab ->
                            val selected = selectedTab == tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = { selectedTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = stringResource(tab.labelRes)
                                    )
                                },
                                label = { Text(stringResource(tab.labelRes)) },
                                modifier = Modifier.testTag("nav_tab_${tab.routeId}")
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail && detailRoute == null && effectivePortal == AppPortal.STUDENT) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.fillMaxHeight()
                    ) {
                        MainTab.entries.forEach { tab ->
                            val selected = selectedTab == tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { selectedTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = stringResource(tab.labelRes)
                                    )
                                },
                                label = { Text(stringResource(tab.labelRes)) },
                                modifier = Modifier.testTag("nav_rail_${tab.routeId}")
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    when (val detail = detailRoute) {
                        is DetailRoute.BatchDetail -> {
                            val batch = allBatches.firstOrNull { it.id == detail.batchId }
                            if (batch == null) {
                                detailRoute = null
                            } else {
                                val isEnrolled = enrolledBatchIds.contains(batch.id)
                                val accessMode = accessPolicies[batch.id] ?: BatchAccessMode.OPEN
                                val thisBatchNotifications = if (isEnrolled) {
                                    enrolledNotifications.filter { it.batchId == batch.id }
                                } else {
                                    emptyList()
                                }
                                BatchDetailScreen(
                                    batch = batch,
                                    isEnrolled = isEnrolled,
                                    accessMode = accessMode,
                                    activeEnrollmentCount = enrollments.size,
                                    progressList = progressList,
                                    liveSessions = liveSessions,
                                    batchNotifications = thisBatchNotifications,
                                    onBack = { detailRoute = null },
                                    onToggleEnroll = {
                                        if (!isEnrolled) requestPostNotificationPermissionIfNeeded()
                                        viewModel.toggleBatchEnrollment(batch)
                                    },
                                    onOpenLecture = { lecture ->
                                        if (enrolledBatchIds.contains(lecture.batchId)) {
                                            detailRoute = DetailRoute.LecturePlayer(
                                                lectureId = lecture.id,
                                                returnBatchId = batch.id
                                            )
                                        } else {
                                            viewModel.toggleBatchEnrollment(batch)
                                        }
                                    },
                                    onJoinLiveSession = { session ->
                                        if (blockedBatchIds.contains(session.batchId)) {
                                            viewModel.showEnrollmentAlert(
                                                "You are blocked from ${session.batchTitle} and cannot attend Live Classes until Master Admin or Batch Manager unblocks you."
                                            )
                                        } else if (enrolledBatchIds.contains(session.batchId)) {
                                            detailRoute = DetailRoute.LiveRoom(
                                                sessionId = session.id,
                                                isTeacherHost = false
                                            )
                                        } else {
                                            viewModel.toggleBatchEnrollment(batch)
                                        }
                                    },
                                    onLockedLectureClick = {
                                        viewModel.toggleBatchEnrollment(batch)
                                    },
                                    rollNumber = enrollments.firstOrNull { it.batchId == batch.id }?.rollNumber.orEmpty(),
                                    isBlockedInBatch = blockedBatchIds.contains(batch.id),
                                    batchClassNotes = allLiveClassNotes.filter { it.batchId == batch.id }
                                )
                            }
                        }

                        is DetailRoute.LecturePlayer -> {
                            val lecture = allBatches.flatMap { it.lectures }
                                .firstOrNull { it.id == detail.lectureId }
                            val hasBatchAccess = lecture != null && (
                                enrollmentsState !is UiState.Success ||
                                    enrolledBatchIds.contains(lecture.batchId)
                                )
                            if (lecture == null || !hasBatchAccess) {
                                LaunchedEffect(detail.lectureId, hasBatchAccess) {
                                    if (lecture != null && !hasBatchAccess) {
                                        viewModel.showEnrollmentAlert(
                                            "Enroll in this batch first. Students can only access lectures of batches they have joined."
                                        )
                                    }
                                    detailRoute = null
                                }
                            } else {
                                val prog = progressList.firstOrNull { it.lectureId == lecture.id }
                                val archivedChat = if (lecture.sourceLiveSessionId != null) {
                                    liveChatMessages.filter { it.sessionId == lecture.sourceLiveSessionId }
                                } else {
                                    emptyList()
                                }
                                LecturePlayerScreen(
                                    lecture = lecture,
                                    progress = prog,
                                    archivedLiveChat = archivedChat,
                                    classNotes = allLiveClassNotes.filter {
                                        it.batchId == lecture.batchId &&
                                            (lecture.sourceLiveSessionId == null ||
                                                it.sessionId == lecture.sourceLiveSessionId ||
                                                it.subject.equals(lecture.subject, ignoreCase = true))
                                    },
                                    onBack = {
                                        detailRoute = detail.returnBatchId?.let { DetailRoute.BatchDetail(it) }
                                    },
                                    onSaveProgress = { completed, bookmarked, watchedSeconds ->
                                        viewModel.saveLectureState(
                                            lectureId = lecture.id,
                                            batchId = lecture.batchId,
                                            completed = completed,
                                            bookmarked = bookmarked,
                                            watchedSeconds = watchedSeconds
                                        )
                                    }
                                )
                            }
                        }

                        is DetailRoute.QuizRunner -> {
                            val quiz = allQuizzes.firstOrNull { it.id == detail.quizId }
                            val hasQuizAccess = quiz != null && (
                                quiz.isUniversal ||
                                    quiz.targetBatchId.isBlank() ||
                                    enrollmentsState !is UiState.Success ||
                                    enrolledBatchIds.contains(quiz.targetBatchId)
                                )
                            if (quiz == null || !hasQuizAccess) {
                                LaunchedEffect(detail.quizId, hasQuizAccess) {
                                    if (quiz != null && !hasQuizAccess) {
                                        val batchName = quiz.targetBatchTitle.ifBlank { "this batch" }
                                        viewModel.showEnrollmentAlert(
                                            "Only students enrolled in '$batchName' can attempt this test. Enroll first or try a Universal Open Test."
                                        )
                                    }
                                    detailRoute = null
                                }
                            } else {
                                QuizRunnerScreen(
                                    quiz = quiz,
                                    onExit = { detailRoute = null },
                                    onSubmitResult = { score, maxScore, correct, total, elapsed ->
                                        viewModel.recordQuizAttempt(
                                            quiz = quiz,
                                            score = score,
                                            maxScore = maxScore,
                                            correctCount = correct,
                                            totalQuestions = total,
                                            timeSpentSeconds = elapsed
                                        )
                                    }
                                )
                            }
                        }

                        is DetailRoute.LiveRoom -> {
                            val session = liveSessions.firstOrNull { it.id == detail.sessionId }
                            val isBlocked = !detail.isTeacherHost && session != null && blockedBatchIds.contains(session.batchId)
                            val hasLiveAccess = session != null && (
                                detail.isTeacherHost ||
                                    (!isBlocked && (enrollmentsState !is UiState.Success ||
                                        enrolledBatchIds.contains(session.batchId)))
                                )
                            if (session == null || !hasLiveAccess) {
                                LaunchedEffect(detail.sessionId, hasLiveAccess, isBlocked) {
                                    if (session != null && isBlocked) {
                                        viewModel.showEnrollmentAlert(
                                            "You are blocked from ${session.batchTitle} and cannot attend Live Classes until Master Admin or Batch Manager unblocks you."
                                        )
                                    } else if (session != null && !hasLiveAccess) {
                                        viewModel.showEnrollmentAlert(
                                            "Enroll in ${session.batchTitle} first to attend its Live Class & Chat."
                                        )
                                    }
                                    detailRoute = null
                                }
                            } else {
                                val sessionMessages = liveChatMessages.filter { it.sessionId == session.id }
                                val activeTeacherName = teamMembers.firstOrNull { it.id == selectedTeacherId }?.name
                                    ?: session.teacherName
                                val senderName = if (detail.isTeacherHost) activeTeacherName else displayName
                                val senderRole = if (detail.isTeacherHost) "TEACHER" else "STUDENT"
                                val watchAction: (() -> Unit)? = if (session.recordingPublished && session.recordedLectureId.isNotBlank()) {
                                    {
                                        detailRoute = DetailRoute.LecturePlayer(
                                            lectureId = session.recordedLectureId,
                                            returnBatchId = session.batchId
                                        )
                                    }
                                } else null

                                LiveClassRoomScreen(
                                    session = session,
                                    messages = sessionMessages,
                                    currentSenderName = senderName,
                                    isTeacherHost = detail.isTeacherHost,
                                    onBack = { detailRoute = null },
                                    onSendMessage = { msg, isDoubt ->
                                        viewModel.sendLiveChatMessage(
                                            sessionId = session.id,
                                            senderName = senderName,
                                            senderRole = senderRole,
                                            message = msg,
                                            isDoubt = isDoubt
                                        )
                                    },
                                    onUpdateBoard = { note, formula ->
                                        viewModel.updateLiveBoard(session.id, note, formula)
                                    },
                                    onUpdateVideoUrl = if (detail.isTeacherHost) {
                                        { url -> viewModel.updateLiveVideoUrl(session.id, url) }
                                    } else null,
                                    onToggleRecordingSetting = { enabled ->
                                        viewModel.toggleLiveRecording(session.id, enabled)
                                    },
                                    onEndLiveClass = { publish ->
                                        viewModel.endLiveClass(session.id, publish)
                                    },
                                    onTogglePublishRecorded = { makeAvailable ->
                                        viewModel.setRecordedLiveAvailability(session.id, makeAvailable)
                                    },
                                    onWatchRecorded = watchAction,
                                    polls = activeSessionPolls,
                                    votes = activeSessionVotes,
                                    currentUserUid = currentUser.uid,
                                    sessionNotes = allLiveClassNotes.filter { it.sessionId == session.id },
                                    isBlockedInBatch = isBlocked,
                                    onCreatePoll = if (detail.isTeacherHost) {
                                        { q, opts, correct ->
                                            viewModel.createTeacherLivePoll(session, q, opts, correct)
                                        }
                                    } else null,
                                    onClosePoll = if (detail.isTeacherHost) {
                                        { pollId -> viewModel.closeTeacherLivePoll(pollId) }
                                    } else null,
                                    onVotePoll = if (!detail.isTeacherHost && !isBlocked) {
                                        { poll, optIdx -> viewModel.voteInLivePoll(poll, optIdx) }
                                    } else null,
                                    onPublishPostLiveNote = if (detail.isTeacherHost) {
                                        { title, content, takeaways ->
                                            viewModel.publishPostLiveNote(session, title, content, takeaways)
                                        }
                                    } else null
                                )
                            }
                        }

                        null -> {
                            when (effectivePortal) {
                                null -> {
                                    val cloudGrantsList = (cloudRoleGrantsState as? UiState.Success)?.data.orEmpty()
                                    val dataViewerEmails = (
                                        teamMembers.filter { StaffRole.fromRaw(it.role).canViewStudentDataOnly }
                                            .map { it.handle.trim().lowercase() } +
                                            cloudGrantsList.filter { StaffRole.fromRaw(it.role).canViewStudentDataOnly }
                                                .map { it.email.trim().lowercase() }
                                        ).filter { it.isNotBlank() }.toSet()
                                    PortalGatewayScreen(
                                        currentUserName = currentUser.displayName
                                            ?.takeIf { it.isNotBlank() } ?: displayName,
                                        currentUserEmail = currentUser.email.orEmpty(),
                                        enrolledBatchCount = enrollments.size,
                                        liveClassCount = liveSessions.count {
                                            LiveSessionStatus.fromRaw(it.status) == LiveSessionStatus.LIVE
                                        },
                                        teacherCount = teamMembers.count { StaffRole.fromRaw(it.role).canTeach },
                                        staffCount = teamMembers.count { StaffRole.fromRaw(it.role).hasStaffAccess },
                                        batchManagerCount = teamMembers.count { StaffRole.fromRaw(it.role).isBatchManager },
                                        studentDataViewerCount = dataViewerEmails.size,
                                        pendingRequestsCount = accessRequests.count {
                                            AccessRequestStatus.fromRaw(it.status) == AccessRequestStatus.PENDING
                                        },
                                        totalBatchesCount = allBatches.size,
                                        teamCount = teamMembers.size,
                                        batchGrantsCount = teacherBatchAccess.size,
                                        gatewayReady = gatewayConfigStatus.isReady,
                                        onSelectPortal = { portal ->
                                            adminSelectedPortal = portal
                                            selectedTab = MainTab.HOME
                                        },
                                        onSignOut = onSignOut
                                    )
                                }

                                AppPortal.TEACHER -> {
                                    val lockedEmail = when (resolvedAccess) {
                                        is ResolvedAppAccess.TeacherOnly -> resolvedAccess.grant.email
                                        is ResolvedAppAccess.TeacherAndStaff -> resolvedAccess.grant.email
                                        else -> null
                                    }
                                    TeacherPanelScreen(
                                        batches = allBatches,
                                        quizzes = allQuizzes,
                                        teamMembers = teamMembers,
                                        teacherBatchAccess = teacherBatchAccess,
                                        liveSessions = liveSessions,
                                        selectedTeacherId = selectedTeacherId,
                                        onSelectTeacher = { viewModel.selectActiveTeacher(it) },
                                        studyNotesState = studyNotesState,
                                        lockedTeacherEmail = lockedEmail,
                                        onStartLiveClass = { tId, batch, title, subj, note, formula, free, rec, vidUrl ->
                                            viewModel.startLiveClass(tId, batch, title, subj, note, formula, free, rec, vidUrl)
                                        },
                                        onOpenLiveStudio = { sessionId ->
                                            detailRoute = DetailRoute.LiveRoom(sessionId = sessionId, isTeacherHost = true)
                                        },
                                        onEndLiveClass = { sessionId, publish ->
                                            viewModel.endLiveClass(sessionId, publish)
                                        },
                                        onSetRecordedAvailability = { sessionId, makeAvailable ->
                                            viewModel.setRecordedLiveAvailability(sessionId, makeAvailable)
                                        },
                                        onPublishLecture = { tId, bId, t, s, inst, dur, free, sum, form, vidUrl ->
                                            viewModel.publishLecture(tId, bId, t, s, inst, dur, free, sum, form, vidUrl)
                                        },
                                         onPublishTest = { title, subj, goal, dur, pos, neg, diff, role, isUniv, bId, bTitle, qs ->
                                             viewModel.publishCustomTest(
                                                 title, subj, goal, dur, pos, neg, diff, role, isUniv, bId, bTitle, qs
                                             )
                                         },
                                         onDeleteTest = { quizId ->
                                             viewModel.deleteCustomTest(quizId)
                                         },
                                         onReplyToDoubt = { noteId, reply, teacher ->
                                             viewModel.replyToDoubt(noteId, reply, teacher)
                                         },
                                         liveClassNotes = allLiveClassNotes,
                                         onPublishLiveClassNote = { s, t, c, k ->
                                             viewModel.publishPostLiveNote(s, t, c, k)
                                         },
                                         onDeleteLiveClassNote = { noteId ->
                                             viewModel.deletePostLiveNote(noteId)
                                         },
                                         onUpdateLiveVideoUrl = { sessionId, videoUrl ->
                                             viewModel.updateLiveVideoUrl(sessionId, videoUrl)
                                         }
                                     )
                                 }

                                 AppPortal.STAFF -> {
                                     val scopedStaffBatchId = when (resolvedAccess) {
                                         is ResolvedAppAccess.StaffOnly -> resolvedAccess.grant.managedBatchId
                                         is ResolvedAppAccess.TeacherAndStaff -> resolvedAccess.grant.managedBatchId
                                         else -> ""
                                     }
                                     StaffPanelScreen(
                                         batches = allBatches,
                                         quizzes = allQuizzes,
                                         teamMembers = teamMembers,
                                         cloudRoleGrants = (cloudRoleGrantsState as? UiState.Success)?.data.orEmpty(),
                                         scopedBatchId = scopedStaffBatchId,
                                         enrollmentsState = enrollmentsState,
                                         studentDirectoryState = studentDirectoryState,
                                         accessPolicies = accessPolicies,
                                         accessRequests = accessRequests,
                                         onSetBatchAccessMode = { batchId, mode ->
                                             viewModel.setBatchAccessMode(batchId, mode)
                                         },
                                         onApproveRequest = { req -> viewModel.approveRequest(req) },
                                         onRejectRequest = { req -> viewModel.rejectRequest(req) },
                                         onGrantBatch = { batch -> viewModel.staffGrantBatch(batch) },
                                         onRevokeBatch = { batchId -> viewModel.staffRevokeBatch(batchId) },
                                         onLaunchCourse = { title, sub, goal, price, origPrice, subj, fac, facSub, photo, trending, tag, bmName, bmEmail, createNewBm, role ->
                                             viewModel.launchNewCourse(
                                                 title, sub, goal, price, origPrice, subj, fac, facSub, photo, trending, tag, bmName, bmEmail, createNewBm, role
                                             )
                                         },
                                         onToggleCourseTrending = { courseId, makeTrending, roleLabel ->
                                             viewModel.toggleCourseTrending(courseId, makeTrending, roleLabel)
                                         },
                                         onDeleteCourse = { courseId ->
                                             viewModel.deleteCustomCourse(courseId)
                                         },
                                         onPublishTest = { title, subj, goal, dur, pos, neg, diff, role, isUniv, bId, bTitle, qs ->
                                             viewModel.publishCustomTest(
                                                 title, subj, goal, dur, pos, neg, diff, role, isUniv, bId, bTitle, qs
                                             )
                                         },
                                         onDeleteTest = { quizId ->
                                             viewModel.deleteCustomTest(quizId)
                                         },
                                         supportTicketsState = supportTicketsState,
                                         onReplySupportTicket = { ticketId, replyText, roleLabel, status ->
                                             viewModel.replyToSupportTicket(ticketId, replyText, roleLabel, status)
                                         }
                                     )
                                 }

                                 AppPortal.BATCH_MANAGER -> {
                                     val lockedBmGrant = (resolvedAccess as? ResolvedAppAccess.BatchManagerOnly)?.grant
                                     val batchDeletedIds = remember(adminStudentDeletions) {
                                         adminStudentDeletions
                                             .filter { it.scope == "BATCH" && it.batchId.isNotBlank() && it.studentUid.isNotBlank() }
                                             .map { "${it.batchId}__${it.studentUid}" }
                                             .toSet()
                                     }
                                     BatchManagerPanelScreen(
                                         batches = allBatches,
                                         lockedBatchId = lockedBmGrant?.managedBatchId,
                                         lockedManagerGrant = lockedBmGrant,
                                         teamMembers = teamMembers,
                                         hiredGrants = batchManagerHiredGrants,
                                         batchTeamAssignments = batchTeamAssignments,
                                         sentNotifications = managerNotifications,
                                         accessPolicies = accessPolicies,
                                         accessRequests = accessRequests,
                                         batchScopedStudentsState = batchScopedStudentsState,
                                         isMasterAdminPreview = resolvedAccess is ResolvedAppAccess.Admin,
                                         onHireOrUpdateMember = { batchId, batchTitle, name, email, subj, role ->
                                             viewModel.batchManagerHireOrUpdateMember(batchId, batchTitle, name, email, subj, role)
                                         },
                                         onRemoveMember = { batchId, email, memberId ->
                                             viewModel.batchManagerRemoveMember(batchId, email, memberId)
                                         },
                                         onSendNotification = { batchId, batchTitle, title, msg, cat ->
                                             viewModel.sendBatchNotification(batchId, batchTitle, title, msg, cat)
                                         },
                                         onDeleteNotification = { notifId ->
                                             viewModel.deleteBatchNotification(notifId)
                                         },
                                         onSetBatchAccessMode = { batchId, mode ->
                                             viewModel.setBatchAccessMode(batchId, mode)
                                         },
                                         onApproveRequest = { req -> viewModel.approveRequest(req) },
                                         onRejectRequest = { req -> viewModel.rejectRequest(req) },
                                         batchRestrictions = managedRestrictions,
                                         batchDeletedStudentIds = batchDeletedIds,
                                         onBlockApprovedStudent = { bId, sUid, sName ->
                                             viewModel.batchManagerBlockApprovedStudent(bId, sUid, sName)
                                         },
                                         onUnblockStudent = { bId, sUid, sName ->
                                             viewModel.batchManagerUnblockStudent(bId, sUid, sName)
                                         },
                                         onDeleteStudentFromBatch = { bId, bTitle, sUid, sName, sEmail, reason ->
                                             viewModel.batchManagerDeleteStudentId(bId, bTitle, sUid, sName, sEmail, reason)
                                         }
                                     )
                                 }

                                 AppPortal.STUDENT_DATA -> {
                                     val lockedViewerGrant = (resolvedAccess as? ResolvedAppAccess.StudentDataOnly)?.grant
                                     StudentDataViewerScreen(
                                         batches = allBatches,
                                         lockedBatchId = lockedViewerGrant?.managedBatchId,
                                         lockedGrant = lockedViewerGrant,
                                         batchScopedStudentsState = batchScopedStudentsState,
                                         isMasterAdminPreview = resolvedAccess is ResolvedAppAccess.Admin
                                     )
                                 }

                                 AppPortal.ADMIN -> AdminPanelScreen(
                                     batches = allBatches,
                                     quizzes = allQuizzes,
                                     teamMembers = teamMembers,
                                     teacherBatchAccess = teacherBatchAccess,
                                     gatewayStatus = gatewayConfigStatus,
                                     gatewayConfigEntity = gatewayConfigEntity,
                                     paymentTransactions = paymentTransactions,
                                     studentDirectoryState = studentDirectoryState,
                                     helplineConfig = helplineConfig,
                                     supportTicketsState = supportTicketsState,
                                     coupons = cloudCoupons,
                                     cloudRoleGrants = (cloudRoleGrantsState as? UiState.Success)?.data.orEmpty(),
                                     onAddTeamMember = { name, handle, dept, role, managedBatchId, managedBatchTitle ->
                                         viewModel.addTeamMember(name, handle, dept, role, managedBatchId, managedBatchTitle)
                                     },
                                     onAuthorizeMemberEmail = { memberId, email ->
                                         viewModel.authorizeMemberEmail(memberId, email)
                                     },
                                     onUpdateMemberRole = { memberId, role ->
                                         viewModel.updateMemberRole(memberId, role)
                                     },
                                     onAssignBatchManagerToBatch = { memberId, batch ->
                                         viewModel.assignBatchManagerToBatch(memberId, batch)
                                     },
                                     onSetTeacherBatchAccess = { tId, batch, subj, grant ->
                                         viewModel.setTeacherBatchAccess(tId, batch, subj, grant)
                                     },
                                     onRemoveTeamMember = { memberId ->
                                         viewModel.removeTeamMember(memberId)
                                     },
                                     onSaveGatewayConfig = { keyId, backendUrl, secretNote ->
                                         viewModel.saveMasterAdminGatewayConfig(keyId, backendUrl, secretNote)
                                     },
                                     onResetGatewayConfig = {
                                         viewModel.resetMasterAdminGatewayConfig()
                                     },
                                     onPublishTest = { title, subj, goal, dur, pos, neg, diff, role, isUniv, bId, bTitle, qs ->
                                         viewModel.publishCustomTest(
                                             title, subj, goal, dur, pos, neg, diff, role, isUniv, bId, bTitle, qs
                                         )
                                     },
                                     onDeleteTest = { quizId ->
                                         viewModel.deleteCustomTest(quizId)
                                     },
                                     onLaunchCourse = { title, sub, goal, price, origPrice, subj, fac, facSub, photo, trending, tag, bmName, bmEmail, createNewBm, role ->
                                         viewModel.launchNewCourse(
                                             title, sub, goal, price, origPrice, subj, fac, facSub, photo, trending, tag, bmName, bmEmail, createNewBm, role
                                         )
                                     },
                                     onToggleCourseTrending = { courseId, makeTrending, roleLabel ->
                                         viewModel.toggleCourseTrending(courseId, makeTrending, roleLabel)
                                     },
                                     onDeleteCourse = { courseId ->
                                         viewModel.deleteCustomCourse(courseId)
                                     },
                                     onSaveHelplineConfig = { phone, hours, note ->
                                         viewModel.saveHelplineConfig(phone, hours, note)
                                     },
                                     onReplySupportTicket = { ticketId, replyText, roleLabel, status ->
                                         viewModel.replyToSupportTicket(ticketId, replyText, roleLabel, status)
                                     },
                                     onCreateCoupon = { code, type, value, batchId, batchTitle ->
                                         viewModel.createCoupon(code, type, value, batchId, batchTitle)
                                     },
                                     onToggleCouponActive = { coupon, active ->
                                         viewModel.toggleCouponActive(coupon, active)
                                     },
                                     onDeleteCoupon = { couponId ->
                                         viewModel.deleteCoupon(couponId)
                                     },
                                     studentRestrictions = managedRestrictions,
                                     onAuthorizeStudentRemoval = { bId, bTitle, student, roll, approve, note ->
                                         viewModel.adminAuthorizeStudentRemoval(bId, bTitle, student, roll, approve, note)
                                     },
                                     onBlockOrUnblockStudent = { bId, bTitle, sUid, sName, sEmail, roll, block, note ->
                                         viewModel.adminBlockOrUnblockStudent(bId, bTitle, sUid, sName, sEmail, roll, block, note)
                                     },
                                     onDeleteStudentId = { student, reason ->
                                         viewModel.adminDeleteStudentId(student, reason)
                                     },
                                     batchTeamAssignments = batchTeamAssignments,
                                     managerActivityLogs = managerActivityLogs,
                                     archivedBatches = archivedBatches,
                                     onRestoreArchivedBatch = { batchId ->
                                         viewModel.restoreArchivedBatch(batchId)
                                     },
                                     onRemoveStaffEverywhere = { email, memberId, batchId ->
                                         viewModel.adminRemoveStaffEverywhere(
                                             email = email,
                                             memberId = memberId,
                                             batchId = batchId
                                         )
                                     }
                                 )

                                 AppPortal.STUDENT -> {
                                     val handleQuizAttemptRequest: (Quiz) -> Unit = { quiz ->
                                         val allowed = quiz.isUniversal ||
                                             quiz.targetBatchId.isBlank() ||
                                             enrolledBatchIds.contains(quiz.targetBatchId)
                                         if (allowed) {
                                             detailRoute = DetailRoute.QuizRunner(quiz.id)
                                         } else {
                                             val targetBatch = allBatches.firstOrNull { it.id == quiz.targetBatchId }
                                             if (targetBatch != null) {
                                                 viewModel.toggleBatchEnrollment(targetBatch)
                                             } else {
                                                 viewModel.showEnrollmentAlert("Enroll in the required batch first to attempt this test.")
                                             }
                                         }
                                     }

                                     when (selectedTab) {
                                         MainTab.HOME -> HomeScreen(
                                             displayName = displayName,
                                             batches = allBatches,
                                             quizzes = allQuizzes,
                                             liveSessions = liveSessions,
                                             accessPolicies = accessPolicies,
                                             profileState = profileState,
                                             enrollmentsState = enrollmentsState,
                                             lectureProgressState = lectureProgressState,
                                             quizAttemptsState = quizAttemptsState,
                                             helplineConfig = helplineConfig,
                                             supportTicketsState = supportTicketsState,
                                             studentNotifications = enrolledNotifications,
                                             unreadNotificationCount = unreadNotificationCount,
                                             onSelectGoal = { viewModel.selectExamGoal(it) },
                                             onOpenBatch = { batch -> detailRoute = DetailRoute.BatchDetail(batch.id) },
                                             onToggleEnroll = { batch ->
                                                 if (!enrolledBatchIds.contains(batch.id)) {
                                                     requestPostNotificationPermissionIfNeeded()
                                                 }
                                                 viewModel.toggleBatchEnrollment(batch)
                                             },
                                             onOpenLecture = { lecture ->
                                                 if (enrolledBatchIds.contains(lecture.batchId)) {
                                                     detailRoute = DetailRoute.LecturePlayer(
                                                         lectureId = lecture.id,
                                                         returnBatchId = null
                                                     )
                                                 } else {
                                                     val targetBatch = allBatches.firstOrNull { it.id == lecture.batchId }
                                                     if (targetBatch != null) {
                                                         viewModel.toggleBatchEnrollment(targetBatch)
                                                     } else {
                                                         viewModel.showEnrollmentAlert("Enroll in this batch first to unlock its lectures.")
                                                     }
                                                 }
                                             },
                                             onJoinLiveSession = { session ->
                                                 if (blockedBatchIds.contains(session.batchId)) {
                                                     viewModel.showEnrollmentAlert(
                                                         "You are blocked from ${session.batchTitle} and cannot attend Live Classes until Master Admin or Batch Manager unblocks you."
                                                     )
                                                 } else if (enrolledBatchIds.contains(session.batchId)) {
                                                     detailRoute = DetailRoute.LiveRoom(
                                                         sessionId = session.id,
                                                         isTeacherHost = false
                                                     )
                                                 } else {
                                                     val targetBatch = allBatches.firstOrNull { it.id == session.batchId }
                                                     if (targetBatch != null) {
                                                         viewModel.toggleBatchEnrollment(targetBatch)
                                                     } else {
                                                         viewModel.showEnrollmentAlert("Enroll in ${session.batchTitle} to join its Live Class.")
                                                     }
                                                 }
                                             },
                                             onStartQuiz = handleQuizAttemptRequest,
                                             onExploreAllBatches = {
                                                 showMyBatchTab = false
                                                 myBatchRequestId += 1
                                                 selectedTab = MainTab.BATCHES
                                             },
                                             onOpenMyBatches = {
                                                 showMyBatchTab = true
                                                 myBatchRequestId += 1
                                                 selectedTab = MainTab.BATCHES
                                             },
                                             onOpenCustomerService = { showCustomerServiceSheet = true },
                                             onOpenNotifications = {
                                                 requestPostNotificationPermissionIfNeeded()
                                                 showNotificationsSheet = true
                                             },
                                             blockedBatchIds = blockedBatchIds
                                         )

                                         MainTab.BATCHES -> BatchesScreen(
                                             batches = allBatches,
                                             accessPolicies = accessPolicies,
                                             enrollmentsState = enrollmentsState,
                                             lectureProgressState = lectureProgressState,
                                             onOpenBatch = { batch -> detailRoute = DetailRoute.BatchDetail(batch.id) },
                                             onToggleEnroll = { batch ->
                                                 if (!enrolledBatchIds.contains(batch.id)) {
                                                     requestPostNotificationPermissionIfNeeded()
                                                 }
                                                 viewModel.toggleBatchEnrollment(batch)
                                             },
                                             initialMyBatchOnly = showMyBatchTab,
                                             myBatchRequestId = myBatchRequestId
                                         )

                                         MainTab.TESTS -> TestsScreen(
                                             quizzes = allQuizzes,
                                             enrolledBatchIds = enrolledBatchIds,
                                             quizAttemptsState = quizAttemptsState,
                                             onStartQuiz = handleQuizAttemptRequest,
                                             onEnrollBatchById = { batchId ->
                                                 val targetBatch = allBatches.firstOrNull { it.id == batchId }
                                                 if (targetBatch != null) {
                                                     viewModel.toggleBatchEnrollment(targetBatch)
                                                 } else {
                                                     selectedTab = MainTab.BATCHES
                                                 }
                                             }
                                         )

                                         MainTab.NOTES -> NotesScreen(
                                        studyNotesState = studyNotesState,
                                        onCreateNote = { t, c, s -> viewModel.addStudyNote(t, c, s) },
                                        onUpdateNote = { id, t, c, s, res -> viewModel.updateStudyNote(id, t, c, s, res) },
                                        onDeleteNote = { id -> viewModel.deleteStudyNote(id) }
                                    )

                                    MainTab.PROFILE -> ProfileScreen(
                                        accountEmail = currentUser.email.orEmpty(),
                                        batches = allBatches,
                                        profileState = profileState,
                                        enrollmentsState = enrollmentsState,
                                        lectureProgressState = lectureProgressState,
                                        quizAttemptsState = quizAttemptsState,
                                        studyNotesState = studyNotesState,
                                        paymentTransactions = myPaymentTransactions,
                                        gatewayConfigStatus = gatewayConfigStatus,
                                        onUpdateStudentDetails = { name, phone, address ->
                                            viewModel.updateStudentDetails(name, phone, address)
                                        },
                                        onSelectGoal = { viewModel.selectExamGoal(it) },
                                        onOpenLecture = { lecture ->
                                            if (enrolledBatchIds.contains(lecture.batchId)) {
                                                detailRoute = DetailRoute.LecturePlayer(
                                                    lectureId = lecture.id,
                                                    returnBatchId = null
                                                )
                                            } else {
                                                val targetBatch = allBatches.firstOrNull { it.id == lecture.batchId }
                                                if (targetBatch != null) {
                                                    viewModel.toggleBatchEnrollment(targetBatch)
                                                } else {
                                                    viewModel.showEnrollmentAlert("Enroll in this batch first to watch saved lectures.")
                                                }
                                            }
                                        },
                                        onSignOut = onSignOut,
                                        onDeleteAccount = if (
                                            resolvedAccess !is ResolvedAppAccess.Admin &&
                                            resolvedAccess !is ResolvedAppAccess.StaffOnly &&
                                            resolvedAccess !is ResolvedAppAccess.TeacherAndStaff &&
                                            resolvedAccess !is ResolvedAppAccess.BatchManagerOnly
                                        ) {
                                            { viewModel.deleteMyAccountAndData(onDeleted = onSignOut) }
                                        } else null,
                                        isDeletingAccount = isDeletingAccount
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

    if (enrollmentAlert != null) {
        AlertDialog(
            onDismissRequest = { viewModel.clearEnrollmentAlert() },
            title = { Text("Batch Access Notice") },
            text = { Text(enrollmentAlert ?: "") },
            confirmButton = {
                Button(onClick = { viewModel.clearEnrollmentAlert() }) {
                    Text("Got it")
                }
            }
        )
    }

    val activeCheckout = checkoutSession
    if (activeCheckout != null) {
        BatchCheckoutDialog(
            checkoutSession = activeCheckout,
            activeEnrollmentCount = enrollments.size,
            gatewayStatus = gatewayConfigStatus,
            isBusy = isPaymentBusy,
            errorMessage = checkoutErrorMessage,
            onApplyCoupon = { code -> viewModel.applyCheckoutCoupon(code) },
            onRemoveCoupon = { viewModel.removeCheckoutCoupon() },
            onConfirmPay = { viewModel.startRazorpayPayment() },
            onDismiss = { viewModel.dismissCheckout() }
        )
    }

    if (showCustomerServiceSheet) {
        val savedPhone = (profileState as? UiState.Success)?.data?.phoneNumber.orEmpty()
        StudentCustomerServiceSheet(
            helplineConfig = helplineConfig,
            savedPhone = savedPhone,
            ticketsState = supportTicketsState,
            onDismiss = { showCustomerServiceSheet = false },
            onSubmitTicket = { cat, subj, msg, phone ->
                viewModel.submitSupportTicket(cat, subj, msg, phone)
            },
            onSendFollowUp = { ticketId, followUpText ->
                viewModel.sendStudentSupportFollowUp(ticketId, followUpText)
            },
            onMarkResolved = { ticketId ->
                viewModel.markMySupportTicketResolved(ticketId)
            }
        )
    }

    if (showNotificationsSheet) {
        StudentNotificationsSheet(
            notifications = enrolledNotifications,
            readIds = readNotificationIds,
            hasSystemNotificationPermission = hasNotificationPermission,
            onRequestPermission = { requestPostNotificationPermissionIfNeeded() },
            onMarkRead = { notifId -> viewModel.markNotificationRead(notifId) },
            onMarkAllRead = {
                viewModel.markAllNotificationsRead(enrolledNotifications.map { it.id })
            },
            onDismiss = { showNotificationsSheet = false }
        )
    }
}

@Composable
private fun PortalWorkspaceTopBar(
    portal: AppPortal,
    accountEmail: String,
    canSwitchAllPortals: Boolean,
    dualRoleToggleLabel: String?,
    unreadNotificationCount: Int = 0,
    onOpenNotifications: (() -> Unit)? = null,
    onOpenSupportChat: (() -> Unit)?,
    onBackToGateway: () -> Unit,
    onToggleDualRole: () -> Unit,
    onSignOut: (() -> Unit)?
) {
    val accentColor = when (portal) {
        AppPortal.STUDENT -> IndigoPrimary
        AppPortal.TEACHER -> EmeraldSuccess
        AppPortal.STAFF -> AmberAccent
        AppPortal.BATCH_MANAGER -> IndigoPrimary
        AppPortal.STUDENT_DATA -> IndigoPrimary
        AppPortal.ADMIN -> CoralAlert
    }
    val portalIcon = when (portal) {
        AppPortal.STUDENT -> Icons.Filled.School
        AppPortal.TEACHER -> Icons.Filled.VideoCall
        AppPortal.STAFF -> Icons.Filled.Badge
        AppPortal.BATCH_MANAGER -> Icons.Filled.SupervisedUserCircle
        AppPortal.STUDENT_DATA -> Icons.Filled.Visibility
        AppPortal.ADMIN -> Icons.Filled.AdminPanelSettings
    }
    val workspaceTitle = when (portal) {
        AppPortal.STUDENT -> stringResource(R.string.app_name)
        AppPortal.TEACHER -> "Teacher App"
        AppPortal.STAFF -> "Staff App"
        AppPortal.BATCH_MANAGER -> "Batch Manager App"
        AppPortal.STUDENT_DATA -> "Student Data Viewer"
        AppPortal.ADMIN -> "Master Admin App"
    }

    Surface(
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 2.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.weight(1f)
            ) {
                if (portal == AppPortal.STUDENT) {
                    Surface(
                        color = Color.White,
                        shape = RoundedCornerShape(10.dp),
                        shadowElevation = 1.dp,
                        modifier = Modifier.size(38.dp)
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.kolistefre_icon_emblem),
                            contentDescription = "Kolistefre AI School Logo",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(3.dp)
                        )
                    }
                } else {
                    Surface(
                        color = accentColor.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Icon(
                            imageVector = portalIcon,
                            contentDescription = null,
                            tint = accentColor,
                            modifier = Modifier
                                .padding(8.dp)
                                .size(20.dp)
                        )
                    }
                }
                Column {
                    Text(
                        text = workspaceTitle,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = if (portal == AppPortal.STUDENT) {
                            "Student Learning App"
                        } else if (accountEmail.isNotBlank()) {
                            accountEmail
                        } else {
                            "${portal.label} Workspace"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = accentColor
                    )
                }
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (onOpenNotifications != null) {
                    IconButton(
                        onClick = onOpenNotifications,
                        modifier = Modifier.testTag("topbar_notifications_bell_btn")
                    ) {
                        BadgedBox(
                            badge = {
                                if (unreadNotificationCount > 0) {
                                    Badge {
                                        Text(
                                            text = if (unreadNotificationCount > 9) "9+" else "$unreadNotificationCount"
                                        )
                                    }
                                }
                            }
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Notifications,
                                contentDescription = "Batch Notifications",
                                tint = IndigoPrimary
                            )
                        }
                    }
                }
                if (onOpenSupportChat != null) {
                    OutlinedButton(
                        onClick = onOpenSupportChat,
                        shape = RoundedCornerShape(50),
                        modifier = Modifier.testTag("topbar_customer_support_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.SupportAgent,
                            contentDescription = "Customer Support Chat",
                            tint = IndigoPrimary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Support", style = MaterialTheme.typography.labelMedium)
                    }
                }
                if (canSwitchAllPortals) {
                    OutlinedButton(
                        onClick = onBackToGateway,
                        shape = RoundedCornerShape(50),
                        modifier = Modifier.testTag("switch_portal_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.SwapHoriz,
                            contentDescription = "Switch App",
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("All Apps", style = MaterialTheme.typography.labelMedium)
                    }
                } else if (dualRoleToggleLabel != null) {
                    OutlinedButton(
                        onClick = onToggleDualRole,
                        shape = RoundedCornerShape(50),
                        modifier = Modifier.testTag("toggle_dual_role_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.SwapHoriz,
                            contentDescription = "Switch Workspace",
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(dualRoleToggleLabel, style = MaterialTheme.typography.labelMedium)
                    }
                }

                if (onSignOut != null) {
                    IconButton(
                        onClick = onSignOut,
                        modifier = Modifier.testTag("workspace_sign_out_btn")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Logout,
                            contentDescription = "Sign Out",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun RoleVerificationLoadingScreen(
    email: String,
    onSignOut: () -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.background,
        modifier = Modifier.fillMaxSize()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Surface(
                color = Color.White,
                shape = RoundedCornerShape(22.dp),
                shadowElevation = 4.dp,
                modifier = Modifier.size(80.dp)
            ) {
                Image(
                    painter = painterResource(id = R.drawable.kolistefre_icon_emblem),
                    contentDescription = "Kolistefre AI School Logo",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(10.dp)
                )
            }
            Spacer(modifier = Modifier.height(20.dp))
            CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = "Verifying your Kolistefre AI School access…",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            )
            if (email.isNotBlank()) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = email,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(modifier = Modifier.height(20.dp))
            OutlinedButton(
                onClick = onSignOut,
                modifier = Modifier.testTag("role_loading_sign_out_btn")
            ) {
                Text("Sign Out")
            }
        }
    }
}

@Composable
private fun RoleVerificationErrorScreen(
    message: String,
    onRetry: () -> Unit,
    onContinueAsStudent: () -> Unit,
    onSignOut: () -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.background,
        modifier = Modifier.fillMaxSize()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = "Unable to verify staff/teacher role",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(20.dp))
            Button(
                onClick = onRetry,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("retry_role_verification_btn")
            ) {
                Text("Retry Verification")
            }
            Spacer(modifier = Modifier.height(10.dp))
            OutlinedButton(
                onClick = onContinueAsStudent,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("continue_student_fallback_btn")
            ) {
                Text("Open Student App")
            }
            Spacer(modifier = Modifier.height(10.dp))
            OutlinedButton(
                onClick = onSignOut,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("role_error_sign_out_btn")
            ) {
                Text("Sign Out")
            }
        }
    }
}

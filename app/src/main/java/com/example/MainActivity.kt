package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.CheckBox
import androidx.compose.material.icons.outlined.DateRange
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Storefront
import androidx.compose.material.icons.outlined.Widgets
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.windowsizeclass.ExperimentalMaterial3WindowSizeClassApi
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.material3.windowsizeclass.calculateWindowSizeClass
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.data.branches
import com.example.data.formatDateKey
import com.example.data.formatDateLabel
import com.example.data.getBranchLabel
import com.example.ui.ChecklistViewModel
import com.example.ui.components.WidgetsHubDialog
import com.example.ui.screens.ChecklistScreen
import com.example.ui.screens.ClosingScreen
import com.example.ui.screens.HistoryScreen
import com.example.ui.screens.PeriodicScreen
import com.example.ui.theme.FirozaChecklistTheme
import com.example.ui.theme.IbmPlexMonoFontFamily
import com.example.ui.theme.LocalFirozaColors
import kotlinx.serialization.Serializable
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

@Serializable
object ChecklistRoute

@Serializable
object ClosingRoute

@Serializable
object PeriodicRoute

@Serializable
object HistoryRoute

private data class NavDestinationItem(
    val route: Any,
    val labelRes: Int,
    val icon: ImageVector,
    val testTag: String,
)

private val NAV_ITEMS = listOf(
    NavDestinationItem(ChecklistRoute, R.string.nav_checklist, Icons.Outlined.CheckBox, "nav_checklist"),
    NavDestinationItem(ClosingRoute, R.string.nav_closing, Icons.AutoMirrored.Outlined.ReceiptLong, "nav_closing"),
    NavDestinationItem(PeriodicRoute, R.string.nav_periodic, Icons.Outlined.DateRange, "nav_periodic"),
    NavDestinationItem(HistoryRoute, R.string.nav_history, Icons.Outlined.History, "nav_history"),
)

class MainActivity : ComponentActivity() {
    @OptIn(ExperimentalMaterial3WindowSizeClassApi::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            FirozaChecklistTheme {
                val windowSizeClass = calculateWindowSizeClass(this)
                FirozaChecklistApp(widthSizeClass = windowSizeClass.widthSizeClass)
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun FirozaChecklistApp(
    widthSizeClass: WindowWidthSizeClass,
    viewModel: ChecklistViewModel = viewModel(),
) {
    val colors = LocalFirozaColors.current
    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = navBackStackEntry?.destination

    val selectedDate by viewModel.selectedDate.collectAsStateWithLifecycle()
    val selectedBranch by viewModel.selectedBranch.collectAsStateWithLifecycle()
    val selectedRole by viewModel.selectedRole.collectAsStateWithLifecycle()
    val snapshot by viewModel.snapshot.collectAsStateWithLifecycle()
    val toastMessage by viewModel.toastMessage.collectAsStateWithLifecycle()

    var datePickerOpen by remember { mutableStateOf(false) }
    var branchPickerOpen by remember { mutableStateOf(false) }
    var widgetsHubOpen by remember { mutableStateOf(false) }

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(toastMessage) {
        val msg = toastMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        viewModel.clearToast()
    }

    val dateKey = remember(selectedDate) { formatDateKey(selectedDate) }
    val dateLabel = remember(selectedDate) { formatDateLabel(selectedDate) }
    val isToday = selectedDate == LocalDate.now()
    val useRail = widthSizeClass != WindowWidthSizeClass.Compact

    fun navigateToTab(route: Any) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    val sharedHeader: @Composable () -> Unit = {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 8.dp, bottom = 4.dp),
        ) {
            Text(
                text = stringResource(R.string.app_header_title),
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onBackground,
            )
            Text(
                text = stringResource(R.string.app_header_subtitle),
                style = MaterialTheme.typography.bodyMedium,
                color = colors.mutedText,
                modifier = Modifier.padding(top = 2.dp),
            )

            FlowRow(
                modifier = Modifier.padding(top = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedButton(
                    onClick = { datePickerOpen = true },
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    modifier = Modifier
                        .heightIn(min = 40.dp)
                        .testTag("date_picker_button"),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.CalendarMonth,
                        contentDescription = null,
                        tint = colors.tealPrimary,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = dateLabel,
                        fontFamily = IbmPlexMonoFontFamily,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }

                if (!isToday) {
                    OutlinedButton(
                        onClick = { viewModel.goToday() },
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        modifier = Modifier
                            .heightIn(min = 40.dp)
                            .testTag("go_today_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Refresh,
                            contentDescription = null,
                            tint = colors.tealPrimary,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.action_today),
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }

                OutlinedButton(
                    onClick = { branchPickerOpen = true },
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    modifier = Modifier
                        .heightIn(min = 40.dp)
                        .testTag("branch_picker_button"),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Storefront,
                        contentDescription = null,
                        tint = colors.tealPrimary,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = getBranchLabel(selectedBranch),
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }

                OutlinedButton(
                    onClick = { widgetsHubOpen = true },
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("widgets_hub_button"),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Widgets,
                        contentDescription = null,
                        tint = colors.tealPrimary,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.action_widgets),
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        bottomBar = {
            if (!useRail) {
                NavigationBar(
                    containerColor = colors.cardSurface,
                    tonalElevation = 0.dp,
                ) {
                    NAV_ITEMS.forEach { item ->
                        val selected = when (item.route) {
                            is ChecklistRoute -> currentDestination?.hasRoute<ChecklistRoute>() == true
                            is ClosingRoute -> currentDestination?.hasRoute<ClosingRoute>() == true
                            is PeriodicRoute -> currentDestination?.hasRoute<PeriodicRoute>() == true
                            is HistoryRoute -> currentDestination?.hasRoute<HistoryRoute>() == true
                            else -> false
                        }
                        NavigationBarItem(
                            selected = selected,
                            onClick = { navigateToTab(item.route) },
                            icon = {
                                Icon(
                                    imageVector = item.icon,
                                    contentDescription = stringResource(item.labelRes),
                                )
                            },
                            label = {
                                Text(
                                    text = stringResource(item.labelRes),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = colors.tealPrimary,
                                selectedTextColor = colors.tealPrimary,
                                indicatorColor = colors.tealContainer,
                                unselectedIconColor = colors.mutedText,
                                unselectedTextColor = colors.mutedText,
                            ),
                            modifier = Modifier.testTag(item.testTag),
                        )
                    }
                }
            }
        },
    ) { innerPadding ->
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            if (useRail) {
                NavigationRail(
                    containerColor = colors.cardSurface,
                    modifier = Modifier.fillMaxHeight(),
                ) {
                    Spacer(modifier = Modifier.padding(top = 8.dp))
                    NAV_ITEMS.forEach { item ->
                        val selected = when (item.route) {
                            is ChecklistRoute -> currentDestination?.hasRoute<ChecklistRoute>() == true
                            is ClosingRoute -> currentDestination?.hasRoute<ClosingRoute>() == true
                            is PeriodicRoute -> currentDestination?.hasRoute<PeriodicRoute>() == true
                            is HistoryRoute -> currentDestination?.hasRoute<HistoryRoute>() == true
                            else -> false
                        }
                        NavigationRailItem(
                            selected = selected,
                            onClick = { navigateToTab(item.route) },
                            icon = {
                                Icon(
                                    imageVector = item.icon,
                                    contentDescription = stringResource(item.labelRes),
                                )
                            },
                            label = {
                                Text(
                                    text = stringResource(item.labelRes),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            },
                            colors = NavigationRailItemDefaults.colors(
                                selectedIconColor = colors.tealPrimary,
                                selectedTextColor = colors.tealPrimary,
                                indicatorColor = colors.tealContainer,
                                unselectedIconColor = colors.mutedText,
                                unselectedTextColor = colors.mutedText,
                            ),
                            modifier = Modifier.testTag(item.testTag),
                        )
                    }
                }
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
                contentAlignment = Alignment.TopCenter,
            ) {
                NavHost(
                    navController = navController,
                    startDestination = ChecklistRoute,
                    enterTransition = { fadeIn(animationSpec = tween(140)) },
                    exitTransition = { fadeOut(animationSpec = tween(100)) },
                    popEnterTransition = { fadeIn(animationSpec = tween(140)) },
                    popExitTransition = { fadeOut(animationSpec = tween(100)) },
                    modifier = Modifier
                        .widthIn(max = 900.dp)
                        .fillMaxSize(),
                ) {
                    composable<ChecklistRoute> {
                        ChecklistScreen(
                            dateKey = dateKey,
                            dateLabel = dateLabel,
                            branch = selectedBranch,
                            role = selectedRole,
                            snapshot = snapshot,
                            repository = viewModel.repository,
                            headerContent = sharedHeader,
                            onRoleChanged = { viewModel.selectRole(it) },
                            onToast = { viewModel.showToast(it) },
                        )
                    }
                    composable<ClosingRoute> {
                        ClosingScreen(
                            dateKey = dateKey,
                            dateLabel = dateLabel,
                            branch = selectedBranch,
                            snapshot = snapshot,
                            repository = viewModel.repository,
                            headerContent = sharedHeader,
                            onToast = { viewModel.showToast(it) },
                        )
                    }
                    composable<PeriodicRoute> {
                        PeriodicScreen(
                            date = selectedDate,
                            dateKey = dateKey,
                            dateLabel = dateLabel,
                            branch = selectedBranch,
                            snapshot = snapshot,
                            repository = viewModel.repository,
                            headerContent = sharedHeader,
                            onSetRemindersEnabled = { viewModel.setRemindersEnabled(it) },
                            onToast = { viewModel.showToast(it) },
                        )
                    }
                    composable<HistoryRoute> {
                        HistoryScreen(
                            anchorDate = selectedDate,
                            dateLabel = dateLabel,
                            branch = selectedBranch,
                            snapshot = snapshot,
                            repository = viewModel.repository,
                            headerContent = sharedHeader,
                            onOpenBranch = { targetBranch ->
                                viewModel.openBranchToday(targetBranch)
                                navigateToTab(ChecklistRoute)
                            },
                            onToast = { viewModel.showToast(it) },
                        )
                    }
                }
            }
        }
    }

    // Native Material 3 Date Picker Dialog
    if (datePickerOpen) {
        val initialMillis = remember(selectedDate) {
            selectedDate.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        }
        val datePickerState = rememberDatePickerState(
            initialSelectedDateMillis = initialMillis,
            yearRange = 2024..2035,
            selectableDates = object : SelectableDates {
                override fun isSelectableYear(year: Int): Boolean = year in 2024..2035
            },
        )
        DatePickerDialog(
            onDismissRequest = { datePickerOpen = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        val millis = datePickerState.selectedDateMillis
                        if (millis != null) {
                            val picked = Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate()
                            viewModel.selectDate(picked)
                        }
                        datePickerOpen = false
                    },
                    modifier = Modifier.testTag("confirm_date_picker"),
                ) {
                    Text(stringResource(R.string.action_ok))
                }
            },
            dismissButton = {
                TextButton(onClick = { datePickerOpen = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
        ) {
            DatePicker(state = datePickerState)
        }
    }

    // Branch Picker Dialog
    if (branchPickerOpen) {
        AlertDialog(
            onDismissRequest = { branchPickerOpen = false },
            title = { Text(stringResource(R.string.pick_branch_title)) },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    branches.forEach { b ->
                        val isSelected = b.id == selectedBranch.id
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (isSelected) colors.tealContainer else Color.Transparent)
                                .clickable {
                                    viewModel.selectBranch(b)
                                    branchPickerOpen = false
                                }
                                .padding(horizontal = 12.dp, vertical = 12.dp)
                                .testTag("branch_option_${b.id}"),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = getBranchLabel(b),
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                color = if (isSelected) colors.tealPrimary else MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { branchPickerOpen = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
        )
    }

    if (widgetsHubOpen) {
        WidgetsHubDialog(
            branchId = selectedBranch.id,
            roleId = selectedRole.id,
            onDismiss = { widgetsHubOpen = false },
            onNavigateChecklist = { navigateToTab(ChecklistRoute) },
            onNavigatePeriodic = { navigateToTab(PeriodicRoute) },
            onFeedback = { msg -> viewModel.showToast(msg) },
        )
    }
}

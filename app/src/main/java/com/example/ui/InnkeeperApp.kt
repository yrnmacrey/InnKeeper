package com.example.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.AccountBalance
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.PointOfSale
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.data.StaffRole
import com.example.ui.auth.signOutUser
import com.example.ui.components.InnkeeperStatusBadge
import com.example.ui.components.InnkeeperWordmark
import com.example.ui.components.StatusTone
import com.example.ui.screens.AiAssistantScreen
import com.example.ui.screens.BluetoothPrintersScreen
import com.example.ui.screens.ClosingAndFinanceScreen
import com.example.ui.screens.CommandDashboardScreen
import com.example.ui.screens.HubMenuScreen
import com.example.ui.screens.InventoryAndProcurementScreen
import com.example.ui.screens.OwnerManagerChatScreen
import com.example.ui.screens.PosAndOrdersScreen
import com.example.ui.screens.ROUTE_AI
import com.example.ui.screens.ROUTE_CHAT
import com.example.ui.screens.ROUTE_DASHBOARD
import com.example.ui.screens.ROUTE_FINANCE
import com.example.ui.screens.ROUTE_HUB
import com.example.ui.screens.ROUTE_POS
import com.example.ui.screens.ROUTE_PRINTERS
import com.example.ui.screens.ROUTE_ROOMS
import com.example.ui.screens.ROUTE_STAFF
import com.example.ui.screens.ROUTE_STOCK
import com.example.ui.screens.RoomsAndHousekeepingScreen
import com.example.ui.screens.StaffAndRolesScreen
import com.example.ui.theme.AppearanceMode
import com.example.viewmodel.InnkeeperViewModel

private data class NavDest(
    val route: String,
    val label: String,
    val icon: ImageVector
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InnkeeperApp(
    viewModel: InnkeeperViewModel,
    appearanceMode: AppearanceMode,
    userEmail: String
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }

    val businessesState by viewModel.businessesState.collectAsStateWithLifecycle()
    val activeBusiness by viewModel.activeBusiness.collectAsStateWithLifecycle()
    val branches by viewModel.branches.collectAsStateWithLifecycle()
    val staffList by viewModel.staffList.collectAsStateWithLifecycle()
    val invites by viewModel.invites.collectAsStateWithLifecycle()
    val menuItems by viewModel.menuItems.collectAsStateWithLifecycle()
    val orders by viewModel.orders.collectAsStateWithLifecycle()
    val payments by viewModel.payments.collectAsStateWithLifecycle()
    val inventoryItems by viewModel.inventoryItems.collectAsStateWithLifecycle()
    val stockMovements by viewModel.stockMovements.collectAsStateWithLifecycle()
    val suppliers by viewModel.suppliers.collectAsStateWithLifecycle()
    val purchaseRequests by viewModel.purchaseRequests.collectAsStateWithLifecycle()
    val expenses by viewModel.expenses.collectAsStateWithLifecycle()
    val dailyCloses by viewModel.dailyCloses.collectAsStateWithLifecycle()
    val rooms by viewModel.rooms.collectAsStateWithLifecycle()
    val shifts by viewModel.shifts.collectAsStateWithLifecycle()
    val messages by viewModel.messages.collectAsStateWithLifecycle()
    val auditEvents by viewModel.auditEvents.collectAsStateWithLifecycle()
    val offlineQueue by viewModel.offlineQueue.collectAsStateWithLifecycle()

    val activeRole by viewModel.activeRole.collectAsStateWithLifecycle()
    val availableRoles by viewModel.availableRolesForCurrentUser.collectAsStateWithLifecycle()
    val summary by viewModel.financialSummary.collectAsStateWithLifecycle()
    val alerts by viewModel.operationalAlerts.collectAsStateWithLifecycle()
    val offlineMode by viewModel.offlineMode.collectAsStateWithLifecycle()
    val printerRouting by viewModel.printerRouting.collectAsStateWithLifecycle()
    val pairedPrinters by viewModel.pairedPrinters.collectAsStateWithLifecycle()
    val printerStatusText by viewModel.printerStatusText.collectAsStateWithLifecycle()
    val aiState by viewModel.aiState.collectAsStateWithLifecycle()
    val aiHistory by viewModel.aiHistory.collectAsStateWithLifecycle()
    val bannerMessage by viewModel.bannerMessage.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()

    LaunchedEffect(bannerMessage) {
        val msg = bannerMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        viewModel.clearBanner()
    }

    val topLevelDests = remember(activeRole) {
        buildList {
            if (activeRole.canViewCommandDashboard || activeRole.canViewFinance) {
                add(NavDest(ROUTE_DASHBOARD, "Command", Icons.Outlined.Dashboard))
            }
            if (activeRole.canTakeOrders || activeRole.canPrepKitchen || activeRole.canPrepBar || activeRole.canSettlePayments) {
                add(NavDest(ROUTE_POS, "POS", Icons.Outlined.PointOfSale))
            }
            if (activeRole.canManageInventory || activeRole.canRequestPurchase || activeRole.canApprovePurchase) {
                add(NavDest(ROUTE_STOCK, "Stock", Icons.Outlined.Inventory2))
            }
            if (activeRole.canViewFinance || activeRole.canCloseDay || activeRole.isOwnerLevel) {
                add(NavDest(ROUTE_FINANCE, "Finance", Icons.Outlined.AccountBalance))
            }
            add(NavDest(ROUTE_HUB, "Hub", Icons.Outlined.Apps))
        }
    }

    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route ?: ROUTE_DASHBOARD
    val isSecondaryRoute = currentRoute in setOf(ROUTE_ROOMS, ROUTE_STAFF, ROUTE_CHAT, ROUTE_PRINTERS, ROUTE_AI)

    LaunchedEffect(activeRole, currentRoute) {
        val allowedTopRoutes = topLevelDests.map { it.route }.toSet()
        if (!isSecondaryRoute && currentRoute !in allowedTopRoutes) {
            val target = topLevelDests.firstOrNull()?.route ?: ROUTE_HUB
            navController.navigate(target) {
                popUpTo(navController.graph.findStartDestination().id) { inclusive = true }
                launchSingleTop = true
            }
        }
    }

    fun navigateTop(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    var roleMenuExpanded by remember { mutableStateOf(false) }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            topBar = {
                Column {
                    TopAppBar(
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = MaterialTheme.colorScheme.surface
                        ),
                        navigationIcon = {
                            if (isSecondaryRoute) {
                                IconButton(
                                    onClick = { navController.popBackStack() },
                                    modifier = Modifier.testTag("top_bar_back_button")
                                ) {
                                    Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back")
                                }
                            }
                        },
                        title = {
                            Column {
                                InnkeeperWordmark(fontSize = 20.sp)
                                if (activeBusiness != null) {
                                    Text(
                                        text = "${activeBusiness?.name} • Day ${activeBusiness?.operatingDay}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        },
                        actions = {
                            if (offlineQueue.any { it.syncStatus == "PENDING" }) {
                                InnkeeperStatusBadge(
                                    label = "${offlineQueue.count { it.syncStatus == "PENDING" }} Offline",
                                    tone = StatusTone.WARNING,
                                    modifier = Modifier.padding(end = 6.dp)
                                )
                            }
                            Box {
                                Surface(
                                    onClick = { roleMenuExpanded = true },
                                    shape = MaterialTheme.shapes.small,
                                    color = MaterialTheme.colorScheme.primaryContainer,
                                    modifier = Modifier.padding(end = 8.dp).testTag("active_role_switcher_chip")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            Icons.Outlined.SwapHoriz,
                                            contentDescription = "Switch Active Role",
                                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(Modifier.width(4.dp))
                                        Text(
                                            text = activeRole.name.replace('_', ' ').take(10),
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                                            maxLines = 1
                                        )
                                    }
                                }
                                DropdownMenu(
                                    expanded = roleMenuExpanded,
                                    onDismissRequest = { roleMenuExpanded = false }
                                ) {
                                    availableRoles.forEach { role ->
                                        DropdownMenuItem(
                                            text = {
                                                Text(
                                                    text = if (role == activeRole) "${role.displayName} (Active)" else role.displayName
                                                )
                                            },
                                            onClick = {
                                                roleMenuExpanded = false
                                                viewModel.switchActiveRole(role)
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    )
                    if (isBusy) {
                        LinearProgressIndicator(modifier = Modifier.widthIn(max = 2000.dp))
                    }
                }
            },
            bottomBar = {
                if (!useRail && !isSecondaryRoute) {
                    NavigationBar {
                        topLevelDests.forEach { dest ->
                            NavigationBarItem(
                                selected = currentRoute == dest.route,
                                onClick = { navigateTop(dest.route) },
                                icon = { Icon(dest.icon, contentDescription = dest.label) },
                                label = { Text(dest.label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                modifier = Modifier.testTag("nav_${dest.route}")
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
                if (useRail) {
                    NavigationRail(modifier = Modifier.fillMaxHeight()) {
                        topLevelDests.forEach { dest ->
                            NavigationRailItem(
                                selected = currentRoute == dest.route,
                                onClick = { navigateTop(dest.route) },
                                icon = { Icon(dest.icon, contentDescription = dest.label) },
                                label = { Text(dest.label, maxLines = 1) },
                                modifier = Modifier.testTag("rail_${dest.route}")
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.TopCenter
                ) {
                    NavHost(
                        navController = navController,
                        startDestination = ROUTE_DASHBOARD,
                        modifier = Modifier
                            .fillMaxSize()
                            .widthIn(max = 900.dp)
                    ) {
                        composable(ROUTE_DASHBOARD) {
                            CommandDashboardScreen(
                                businessesState = businessesState,
                                activeBusiness = activeBusiness,
                                activeRole = activeRole,
                                summary = summary,
                                orders = orders,
                                purchaseRequests = purchaseRequests,
                                alerts = alerts,
                                currentUserId = viewModel.currentUserId,
                                isBusy = isBusy,
                                onSelectBusiness = viewModel::selectBusiness,
                                onLoadStarterProperty = viewModel::initializeStarterProperty,
                                onCreateBusiness = viewModel::createBusiness,
                                onDecidePurchase = viewModel::decidePurchase,
                                onNavigateToPos = { navigateTop(ROUTE_POS) },
                                onNavigateToAi = { navController.navigate(ROUTE_AI) },
                                onNavigateToClosing = { navigateTop(ROUTE_FINANCE) }
                            )
                        }

                        composable(ROUTE_POS) {
                            PosAndOrdersScreen(
                                business = activeBusiness,
                                activeRole = activeRole,
                                menuItems = menuItems,
                                inventoryItems = inventoryItems,
                                orders = orders,
                                payments = payments,
                                rooms = rooms,
                                offlineMode = offlineMode,
                                offlineQueue = offlineQueue,
                                printerManager = viewModel.printerManager,
                                printerRouting = printerRouting,
                                onToggleOfflineMode = viewModel::setOfflineMode,
                                onSyncOfflineQueue = viewModel::syncOfflineQueue,
                                onClearSyncedOfflineQueue = viewModel::clearSyncedOfflineQueue,
                                onCreateMenuItem = viewModel::createMenuItem,
                                onSubmitOrder = viewModel::submitPosOrder,
                                onUpdatePrepStatus = viewModel::updatePrepStatus,
                                onRecordPayment = viewModel::recordPayment,
                                onReverseOrder = viewModel::reverseOrder,
                                onReprintReceipt = viewModel::reprintOrderReceipt,
                                onPrintToStation = viewModel::printFormattedTicketToStation
                            )
                        }

                        composable(ROUTE_STOCK) {
                            InventoryAndProcurementScreen(
                                business = activeBusiness,
                                activeRole = activeRole,
                                inventoryItems = inventoryItems,
                                stockMovements = stockMovements,
                                suppliers = suppliers,
                                purchaseRequests = purchaseRequests,
                                currentUserId = viewModel.currentUserId,
                                onAddInventoryItem = viewModel::addInventoryItem,
                                onAdjustInventory = viewModel::adjustInventory,
                                onRequestPurchase = viewModel::requestPurchase,
                                onDecidePurchase = viewModel::decidePurchase,
                                onReceivePurchase = viewModel::receivePurchase,
                                onAddSupplier = viewModel::addSupplier
                            )
                        }

                        composable(ROUTE_FINANCE) {
                            ClosingAndFinanceScreen(
                                business = activeBusiness,
                                activeRole = activeRole,
                                summary = summary,
                                orders = orders,
                                payments = payments,
                                expenses = expenses,
                                dailyCloses = dailyCloses,
                                auditEvents = auditEvents,
                                onExecuteDailyClose = viewModel::executeDailyClose,
                                onLogPostCloseAdjustment = viewModel::logPostCloseAdjustment,
                                onRecordExpense = viewModel::recordExpense
                            )
                        }

                        composable(ROUTE_HUB) {
                            HubMenuScreen(
                                business = activeBusiness,
                                branches = branches,
                                activeRole = activeRole,
                                appearanceMode = appearanceMode,
                                offlineMode = offlineMode,
                                userEmail = userEmail,
                                onSelectAppearance = viewModel::updateAppearanceMode,
                                onToggleOfflineMode = viewModel::setOfflineMode,
                                onNavigate = { route -> navController.navigate(route) },
                                onSignOut = {
                                    signOutUser(credentialManager, scope)
                                }
                            )
                        }

                        composable(ROUTE_ROOMS) {
                            RoomsAndHousekeepingScreen(
                                business = activeBusiness,
                                activeRole = activeRole,
                                rooms = rooms,
                                onSaveRoom = viewModel::saveRoom
                            )
                        }

                        composable(ROUTE_STAFF) {
                            StaffAndRolesScreen(
                                business = activeBusiness,
                                activeRole = activeRole,
                                availableRoles = availableRoles,
                                staffList = staffList,
                                shifts = shifts,
                                invites = invites,
                                onSwitchRole = viewModel::switchActiveRole,
                                onAddStaff = viewModel::addStaff,
                                onToggleClock = viewModel::toggleClock,
                                onCreateInvite = viewModel::createInvite,
                                onRevokeInvite = viewModel::revokeInvite,
                                onRedeemInvite = viewModel::redeemInviteToken
                            )
                        }

                        composable(ROUTE_CHAT) {
                            OwnerManagerChatScreen(
                                business = activeBusiness,
                                activeRole = activeRole,
                                messages = messages,
                                lowStockItems = inventoryItems.filter { it.isLowStock },
                                recentOrders = orders,
                                onSendMessage = viewModel::sendChat,
                                onResolveApproval = viewModel::resolveChatApproval
                            )
                        }

                        composable(ROUTE_PRINTERS) {
                            BluetoothPrintersScreen(
                                printerManager = viewModel.printerManager,
                                routing = printerRouting,
                                pairedPrinters = pairedPrinters,
                                statusText = printerStatusText,
                                onRefreshPaired = viewModel::refreshPairedPrinters,
                                onAssignPrinter = viewModel::assignPrinter,
                                onSetPaperWidth = viewModel::setPaperWidth,
                                onTestPrint = viewModel::testPrintStation
                            )
                        }

                        composable(ROUTE_AI) {
                            AiAssistantScreen(
                                business = activeBusiness,
                                activeRole = activeRole,
                                aiState = aiState,
                                history = aiHistory,
                                onAskQuestion = viewModel::askAiAssistant
                            )
                        }
                    }
                }
            }
        }
    }
}

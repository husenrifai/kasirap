package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.PointOfSale
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.PointOfSale
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.AppTab
import com.example.ui.PosViewModel
import com.example.ui.components.ReceiptPreviewDialog
import com.example.ui.screens.CashierScreen
import com.example.ui.screens.LogsScreen
import com.example.ui.screens.ProductsScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.SetupScreen
import com.example.ui.theme.NoorSembakoTheme

class MainActivity : ComponentActivity() {
    private val viewModel: PosViewModel by viewModels {
        PosViewModel.factory((application as NoorSembakoApp).container)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            NoorSembakoTheme {
                NoorSembakoRoot(viewModel = viewModel)
            }
        }
    }
}

private data class NavDestination(
    val tab: AppTab,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String,
)

private val NAV_ITEMS = listOf(
    NavDestination(
        tab = AppTab.CASHIER,
        labelRes = R.string.nav_pos,
        selectedIcon = Icons.Filled.PointOfSale,
        unselectedIcon = Icons.Outlined.PointOfSale,
        testTag = "nav_cashier",
    ),
    NavDestination(
        tab = AppTab.PRODUCTS,
        labelRes = R.string.nav_products,
        selectedIcon = Icons.Filled.Inventory2,
        unselectedIcon = Icons.Outlined.Inventory2,
        testTag = "nav_products",
    ),
    NavDestination(
        tab = AppTab.LOGS,
        labelRes = R.string.nav_logs,
        selectedIcon = Icons.Filled.ReceiptLong,
        unselectedIcon = Icons.Outlined.ReceiptLong,
        testTag = "nav_logs",
    ),
    NavDestination(
        tab = AppTab.SETTINGS,
        labelRes = R.string.nav_settings,
        selectedIcon = Icons.Filled.Settings,
        unselectedIcon = Icons.Outlined.Settings,
        testTag = "nav_settings",
    ),
)

@Composable
private fun NoorSembakoRoot(viewModel: PosViewModel) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    var currentTab by rememberSaveable { mutableStateOf(AppTab.CASHIER) }

    LaunchedEffect(Unit) {
        viewModel.snackbarEvents.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    if (!uiState.prefsLoaded) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.background,
        ) {
            Box(contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        }
        return
    }

    if (!uiState.settings.isDeviceSetupComplete) {
        SetupScreen(
            isValidUrl = viewModel::isValidAppsScriptUrl,
            onConfirmSetup = { id, storeName, url ->
                viewModel.completeInitialSetup(id, storeName, url)
            },
        )
        return
    }

    if (currentTab != AppTab.CASHIER) {
        BackHandler { currentTab = AppTab.CASHIER }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            bottomBar = {
                if (!useRail) {
                    NavigationBar {
                        NAV_ITEMS.forEach { dest ->
                            val selected = currentTab == dest.tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = { currentTab = dest.tab },
                                icon = {
                                    NavTabIcon(
                                        dest = dest,
                                        selected = selected,
                                        pendingCount = uiState.pendingCount,
                                    )
                                },
                                label = { Text(stringResource(dest.labelRes)) },
                                modifier = Modifier.testTag(dest.testTag),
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
                    NavigationRail {
                        NAV_ITEMS.forEach { dest ->
                            val selected = currentTab == dest.tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { currentTab = dest.tab },
                                icon = {
                                    NavTabIcon(
                                        dest = dest,
                                        selected = selected,
                                        pendingCount = uiState.pendingCount,
                                    )
                                },
                                label = { Text(stringResource(dest.labelRes)) },
                                modifier = Modifier.testTag(dest.testTag),
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                    when (currentTab) {
                        AppTab.CASHIER -> CashierScreen(
                            uiState = uiState,
                            onBarcodeDetected = viewModel::onBarcodeDetected,
                            onAddProduct = viewModel::addProductToCart,
                            onAddManualItem = viewModel::addManualItemToCart,
                            onIncrementItem = viewModel::incrementCartItem,
                            onDecrementItem = viewModel::decrementCartItem,
                            onRemoveItem = viewModel::removeCartItem,
                            onClearCart = viewModel::clearCart,
                            onSyncClick = viewModel::syncFromSheets,
                            onCheckoutConfirm = viewModel::checkoutAndPrint,
                            onOpenSettings = { currentTab = AppTab.SETTINGS },
                        )

                        AppTab.PRODUCTS -> ProductsScreen(
                            uiState = uiState,
                            onSyncClick = viewModel::syncFromSheets,
                            onQuickAddToCart = { product ->
                                viewModel.addProductToCart(product)
                                viewModel.emitSnackbar("+1 ${product.nama} ditambahkan ke keranjang")
                            },
                            onSaveProduct = viewModel::saveProduct,
                        )

                        AppTab.LOGS -> LogsScreen(
                            uiState = uiState,
                            onRetryPending = viewModel::retryPendingTransactions,
                            onOpenReceipt = viewModel::openReceiptFromLog,
                        )

                        AppTab.SETTINGS -> SettingsScreen(
                            uiState = uiState,
                            requiredBluetoothPermissions = viewModel.requiredBluetoothPermissions(),
                            hasBluetoothPermissions = viewModel::hasBluetoothPermissions,
                            verifyPin = viewModel::verifyPin,
                            onSaveStoreName = viewModel::saveStoreName,
                            onSaveAppsScriptUrl = viewModel::saveAppsScriptUrl,
                            onChangePin = viewModel::changeSettingsPin,
                            onSyncNow = viewModel::syncFromSheets,
                            onScanPrinters = viewModel::refreshPairedPrintersAndScan,
                            onSelectPrinter = viewModel::selectPrinter,
                            onClearPrinter = viewModel::clearSavedPrinter,
                            onTestPrint = viewModel::testPrintPrinter,
                            onUpdateFeedback = viewModel::updateFeedbackPrefs,
                            onShowMessage = viewModel::emitSnackbar,
                        )
                    }
                }
            }
        }
    }

    uiState.activeReceipt?.let { receipt ->
        ReceiptPreviewDialog(
            receipt = receipt,
            isPrinting = uiState.isPrinting,
            hasPrinterSaved = uiState.settings.printerMac.isNotBlank(),
            onReprint = { viewModel.reprintReceipt(receipt) },
            onDismiss = viewModel::dismissReceiptDialog,
        )
    }
}

@Composable
private fun NavTabIcon(
    dest: NavDestination,
    selected: Boolean,
    pendingCount: Int,
) {
    val icon = if (selected) dest.selectedIcon else dest.unselectedIcon
    val label = stringResource(dest.labelRes)
    if (dest.tab == AppTab.LOGS && pendingCount > 0) {
        BadgedBox(
            badge = {
                Badge {
                    Text(pendingCount.coerceAtMost(99).toString())
                }
            },
        ) {
            Icon(imageVector = icon, contentDescription = label)
        }
    } else {
        Icon(imageVector = icon, contentDescription = label)
    }
}

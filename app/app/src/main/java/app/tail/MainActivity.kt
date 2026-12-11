package app.tail

import android.graphics.Color
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.paging.compose.collectAsLazyPagingItems
import app.tail.data.Level
import app.tail.ui.alerts.AlertTarget
import app.tail.ui.alerts.AlertsScreen
import app.tail.ui.alerts.CreateAlertSheet
import app.tail.ui.components.BottomNav
import app.tail.ui.connect.ConnectScreen
import app.tail.ui.connect.InstallWalletSheet
import app.tail.ui.portfolio.PortfolioScreen
import app.tail.ui.rwa.RwaDetailScreen
import app.tail.ui.rwa.RwaListScreen
import app.tail.ui.scan.BuySheet
import app.tail.ui.scan.HoldersScreen
import app.tail.ui.scan.ScanScreen
import app.tail.ui.scan.VerdictScreen
import app.tail.push.Push
import app.tail.widget.PortfolioWidget
import app.tail.ui.theme.TailTheme
import com.solana.mobilewalletadapter.clientlib.ActivityResultSender
import com.solanamobile.seekerconnect.compose.SeekerConnectDialogs

class MainActivity : ComponentActivity() {
    // Must exist before the activity is STARTED: it registers the activity-result launcher used by plain MWA.
    private val mwaSender = ActivityResultSender(this)
    private val vm: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        setContent {
            TailTheme {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background, contentColor = MaterialTheme.colorScheme.onBackground) {
                    TailApp(vm, this@MainActivity, mwaSender)
                }
                SeekerConnectDialogs(vm.wallet.dialogs)
            }
        }
        if (savedInstanceState == null) handleLaunchIntent(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleLaunchIntent(intent)
    }

    /** Alert notification (token address) or the home-screen widget (portfolio tab). Extras are consumed once so rotation does not repeat them. */
    private fun handleLaunchIntent(intent: Intent?) {
        intent ?: return
        if (intent.getStringExtra(PortfolioWidget.EXTRA_TAB) == PortfolioWidget.TAB_PORTFOLIO) {
            intent.removeExtra(PortfolioWidget.EXTRA_TAB)
            vm.selectTab(Tab.PORTFOLIO)
            return
        }
        val address = intent.takeIf { it.getStringExtra(Push.EXTRA_TYPE) == Push.TYPE_ALERT }?.getStringExtra(Push.EXTRA_TOKEN) ?: return
        val buy = intent.getBooleanExtra(Push.EXTRA_BUY, false)
        val symbol = intent.getStringExtra(Push.EXTRA_SYMBOL).orEmpty()
        intent.removeExtra(Push.EXTRA_TYPE)
        intent.removeExtra(Push.EXTRA_TOKEN)
        intent.removeExtra(Push.EXTRA_BUY)
        intent.removeExtra(Push.EXTRA_SYMBOL)
        vm.openFromPush(address, buySymbol = if (buy) symbol else null)
    }
}

@Composable
fun TailApp(vm: MainViewModel, activity: ComponentActivity, sender: ActivityResultSender) {
    val wallet by vm.wallet.address.collectAsStateWithLifecycle()
    var skipped by rememberSaveable { mutableStateOf(false) }
    val walletBusy by vm.walletBusy.collectAsStateWithLifecycle()
    val walletMessage by vm.walletMessage.collectAsStateWithLifecycle()
    val needsInstall by vm.needsWalletInstall.collectAsStateWithLifecycle()
    if (needsInstall) InstallWalletSheet(onRetry = { vm.connect(activity, sender) }, onDismiss = { vm.needsWalletInstall.value = false })

    if (wallet == null && !skipped) {
        ConnectScreen(seeker = remember { vm.wallet.isSeeker() }, busy = walletBusy, message = walletMessage, onConnect = { vm.connect(activity, sender) }, onSkip = { skipped = true })
        return
    }

    val tab by vm.tab.collectAsStateWithLifecycle()
    val stack by vm.stack.collectAsStateWithLifecycle()
    val buy by vm.buy.collectAsStateWithLifecycle()
    val analysis by vm.analysis.collectAsStateWithLifecycle()
    val holders by vm.holders.collectAsStateWithLifecycle()
    val recents by vm.recents.collectAsStateWithLifecycle()
    val alerts by vm.alerts.collectAsStateWithLifecycle()
    val rwaDetail by vm.rwaDetail.collectAsStateWithLifecycle()
    val snack by vm.snack.collectAsStateWithLifecycle()

    var alertTarget by remember { mutableStateOf<AlertTarget?>(null) }
    var alertBusy by remember { mutableStateOf(false) }
    var alertError by remember { mutableStateOf<String?>(null) }
    val snackbar = remember { SnackbarHostState() }
    LaunchedEffect(snack) { snack?.let { snackbar.showSnackbar(it); vm.snack.value = null } }

    BackHandler(enabled = stack.isNotEmpty() || buy.open) { vm.back() }

    // Alerts are useless without notifications: ask in context, the first time the user starts creating one.
    val notificationPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}
    LaunchedEffect(alertTarget != null) {
        if (alertTarget != null && !Push.canNotify(activity)) notificationPermission.launch(android.Manifest.permission.POST_NOTIFICATIONS)
    }

    androidx.compose.runtime.CompositionLocalProvider(app.tail.ui.components.LocalDisconnect provides { vm.disconnect() }) {
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbar) },
        bottomBar = { if (stack.isEmpty()) BottomNav(tab, vm::selectTab) },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(bottom = padding.calculateBottomPadding())) {
            when (val route = stack.lastOrNull()) {
                null -> when (tab) {
                    Tab.SCAN -> ScanScreen(wallet, recents, null, onAnalyze = vm::analyze, onClearRecents = vm::clearRecents)
                    Tab.ALERTS -> AlertsScreen(wallet, alerts, onNew = { alertTarget = AlertTarget(null) }, onDelete = vm::deleteAlert, onRetry = vm::loadAlerts, onOpenToken = vm::analyze)
                    Tab.PORTFOLIO -> {
                        val head by vm.portfolioHead.collectAsStateWithLifecycle()
                        PortfolioScreen(
                            wallet, head, vm.portfolioPaging.collectAsLazyPagingItems(), vm.portfolioListState,
                            onOpenToken = vm::analyze, isStale = vm::portfolioStale, onRefreshFailed = { vm.snack.value = "$it Showing the last data." },
                            onConnect = { vm.connect(activity, sender) }, connecting = walletBusy,
                        )
                    }
                    Tab.RWA -> {
                        val filter by vm.rwaFilter.collectAsStateWithLifecycle()
                        val text by vm.rwaText.collectAsStateWithLifecycle()
                        val total by vm.rwaTotal.collectAsStateWithLifecycle()
                        RwaListScreen(
                            wallet, filter, text, total, vm.rwaPaging.collectAsLazyPagingItems(), vm.rwaListState,
                            onType = vm::setRwaType, onText = vm::setRwaSearch,
                            onOpen = { vm.push(Route.RwaDetail(it)); vm.loadRwaDetail(it, 7) },
                            isStale = vm::rwaStale, onRefreshFailed = { vm.snack.value = "$it Showing the last data." },
                        )
                    }
                }
                is Route.Verdict -> {
                    val state = analysis?.takeIf { it.first == route.address }?.second ?: Load.Loading
                    val t = (state as? Load.Ok)?.value
                    VerdictScreen(
                        address = route.address, state = state,
                        holders = holders?.takeIf { it.first == route.address }?.second ?: Load.Idle,
                        onBack = { vm.back() }, onRetry = { vm.loadAnalysis(route.address) },
                        onViewHolders = { vm.push(Route.Holders(route.address)) },
                        onBuy = { t?.let { vm.openBuy(BuyTarget(it.address, it.symbol, it.verdict.level, it.verdict.score, it.market.liquidityUsd)) } },
                        onAlert = { t?.let { alertError = null; alertTarget = AlertTarget(it.address, it.name, it.symbol, it.imageUrl, it.market.priceUsd, it.market.change24hPct) } },
                    )
                }
                is Route.Holders -> HoldersScreen(
                    analysis = (analysis?.second as? Load.Ok)?.value?.takeIf { it.address == route.address },
                    state = holders?.takeIf { it.first == route.address }?.second ?: Load.Loading,
                    onBack = { vm.back() }, onRetry = { vm.loadHolders(route.address) },
                )
                is Route.RwaDetail -> {
                    val d = rwaDetail?.takeIf { it.first == route.id }
                    RwaDetailScreen(
                        state = d?.third ?: Load.Loading, days = d?.second ?: 7,
                        onDays = { vm.loadRwaDetail(route.id, it) }, onBack = { vm.back() }, onRetry = { vm.loadRwaDetail(route.id, d?.second ?: 7) },
                        onBuy = { vm.openBuy(BuyTarget(it.address, it.symbol)) },
                    )
                }
            }
        }
    }
    }

    if (buy.open) BuySheet(buy, onAmount = vm::setBuyAmount, onConfirm = { vm.confirmBuy(activity, sender) }, onDismiss = vm::closeBuy)

    alertTarget?.let { target ->
        CreateAlertSheet(
            target, alertError, alertBusy,
            onCreate = { address, kind, threshold, swap ->
                alertBusy = true; alertError = null
                vm.createAlert(address, kind, threshold, swap) { err -> alertBusy = false; alertError = err; if (err == null) alertTarget = null }
            },
            onDismiss = { alertTarget = null; alertError = null },
        )
    }
}

package app.tail

import android.app.Application
import androidx.activity.ComponentActivity
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import app.tail.data.*
import app.tail.push.Push
import app.tail.widget.PortfolioWidget
import app.tail.widget.WidgetData
import app.tail.widget.WidgetStore
import androidx.glance.appwidget.updateAll
import app.tail.wallet.ConnectResult
import app.tail.wallet.WalletManager
import com.google.firebase.messaging.FirebaseMessaging
import com.solana.mobilewalletadapter.clientlib.ActivityResultSender
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.Base64

sealed interface Load<out T> {
    data object Idle : Load<Nothing>
    data object Loading : Load<Nothing>
    data class Ok<T>(val value: T) : Load<T>
    data class Err(val message: String) : Load<Nothing>
}

enum class Tab { SCAN, ALERTS, PORTFOLIO, RWA }

/** Screens that sit on top of a tab. */
sealed interface Route {
    data class Verdict(val address: String) : Route
    data class Holders(val address: String) : Route
    data class RwaDetail(val id: String) : Route
}

/** What the buy sheet is buying. Verdict fields are null when the entry point has no verdict (RWA). */
data class BuyTarget(val address: String, val symbol: String, val level: Level? = null, val score: Int? = null, val liquidityUsd: Double? = null)

data class BuyUi(
    val target: BuyTarget? = null,
    val open: Boolean = false,
    val amountSol: String = "1",
    val estimate: Load<Double> = Load.Idle,      // tokens received (UI units), from Coingecko prices
    val solBalance: Double? = null,
    val busy: Boolean = false,
    val error: String? = null,
    val doneSignature: String? = null,
)

data class AlertsUi(val alerts: Load<List<AlertItem>> = Load.Idle, val nowPrices: Map<String, PriceRow> = emptyMap())

class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val store = Store(application)
    val api = Api(store.installId)
    val wallet = WalletManager(application, viewModelScope)

    val tab = MutableStateFlow(Tab.SCAN)
    private val _stack = MutableStateFlow<List<Route>>(emptyList())
    val stack: StateFlow<List<Route>> = _stack.asStateFlow()

    // Scan
    private val _recents = MutableStateFlow(store.recents())
    val recents: StateFlow<List<Store.Recent>> = _recents.asStateFlow()
    private val _analysis = MutableStateFlow<Pair<String, Load<TokenAnalysis>>?>(null)
    val analysis: StateFlow<Pair<String, Load<TokenAnalysis>>?> = _analysis.asStateFlow()
    private val _holders = MutableStateFlow<Pair<String, Load<HoldersResponse>>?>(null)
    val holders: StateFlow<Pair<String, Load<HoldersResponse>>?> = _holders.asStateFlow()
    val scanError = MutableStateFlow<String?>(null)

    // Portfolio, alerts, RWA
    private val _portfolio = MutableStateFlow<Load<Portfolio>>(Load.Idle)
    val portfolio: StateFlow<Load<Portfolio>> = _portfolio.asStateFlow()
    private val _portfolioPrices = MutableStateFlow<Map<String, PriceRow>>(emptyMap())
    val portfolioPrices: StateFlow<Map<String, PriceRow>> = _portfolioPrices.asStateFlow()
    private val _alerts = MutableStateFlow(AlertsUi())
    val alertsUi: StateFlow<AlertsUi> = _alerts.asStateFlow()
    val snack = MutableStateFlow<String?>(null)
    private val _rwaList = MutableStateFlow<Pair<String?, Load<List<RwaRow>>>>(null to Load.Idle)
    val rwaList: StateFlow<Pair<String?, Load<List<RwaRow>>>> = _rwaList.asStateFlow()
    private val _rwaDetail = MutableStateFlow<Triple<String, Int, Load<RwaDetail>>?>(null)
    val rwaDetail: StateFlow<Triple<String, Int, Load<RwaDetail>>?> = _rwaDetail.asStateFlow()

    // Wallet / buy
    val walletMessage = MutableStateFlow<String?>(null)
    val walletBusy = MutableStateFlow(false)
    /** True when no wallet app is installed: the UI shows how to get Solflare or Phantom. */
    val needsWalletInstall = MutableStateFlow(false)
    private val _buy = MutableStateFlow(BuyUi())
    val buy: StateFlow<BuyUi> = _buy.asStateFlow()

    init {
        Push.ensureChannel(application)
        registerPushToken()
        // The widget fetches by wallet address on its own schedule. A null address at start only means "not loaded yet", so never clear here.
        viewModelScope.launch {
            wallet.address.collect { a ->
                val store = WidgetStore(application)
                if (a != null && store.wallet != a) {
                    // New or switched wallet: drop the old snapshot and let the widget load this wallet right away.
                    store.clear(); store.wallet = a
                    runCatching { PortfolioWidget().updateAll(application) }
                }
            }
        }
    }

    // ---- push ----
    /** Hands the FCM token to the backend so the scheduler can reach this install. Safe to repeat; failures are retried on the next start. */
    private fun registerPushToken() {
        runCatching {
            FirebaseMessaging.getInstance().token.addOnSuccessListener { token ->
                viewModelScope.launch { runCatching { api.registerDevice(token) } }
            }
        }
    }

    /** Tapping an alert notification: land on that token's verdict. */
    fun openFromPush(address: String) {
        _stack.value = emptyList()
        analyze(address)
    }

    // ---- navigation ----
    fun selectTab(t: Tab) { tab.value = t; _stack.value = emptyList(); onTabShown(t) }
    fun push(r: Route) { _stack.update { it + r } }
    /** Returns false when there is nothing to pop (let the system handle back). */
    fun back(): Boolean {
        if (_buy.value.open) { closeBuy(); return true }
        if (_stack.value.isEmpty()) return false
        _stack.update { it.dropLast(1) }
        return true
    }

    fun onTabShown(t: Tab = tab.value) {
        val addr = wallet.address.value
        when (t) {
            Tab.ALERTS -> loadAlerts()
            Tab.PORTFOLIO -> if (addr != null && _portfolio.value is Load.Idle) loadPortfolio()
            Tab.RWA -> if (_rwaList.value.second is Load.Idle) loadRwa(null)
            Tab.SCAN -> Unit
        }
    }

    // ---- wallet ----
    fun connect(host: ComponentActivity, sender: ActivityResultSender) {
        viewModelScope.launch {
            walletBusy.value = true
            walletMessage.value = null
            when (val r = wallet.connect(host, sender)) {
                ConnectResult.Ok -> snack.value = "Wallet signed you in."
                ConnectResult.NoWallet -> needsWalletInstall.value = true
                is ConnectResult.Error -> walletMessage.value = r.message
            }
            walletBusy.value = false
            if (wallet.address.value != null) { _portfolio.value = Load.Idle; onTabShown() }
        }
    }

    fun disconnect() {
        viewModelScope.launch {
            wallet.disconnect(); _portfolio.value = Load.Idle
            WidgetStore(getApplication()).clear()
            runCatching { PortfolioWidget().updateAll(getApplication()) }
        }
    }

    /** Leaves the loaded portfolio for the home-screen widget so it is fresh the moment the user looks at it. */
    private suspend fun refreshWidget(p: Portfolio, prices: Map<String, PriceRow>) {
        val snap = WidgetData.snapshotOf(p, prices) ?: return
        WidgetStore(getApplication()).save(snap)
        runCatching { PortfolioWidget().updateAll(getApplication()) }
    }

    // ---- scan ----
    fun analyze(address: String) {
        val a = address.trim()
        scanError.value = null
        _holders.value = null
        push(Route.Verdict(a))
        loadAnalysis(a)
    }

    fun loadAnalysis(address: String) {
        _analysis.value = address to Load.Loading
        viewModelScope.launch {
            try {
                val t = api.token(address)
                store.addRecent(t); _recents.value = store.recents()
                _analysis.value = address to Load.Ok(t)
            } catch (e: ApiException) {
                _analysis.value = address to Load.Err(e.message ?: "Could not analyze this token.")
            }
        }
    }

    fun loadHolders(address: String) {
        _holders.value = address to Load.Loading
        viewModelScope.launch {
            _holders.value = address to try { Load.Ok(api.holders(address, 10)) } catch (e: ApiException) { Load.Err(e.message ?: "Could not load holders.") }
        }
    }

    fun clearRecents() { store.clearRecents(); _recents.value = emptyList() }

    // ---- portfolio ----
    fun loadPortfolio() {
        val addr = wallet.address.value ?: return
        _portfolio.value = Load.Loading
        viewModelScope.launch {
            try {
                val p = api.portfolio(addr)
                _portfolio.value = Load.Ok(p)
                // 24h change per holding comes from the cheap batched price call, not from the heavy portfolio call.
                val addrs = p.holdings.map { it.address }.filter { it.isNotBlank() }.distinct().take(30)
                _portfolioPrices.value = if (addrs.isEmpty()) emptyMap() else runCatching { api.prices(addrs) }.getOrDefault(emptyMap())
                refreshWidget(p, _portfolioPrices.value)
            } catch (e: ApiException) {
                _portfolio.value = Load.Err(e.message ?: "Could not load the portfolio.")
            }
        }
    }

    // ---- alerts ----
    fun loadAlerts() {
        _alerts.update { it.copy(alerts = Load.Loading) }
        viewModelScope.launch {
            try {
                val list = api.alerts()
                val prices = if (list.isEmpty()) emptyMap() else runCatching { api.prices(list.map { it.token }.distinct().take(30)) }.getOrDefault(emptyMap())
                _alerts.value = AlertsUi(Load.Ok(list), prices)
            } catch (e: ApiException) {
                _alerts.update { it.copy(alerts = Load.Err(e.message ?: "Could not load alerts.")) }
            }
        }
    }

    /** [done] gets null on success, or the error message. */
    fun createAlert(token: String, kind: AlertKind, threshold: Double, done: (String?) -> Unit) {
        viewModelScope.launch {
            try {
                api.createAlert(token, kind, threshold)
                snack.value = "Alert created."
                loadAlerts(); done(null)
            } catch (e: ApiException) {
                done(e.message ?: "Could not create the alert.")
            }
        }
    }

    fun deleteAlert(id: String) {
        viewModelScope.launch {
            try { api.deleteAlert(id); loadAlerts() } catch (e: ApiException) { snack.value = e.message }
        }
    }

    // ---- RWA ----
    fun loadRwa(type: String?) {
        _rwaList.value = type to Load.Loading
        viewModelScope.launch {
            _rwaList.value = type to try { Load.Ok(api.rwaList(type)) } catch (e: ApiException) { Load.Err(e.message ?: "Could not load RWA markets.") }
        }
    }

    fun loadRwaDetail(id: String, days: Int) {
        _rwaDetail.value = Triple(id, days, Load.Loading)
        viewModelScope.launch {
            _rwaDetail.value = Triple(id, days, try { Load.Ok(api.rwaDetail(id, days)) } catch (e: ApiException) { Load.Err(e.message ?: "Could not load this asset.") })
        }
    }

    // ---- buy (Jupiter swap, signed in the wallet) ----
    fun openBuy(target: BuyTarget) {
        _buy.value = BuyUi(open = true, target = target)
        refreshEstimate(target.address)
        val addr = wallet.address.value
        if (addr != null) viewModelScope.launch {
            val bal = (_portfolio.value as? Load.Ok)?.value ?: runCatching { api.portfolio(addr) }.getOrNull()
            _buy.update { it.copy(solBalance = bal?.holdings?.firstOrNull { h -> h.isNative }?.balance) }
        }
    }

    fun closeBuy() { _buy.value = BuyUi() }

    fun setBuyAmount(text: String) {
        _buy.update { it.copy(amountSol = text, error = null) }
        _buy.value.target?.let { refreshEstimate(it.address) }
    }

    private var estimateJob: Job? = null
    private fun refreshEstimate(outputMint: String) {
        val sol = _buy.value.amountSol.toDoubleOrNull()
        if (sol == null || sol <= 0) { _buy.update { it.copy(estimate = Load.Idle) }; return }
        _buy.update { it.copy(estimate = Load.Loading) }
        estimateJob?.cancel()
        estimateJob = viewModelScope.launch {
            try {
                val p = api.prices(listOf(SOL_MINT, outputMint))
                val solUsd = p[SOL_MINT]?.priceUsd; val tokenUsd = p[outputMint]?.priceUsd
                _buy.update { it.copy(estimate = if (solUsd != null && tokenUsd != null && tokenUsd > 0) Load.Ok(sol * solUsd / tokenUsd) else Load.Err("No price")) }
            } catch (e: ApiException) {
                _buy.update { it.copy(estimate = Load.Err(e.message ?: "No price")) }
            }
        }
    }

    fun confirmBuy(host: ComponentActivity, sender: ActivityResultSender) {
        val outputMint = _buy.value.target?.address ?: return
        val taker = wallet.address.value ?: run { _buy.update { it.copy(error = "Connect your wallet first.") }; return }
        val sol = _buy.value.amountSol.toDoubleOrNull()
        if (sol == null || sol <= 0) { _buy.update { it.copy(error = "Enter an amount.") }; return }
        _buy.update { it.copy(busy = true, error = null) }
        viewModelScope.launch {
            try {
                val order = api.swapOrder(SOL_MINT, outputMint, (sol * 1_000_000_000).toLong(), taker)
                val tx = order.transactionBase64 ?: throw ApiException("no_route", "No swap route for this amount.")
                val requestId = order.requestId ?: throw ApiException("no_route", "No swap route for this amount.")
                val signed = wallet.signTransaction(host, sender, Base64.getDecoder().decode(tx)).getOrThrow()
                val result = api.swapExecute(Base64.getEncoder().encodeToString(signed), requestId)
                val sig = result.optJSONObject("result")?.optString("signature").orEmpty()
                _buy.update { it.copy(busy = false, doneSignature = sig.ifEmpty { "submitted" }) }
            } catch (e: Exception) {
                _buy.update { it.copy(busy = false, error = e.message ?: "Swap failed.") }
            }
        }
    }

    companion object {
        const val SOL_MINT = "So11111111111111111111111111111111111111112"
    }
}

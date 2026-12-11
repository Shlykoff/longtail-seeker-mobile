package app.tail

import android.app.Application
import androidx.activity.ComponentActivity
import androidx.compose.foundation.lazy.LazyListState
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.paging.Pager
import androidx.paging.PagingConfig
import androidx.paging.PagingData
import androidx.paging.cachedIn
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
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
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

/** What the RWA list shows: an asset type (null = all) and a search text (empty = browse by market cap). */
data class RwaFilter(val type: String? = null, val q: String = "")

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

    // Portfolio: the first page's figures (whole-wallet total, PnL, flags) next to the holdings, which load page by page while scrolling.
    private val _portfolioHead = MutableStateFlow<Portfolio?>(null)
    val portfolioHead: StateFlow<Portfolio?> = _portfolioHead.asStateFlow()
    private var portfolioLoadedAt = 0L
    val portfolioListState = LazyListState()

    // RWA: the list follows [rwaFilter]; the search text is applied 350 ms after the last key press.
    private val _rwaFilter = MutableStateFlow(RwaFilter())
    val rwaFilter: StateFlow<RwaFilter> = _rwaFilter.asStateFlow()
    val rwaText = MutableStateFlow("")
    private val _rwaTotal = MutableStateFlow<Int?>(null)
    val rwaTotal: StateFlow<Int?> = _rwaTotal.asStateFlow()
    private var rwaLoadedAt = 0L
    private var rwaSearchJob: Job? = null
    val rwaListState = LazyListState()

    private val _alerts = MutableStateFlow<Load<List<AlertItem>>>(Load.Idle)
    val alerts: StateFlow<Load<List<AlertItem>>> = _alerts.asStateFlow()
    val snack = MutableStateFlow<String?>(null)
    private val _rwaDetail = MutableStateFlow<Triple<String, Int, Load<RwaDetail>>?>(null)
    val rwaDetail: StateFlow<Triple<String, Int, Load<RwaDetail>>?> = _rwaDetail.asStateFlow()

    /** Holdings of the connected wallet. Cached in the view model, so a tab switch or a rotation shows them at once instead of loading again. */
    @OptIn(ExperimentalCoroutinesApi::class)
    val portfolioPaging: Flow<PagingData<Holding>> = wallet.address.flatMapLatest { addr ->
        _portfolioHead.value = null
        if (addr == null) flowOf(PagingData.empty())
        else Pager(PagingConfig(pageSize = PORTFOLIO_PAGE, initialLoadSize = PORTFOLIO_PAGE, prefetchDistance = PREFETCH, enablePlaceholders = false)) {
            CursorSource({ it.key }) { cursor, limit ->
                val p = api.portfolio(addr, limit, cursor)
                if (cursor == null) onPortfolioHead(p)
                CursorPage(p.holdings, p.total, p.next)
            }
        }.flow
    }.cachedIn(viewModelScope)

    /** Tokenized assets for the current filter, by market cap or best match first. */
    @OptIn(ExperimentalCoroutinesApi::class)
    val rwaPaging: Flow<PagingData<RwaRow>> = _rwaFilter.flatMapLatest { f ->
        _rwaTotal.value = null
        Pager(PagingConfig(pageSize = RWA_PAGE, initialLoadSize = RWA_PAGE, prefetchDistance = PREFETCH, enablePlaceholders = false)) {
            CursorSource({ it.id }) { cursor, limit ->
                val page = api.rwaPage(f.type, f.q, limit, cursor)
                _rwaTotal.value = page.total
                if (cursor == null) rwaLoadedAt = System.currentTimeMillis()
                page
            }
        }.flow
    }.cachedIn(viewModelScope)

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

    /** Tapping an alert notification: land on that token's verdict. With [buySymbol] (the "Buy 1 SOL" action) the buy sheet opens on top of it. */
    fun openFromPush(address: String, buySymbol: String? = null) {
        _stack.value = emptyList()
        analyze(address)
        if (buySymbol != null) openBuy(BuyTarget(address, buySymbol))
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
        when (t) {
            Tab.ALERTS -> loadAlerts()
            Tab.PORTFOLIO, Tab.RWA, Tab.SCAN -> Unit // lists load when their screen first collects them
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
        }
    }

    fun disconnect() {
        viewModelScope.launch {
            wallet.disconnect()
            WidgetStore(getApplication()).clear()
            runCatching { PortfolioWidget().updateAll(getApplication()) }
        }
    }

    /** The first page of a (re)load: keeps the wallet's figures, and leaves them for the home-screen widget so it is fresh the moment the user looks at it. */
    private fun onPortfolioHead(p: Portfolio) {
        _portfolioHead.value = p
        portfolioLoadedAt = System.currentTimeMillis()
        val snap = WidgetData.snapshotOf(p) ?: return
        viewModelScope.launch {
            WidgetStore(getApplication()).save(snap)
            runCatching { PortfolioWidget().updateAll(getApplication()) }
        }
    }

    /** True when the shown portfolio is older than a minute: the screen then reloads it in the background. */
    fun portfolioStale() = isStale(portfolioLoadedAt)
    fun rwaStale() = isStale(rwaLoadedAt)
    private fun isStale(loadedAt: Long) = loadedAt != 0L && System.currentTimeMillis() - loadedAt > STALE_AFTER_MS

    // ---- scan ----
    fun analyze(address: String) {
        val a = address.trim()
        scanError.value = null
        _holders.value = null
        push(Route.Verdict(a))
        loadAnalysis(a)
        loadHolders(a) // the address is all it needs, so it runs beside the token instead of after it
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
            _holders.value = address to try { Load.Ok(api.holders(address, HOLDERS_LIMIT)) } catch (e: ApiException) { Load.Err(e.message ?: "Could not load holders.") }
        }
    }

    fun clearRecents() { store.clearRecents(); _recents.value = emptyList() }

    // ---- alerts ----
    /** One request (the list carries the live prices). The list on screen stays while it reloads; a failed reload then says so and keeps it. */
    fun loadAlerts() {
        if (_alerts.value !is Load.Ok) _alerts.value = Load.Loading
        viewModelScope.launch {
            try {
                _alerts.value = Load.Ok(api.alerts())
            } catch (e: ApiException) {
                if (_alerts.value is Load.Ok) snack.value = "Could not refresh alerts. Showing the last list."
                else _alerts.value = Load.Err(e.message ?: "Could not load alerts.")
            }
        }
    }

    /** [done] gets null on success, or the error message. */
    fun createAlert(token: String, kind: AlertKind, threshold: Double, swap: Boolean, done: (String?) -> Unit) {
        viewModelScope.launch {
            try {
                api.createAlert(token, kind, threshold, swap)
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
    fun setRwaType(type: String?) {
        if (_rwaFilter.value.type == type) return
        _rwaFilter.update { it.copy(type = type) }
        viewModelScope.launch { rwaListState.scrollToItem(0) }
    }

    fun setRwaSearch(text: String) {
        rwaText.value = text
        rwaSearchJob?.cancel()
        rwaSearchJob = viewModelScope.launch {
            if (text.isNotBlank()) delay(SEARCH_DEBOUNCE_MS)
            val q = text.trim()
            if (_rwaFilter.value.q != q) {
                _rwaFilter.update { it.copy(q = q) }
                rwaListState.scrollToItem(0)
            }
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
            val bal = _portfolioHead.value?.takeIf { p -> p.holdings.any { it.isNative } } ?: runCatching { api.portfolio(addr) }.getOrNull()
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
        private const val RWA_PAGE = 30
        private const val PORTFOLIO_PAGE = 25
        private const val PREFETCH = 12 // rows still ahead of the viewport when the next page is requested
        private const val STALE_AFTER_MS = 60_000L
        private const val SEARCH_DEBOUNCE_MS = 350L
        private const val HOLDERS_LIMIT = 40 // the most Coingecko's top_holders returns on this plan; the verdict card shows 3, the holders screen all
    }
}

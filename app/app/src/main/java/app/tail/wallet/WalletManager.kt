package app.tail.wallet

import android.app.Application
import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.activity.ComponentActivity
import com.funkatronics.encoders.Base58
import com.solana.mobilewalletadapter.clientlib.ActivityResultSender
import com.solana.mobilewalletadapter.clientlib.ConnectionIdentity
import com.solana.mobilewalletadapter.clientlib.MobileWalletAdapter
import com.solana.mobilewalletadapter.clientlib.Solana
import com.solana.mobilewalletadapter.clientlib.TransactionResult
import com.solana.mobilewalletadapter.common.signin.SignInWithSolana
import com.solanamobile.seekerconnect.DappIdentity
import com.solanamobile.seekerconnect.SeekerConnect
import com.solanamobile.seekerconnect.SeekerConnectConfig
import com.solanamobile.seekerconnect.SeekerConnectException
import com.solanamobile.seekerconnect.SeekerSignInPayload
import com.solanamobile.seekerconnect.WalletAvailability
import com.solanamobile.seekerconnect.android.MwaSeekerLink
import com.solanamobile.seekerconnect.android.SharedPreferencesAuthorizationCache
import com.solanamobile.seekerconnect.compose.SeekerConnectDialogState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch

sealed interface ConnectResult {
    data object Ok : ConnectResult
    /** Neither the Seeker wallet nor any Mobile Wallet Adapter wallet is installed. */
    data object NoWallet : ConnectResult
    data class Error(val message: String) : ConnectResult
}

private enum class Backend { SEEKER_CONNECT, PLAIN_MWA }

/**
 * Wallet access. Tail never sees a private key: every signature happens in the wallet.
 *
 * Connecting also signs a Sign-In with Solana message (free, not a transaction): one wallet screen proves control of the address.
 *
 * Which path runs is decided up front, so the user never sees a screen of the wrong kind:
 *  1. A certified device (Seeker): Seeker Connect, direct connect to the device's own wallet.
 *  2. Any other phone with an MWA wallet (Phantom, Solflare): plain Mobile Wallet Adapter, straight to the wallet app.
 *  3. If Seeker Connect fails at the transport level, plain MWA is tried as well.
 *  No wallet at all: [ConnectResult.NoWallet], and the UI offers to install Solflare or Phantom.
 */
class WalletManager(application: Application, scope: CoroutineScope) {
    val dialogs = SeekerConnectDialogState()

    private val prefs = application.getSharedPreferences("tail_wallet", Context.MODE_PRIVATE)
    private val identityUri = "https://github.com/Shlykoff/longtail-seeker-mobile"
    private val signInDomain = Uri.parse(identityUri).host ?: "github.com"

    private val seekerConnect = SeekerConnect(
        SeekerConnectConfig(identity = DappIdentity("Tail", identityUri, "favicon.ico"), chain = "solana:mainnet"),
        MwaSeekerLink(application),
        SharedPreferencesAuthorizationCache(application),
        dialogs,
    )

    private val plain = MobileWalletAdapter(ConnectionIdentity(Uri.parse(identityUri), Uri.parse("favicon.ico"), "Tail")).also {
        it.blockchain = Solana.Mainnet
        it.authToken = prefs.getString("mwa_auth_token", null)
    }

    private val _address = MutableStateFlow<String?>(null)
    val address: StateFlow<String?> = _address.asStateFlow()

    private var backend: Backend
        get() = if (prefs.getString("backend", null) == Backend.PLAIN_MWA.name) Backend.PLAIN_MWA else Backend.SEEKER_CONNECT
        set(v) { prefs.edit().putString("backend", v.name).apply() }

    init {
        seekerConnect.authorization
            .onEach { auth ->
                val a = auth?.accounts?.firstOrNull()?.address
                if (a != null) { _address.value = a } else if (backend == Backend.SEEKER_CONNECT) _address.value = null
            }
            .launchIn(scope)
        // Plain MWA keeps its own session; Seeker Connect restores its own from the authorization cache.
        if (backend == Backend.PLAIN_MWA) _address.value = prefs.getString("mwa_address", null)
        scope.launch { runCatching { seekerConnect.restore() } }
    }

    /** True on a certified device such as the Seeker. Decides the button label and which connect path runs. */
    fun isSeeker(): Boolean = runCatching { seekerConnect.walletAvailability() == WalletAvailability.CERTIFIED }.getOrDefault(false)

    suspend fun connect(host: ComponentActivity, sender: ActivityResultSender): ConnectResult =
        when (seekerConnect.walletAvailability()) {
            WalletAvailability.NONE -> ConnectResult.NoWallet
            WalletAvailability.CERTIFIED -> connectSeeker(host, sender)
            // Not a Seeker: skip Seeker Connect entirely so its "connecting to Seeker" card never flashes.
            WalletAvailability.OTHER -> connectPlain(sender)
        }

    private suspend fun connectSeeker(host: ComponentActivity, sender: ActivityResultSender): ConnectResult {
        try {
            seekerConnect.signIn(host, SeekerSignInPayload(domain = signInDomain, statement = SIGN_IN_STATEMENT))
            backend = Backend.SEEKER_CONNECT
            return ConnectResult.Ok
        } catch (e: SeekerConnectException) {
            // The user said no: do not nag with another wallet screen. Transport problems fall through to plain MWA.
            when (e.code) {
                SeekerConnectException.Code.CANCELLED, SeekerConnectException.Code.AUTHORIZATION_DECLINED,
                SeekerConnectException.Code.REQUEST_DECLINED, SeekerConnectException.Code.SESSION_CLOSED -> return ConnectResult.Error(describe(e))
                SeekerConnectException.Code.NO_WALLET_FOUND -> return ConnectResult.NoWallet
                else -> Unit
            }
        }
        return connectPlain(sender)
    }

    private suspend fun connectPlain(sender: ActivityResultSender): ConnectResult {
        when (val r = plain.signIn(sender, SignInWithSolana.Payload(signInDomain, SIGN_IN_STATEMENT))) {
            is TransactionResult.Success -> return rememberPlain(r.authResult)
            is TransactionResult.NoWalletFound -> return ConnectResult.NoWallet
            is TransactionResult.Failure -> {
                Log.w("Wallet", "sign-in failed: ${r.message}", r.e)
                // A wallet without Sign-In with Solana support still connects; a user who declined is not asked twice.
                if (declined(r.message, r.e)) return ConnectResult.Error("Wallet: ${r.message}")
            }
        }
        return when (val r = plain.connect(sender)) {
            is TransactionResult.Success -> rememberPlain(r.authResult)
            is TransactionResult.NoWalletFound -> ConnectResult.NoWallet
            is TransactionResult.Failure -> ConnectResult.Error("Wallet: ${r.message}")
        }
    }

    private fun declined(message: String?, e: Exception?): Boolean {
        val s = (message.orEmpty() + " " + e?.javaClass?.simpleName.orEmpty() + " " + e?.message.orEmpty()).lowercase()
        return "declin" in s || "reject" in s || "cancel" in s || "denied" in s
    }

    private fun rememberPlain(auth: com.solana.mobilewalletadapter.clientlib.protocol.MobileWalletAdapterClient.AuthorizationResult): ConnectResult {
        val key = auth.accounts.firstOrNull()?.publicKey ?: auth.publicKey
        val address = Base58.encodeToString(key)
        prefs.edit().putString("mwa_auth_token", auth.authToken).putString("mwa_address", address).apply()
        backend = Backend.PLAIN_MWA
        _address.value = address
        return ConnectResult.Ok
    }

    suspend fun disconnect() {
        runCatching { seekerConnect.disconnect() }
        prefs.edit().remove("mwa_auth_token").remove("mwa_address").apply()
        plain.authToken = null
        backend = Backend.SEEKER_CONNECT
        _address.value = null
    }

    suspend fun signTransaction(host: ComponentActivity, sender: ActivityResultSender, tx: ByteArray): Result<ByteArray> =
        when (backend) {
            Backend.SEEKER_CONNECT -> runCatching { seekerConnect.signTransactions(host, listOf(tx)).single() }
                .recoverCatching { throw WalletException(describe(it)) }
            Backend.PLAIN_MWA -> {
                plain.authToken = prefs.getString("mwa_auth_token", null)
                when (val r = plain.transact(sender) { signTransactions(arrayOf(tx)) }) {
                    is TransactionResult.Success -> {
                        prefs.edit().putString("mwa_auth_token", r.authResult.authToken).apply()
                        r.payload.signedPayloads.firstOrNull()?.let { Result.success(it) } ?: Result.failure(WalletException("The wallet returned no signature."))
                    }
                    is TransactionResult.NoWalletFound -> Result.failure(WalletException("No wallet found."))
                    is TransactionResult.Failure -> Result.failure(WalletException("Wallet: ${r.message}"))
                }
            }
        }

    private fun describe(e: Throwable): String = when (e) {
        is SeekerConnectException -> "Wallet: ${e.code.name.lowercase().replace('_', ' ')}"
        else -> e.message ?: "Wallet error"
    }
}

private const val SIGN_IN_STATEMENT = "Sign in to Tail. This is free: it sends no transaction and moves no funds."

class WalletException(message: String) : Exception(message)

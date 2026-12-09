package app.tail.push

import app.tail.data.Api
import app.tail.data.Store
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import kotlinx.coroutines.runBlocking

class TailMessagingService : FirebaseMessagingService() {
    /** FCM rotated the token: tell the backend so alerts keep reaching this install. */
    override fun onNewToken(token: String) {
        // Runs on a worker thread, so blocking is fine. The app also re-registers on every start.
        runCatching { runBlocking { Api(Store(this@TailMessagingService).installId).registerDevice(token) } }
    }

    /** Called when the app is in the foreground, or for data-only messages in any state. */
    override fun onMessageReceived(message: RemoteMessage) {
        val title = message.notification?.title ?: message.data["title"] ?: return
        val body = message.notification?.body ?: message.data["body"].orEmpty()
        Push.show(this, title, body, message.data)
    }
}

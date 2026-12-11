package app.tail.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.paging.LoadState
import androidx.paging.compose.LazyPagingItems
import androidx.paging.compose.itemKey

private const val SKELETON_TAIL = 3
private val CARD_INSET = Modifier.padding(horizontal = 16.dp)

/** A card of skeleton rows: the first load of a list, before any row has arrived. */
fun LazyListScope.skeletonCard(rows: Int, skeleton: @Composable () -> Unit) {
    items(rows, key = { "skeleton-$it" }) { i -> CardListRow(first = i == 0, last = i == rows - 1, CARD_INSET) { skeleton() } }
}

/**
 * The rows of a paged list as one card, loaded while the user scrolls: the next page is requested before the end is reached,
 * a few skeleton rows show while it loads, and a failed page leaves a tappable "retry" row (no button to press to see more).
 */
fun <T : Any> LazyListScope.pagedCard(
    items: LazyPagingItems<T>,
    key: (T) -> Any,
    skeleton: @Composable () -> Unit,
    row: @Composable (T) -> Unit,
) {
    val append = items.loadState.append
    val loadingMore = append is LoadState.Loading
    val count = items.itemCount
    // A failed refresh keeps the old rows on screen, but paging cannot continue until it is retried: end the card with a retry row.
    val refreshFailed = items.loadState.refresh as? LoadState.Error
    val failed = (append as? LoadState.Error) ?: refreshFailed?.takeIf { count > 0 }
    items(count, key = items.itemKey(key)) { i ->
        val item = items[i] ?: return@items
        CardListRow(first = i == 0, last = i == count - 1 && !loadingMore && failed == null, CARD_INSET) { row(item) }
    }
    if (loadingMore) items(SKELETON_TAIL, key = { "tail-$it" }) { i -> CardListRow(first = count == 0 && i == 0, last = i == SKELETON_TAIL - 1, CARD_INSET) { skeleton() } }
    if (failed != null) item(key = "tail-error") {
        CardListRow(first = count == 0, last = true, CARD_INSET) { RetryRow(if (failed === refreshFailed) "Couldn't refresh." else "Couldn't load more.", onRetry = { items.retry() }) }
    }
}

/** The line a paged card ends with when a page failed: the message and a tap target to try again. */
@Composable
fun RetryRow(message: String, onRetry: () -> Unit, modifier: Modifier = Modifier) {
    val c = MaterialTheme.colorScheme
    Row(
        modifier.fillMaxWidth().clickable(onClick = onRetry).padding(horizontal = 16.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(TailIcons.AlertTriangle, null, Modifier.size(24.dp), tint = c.error)
        Text(message, style = MaterialTheme.typography.bodyMedium, color = c.onSurface, modifier = Modifier.weight(1f))
        Text("Retry", style = MaterialTheme.typography.labelLarge, color = c.primary)
    }
}

package app.tail.data

import androidx.paging.PagingSource
import androidx.paging.PagingState
import kotlinx.coroutines.CancellationException

/** One page from the server: its rows, how many rows the whole list has (null = unknown) and the cursor for the next page (null = this was the last one). */
data class CursorPage<T>(val items: List<T>, val total: Int?, val next: String?)

/**
 * Paging 3 source over the backend's cursor lists (/rwa, /portfolio): the cursor from one page is the key of the next, and the app never reads it.
 * One instance serves one generation of the list: a pull to refresh or a new filter makes a new source, so [seen] starts empty again.
 *
 * Prices move between pages, so a row near a page edge can come twice; [key] drops the repeat, because a LazyColumn crashes on a repeated key.
 */
class CursorSource<T : Any>(
    private val key: (T) -> String,
    private val fetch: suspend (cursor: String?, limit: Int) -> CursorPage<T>,
) : PagingSource<String, T>() {
    private val seen = HashSet<String>()

    override suspend fun load(params: LoadParams<String>): LoadResult<String, T> = try {
        val page = fetch(params.key, params.loadSize)
        val fresh = page.items.filter { seen.add(key(it)) }
        LoadResult.Page(data = fresh, prevKey = null, nextKey = page.next)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        LoadResult.Error(e)
    }

    // Lists always start from the top: a cursor only works for the generation that issued it.
    override fun getRefreshKey(state: PagingState<String, T>): String? = null
}

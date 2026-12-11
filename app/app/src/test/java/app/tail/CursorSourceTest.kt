package app.tail

import androidx.paging.PagingSource.LoadParams
import androidx.paging.PagingSource.LoadResult
import app.tail.data.ApiException
import app.tail.data.CursorPage
import app.tail.data.CursorSource
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CursorSourceTest {
    private fun source(vararg pages: CursorPage<String>, fail: Int = -1): Pair<CursorSource<String>, MutableList<String?>> {
        val asked = mutableListOf<String?>()
        var n = 0
        val s = CursorSource<String>({ it }) { cursor, _ ->
            asked += cursor
            val i = n++
            if (i == fail) throw ApiException("network", "offline")
            pages[i]
        }
        return s to asked
    }

    private fun refresh(key: String? = null) = LoadParams.Refresh(key, 30, false)
    private fun append(key: String) = LoadParams.Append(key, 30, false)

    @Test fun `the cursor of one page is the key of the next, and the last page has no next key`() = runBlocking {
        val (s, asked) = source(CursorPage(listOf("a", "b"), 3, "c1"), CursorPage(listOf("c"), 3, null))
        val first = s.load(refresh()) as LoadResult.Page
        assertEquals(listOf("a", "b"), first.data); assertEquals("c1", first.nextKey); assertNull(first.prevKey)
        val second = s.load(append("c1")) as LoadResult.Page
        assertEquals(listOf("c"), second.data); assertNull(second.nextKey)
        assertEquals(listOf(null, "c1"), asked)
    }

    @Test fun `a row that comes twice across pages is dropped, so list keys stay unique`() = runBlocking {
        val (s, _) = source(CursorPage(listOf("a", "b"), null, "c1"), CursorPage(listOf("b", "c"), null, null))
        s.load(refresh())
        val second = s.load(append("c1")) as LoadResult.Page
        assertEquals(listOf("c"), second.data)
    }

    @Test fun `a failed page is an error result that can be retried with the same cursor`() = runBlocking {
        val (s, asked) = source(CursorPage(listOf("a"), null, "c1"), CursorPage(listOf("b"), null, "c2"), CursorPage(listOf("b"), null, null), fail = 1)
        s.load(refresh())
        val failed = s.load(append("c1"))
        assertTrue(failed is LoadResult.Error)
        assertEquals("offline", (failed as LoadResult.Error).throwable.message)
        val retried = s.load(append("c1")) as LoadResult.Page
        assertEquals(listOf("b"), retried.data)
        assertEquals(listOf(null, "c1", "c1"), asked)
    }

    @Test fun `a new source starts clean, so a refresh shows rows the old one had already seen`() = runBlocking {
        val page = CursorPage(listOf("a", "b"), null, null)
        val (old, _) = source(page)
        old.load(refresh())
        val (fresh, _) = source(page)
        assertEquals(listOf("a", "b"), (fresh.load(refresh()) as LoadResult.Page).data)
        assertNull(fresh.getRefreshKey(androidx.paging.PagingState(emptyList(), null, androidx.paging.PagingConfig(10), 0)))
    }
}

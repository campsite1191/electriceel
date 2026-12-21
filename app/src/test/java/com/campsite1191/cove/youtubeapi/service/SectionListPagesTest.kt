package com.campsite1191.cove.media.youtubeapi.service

import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaGroup
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.lang.reflect.Proxy

/**
 * A section's rows are read page after page for as long as the server gives a next one (see
 * YouTubeContentService#emitGroupsPartial): how far it's taken at its word.
 */
@RunWith(RobolectricTestRunner::class)
class SectionListPagesTest {
    private val mService = YouTubeContentService.instance() as YouTubeContentService

    /**
     * The keys of the pages asked for, in order
     */
    private val mAsked = ArrayList<String>()

    /**
     * Its last page has no next one: every page is read, and nothing asked after it
     */
    @Test
    fun aSectionIsReadToItsLastPage() {
        val pages = read(numbered(3))

        assertEquals(3, pages.size)
        assertEquals(listOf("key 1", "key 2"), mAsked)
    }

    /**
     * A page that couldn't be read is the section's end, as before
     */
    @Test
    fun aPageThatFailsEndsTheSection() {
        val pages = read { nextKey, _ ->
            mAsked.add(nextKey!!)
            null
        }

        assertEquals(1, pages.size)
        assertEquals(listOf("key 1"), mAsked)
    }

    /**
     * Each page says another follows, for good: it's read up to the most pages, not for as long as the section is open
     */
    @Test
    fun aSectionThatNeverEndsIsReadSoFar() {
        val pages = read(numbered(Int.MAX_VALUE))

        assertEquals(YouTubeContentService.MAX_SECTION_LIST_PAGES, pages.size)
        assertEquals(YouTubeContentService.MAX_SECTION_LIST_PAGES - 1, mAsked.size)
    }

    /**
     * A page whose next one is a page read before: asked again, the same pages would come round for good
     */
    @Test
    fun aNextPageReadBeforeEndsTheSection() {
        val pages = read { nextKey, _ ->
            mAsked.add(nextKey!!)
            // Page 3 leads back to page 2
            page(if ("key 2" == nextKey) "key 1" else "key 2")
        }

        assertEquals(3, pages.size)
        assertEquals(listOf("key 1", "key 2"), mAsked)
    }

    /**
     * The section was left (its subscriber disposed): no page is asked for nobody
     */
    @Test
    fun aSectionNobodyListensToIsntReadOn() {
        val source = numbered(Int.MAX_VALUE)

        val pages = runBlocking {
            flow { mService.emitGroupsPartial(this, page("key 1"), source) }
                .take(2)
                .toList()
        }

        assertEquals(2, pages.size)
        assertEquals(listOf("key 1"), mAsked)
    }

    /**
     * The rows of the section's group type are asked for by it, as before
     */
    @Test
    fun aPageIsAskedForByItsRowsType() {
        val types = ArrayList<Int>()

        read { _, groupType ->
            types.add(groupType)
            null
        }

        assertEquals(listOf(MediaGroup.TYPE_HOME), types)
    }

    private fun read(source: YouTubeContentService.SectionListPages): List<List<MediaGroup>> {
        return runBlocking {
            flow { mService.emitGroupsPartial(this, page("key 1"), source) }
                .toList()
        }
    }

    /**
     * Pages "key 1" to the count's, each leading to the next, the last to none
     */
    private fun numbered(count: Int): YouTubeContentService.SectionListPages {
        return YouTubeContentService.SectionListPages { nextKey, _ ->
            mAsked.add(nextKey!!)
            val number = nextKey.substring("key ".length).toInt() + 1

            page(if (number < count) "key $number" else null)
        }
    }

    companion object {
        /**
         * A page of one row, and the key of the page after it
         */
        private fun page(nextKey: String?): Pair<List<MediaGroup>, String?> {
            return Pair(listOf(row()), nextKey)
        }

        /**
         * A row of Home with videos in it
         */
        private fun row(): MediaGroup {
            return Proxy.newProxyInstance(MediaGroup::class.java.classLoader, arrayOf(MediaGroup::class.java)) { proxy, method, args ->
                when (method.name) {
                    "getType" -> MediaGroup.TYPE_HOME
                    "isEmpty", "isChannelRow", "isSearchTopicRow" -> false
                    "getTopic", "getRowKind" -> 0
                    "hashCode" -> System.identityHashCode(proxy)
                    "equals" -> proxy === args!![0]
                    "toString" -> "row"
                    else -> null
                }
            } as MediaGroup
        }
    }
}

package com.liskovsoft.smartyoutubetv2.tv.adapter.vineyard

import android.content.Context
import android.os.Handler
import android.os.Looper
import androidx.leanback.widget.ArrayObjectAdapter
import androidx.leanback.widget.Presenter
import androidx.leanback.widget.PresenterSelector
import com.liskovsoft.smartyoutubetv2.common.app.models.search.vineyard.Option
import com.liskovsoft.smartyoutubetv2.tv.presenter.vineyard.IconItemPresenter
import com.liskovsoft.smartyoutubetv2.tv.presenter.vineyard.LoadingPresenter
import com.liskovsoft.smartyoutubetv2.tv.ui.widgets.vineyard.LoadingCardView
import java.util.HashMap

abstract class PaginationAdapter(
    private val context: Context,
    private var presenter: Presenter,
    private var rowTag: String?
) : ArrayObjectAdapter() {
    private var nextPage: Int = 1
    private val loadingPresenter = LoadingPresenter()
    private val iconItemPresenter = IconItemPresenter()
    private var anchor: String? = null
    private var loadingIndicatorPosition = -1

    init {
        setPresenterSelector()
    }

    fun setTag(tag: String?) {
        rowTag = tag
    }

    fun setNextPage(page: Int) {
        nextPage = page
    }

    fun setPresenterSelector() {
        presenterSelector = object : PresenterSelector() {
            override fun getPresenter(item: Any?): Presenter {
                if (item is LoadingCardView) {
                    return loadingPresenter
                } else if (item is Option) {
                    return iconItemPresenter
                }
                return presenter
            }
        }
    }

    fun getItems(): List<Any> {
        return unmodifiableList()
    }

    fun shouldShowLoadingIndicator(): Boolean {
        return loadingIndicatorPosition == -1
    }

    fun showLoadingIndicator() {
        Handler(Looper.getMainLooper()).post {
            loadingIndicatorPosition = size()
            add(loadingIndicatorPosition, LoadingCardView(context))
            notifyItemRangeInserted(loadingIndicatorPosition, 1)
        }
    }

    fun removeLoadingIndicator() {
        removeItems(loadingIndicatorPosition, 1)
        notifyItemRangeRemoved(loadingIndicatorPosition, 1)
        loadingIndicatorPosition = -1
    }

    fun setAnchor(anchor: String?) {
        this.anchor = anchor
    }

    fun addPosts(posts: List<*>?) {
        if (posts == null) {
            return
        }

        if (posts.size > 0) {
            @Suppress("UNCHECKED_CAST")
            addAll(size(), posts as List<Any>)
        } else {
            nextPage = 0
        }
    }

    fun shouldLoadNextPage(): Boolean {
        return shouldShowLoadingIndicator() && nextPage != 0
    }

    fun getAdapterOptions(): Map<String, String?> {
        val map = HashMap<String, String?>()
        map[KEY_TAG] = rowTag
        map[KEY_ANCHOR] = anchor
        map[KEY_NEXT_PAGE] = nextPage.toString()
        return map
    }

    abstract fun addAllItems(items: List<*>?)

    abstract fun getAllItems(): List<*>

    companion object {
        const val KEY_TAG = "tag"
        const val KEY_ANCHOR = "anchor"
        const val KEY_NEXT_PAGE = "next_page"
    }
}

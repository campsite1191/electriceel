package com.campsite1191.cove.browse.adapter.vineyard

import android.content.Context
import androidx.leanback.widget.Presenter
import com.campsite1191.cove.model.search.vineyard.Tag
import com.campsite1191.cove.presenter.vineyard.TagPresenter
import java.util.ArrayList

class TagAdapter : PaginationAdapter {
    constructor(context: Context, tag: String) : super(context, TagPresenter(), tag)

    constructor(context: Context, presenter: Presenter, tag: String) : super(context, presenter, tag)

    override fun addAllItems(items: List<*>?) {
        addPosts(items)
    }

    override fun getAllItems(): List<*> {
        val itemList = getItems()
        val tags = ArrayList<Tag>()
        for (i in itemList.indices) {
            val item = itemList[i]
            if (item is Tag) tags.add(item)
        }
        return tags
    }
}

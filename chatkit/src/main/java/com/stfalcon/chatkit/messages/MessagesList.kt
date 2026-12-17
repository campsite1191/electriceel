/*******************************************************************************
 * Copyright 2016 stfalcon.com
 * <p>
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 * <p>
 * http://www.apache.org/licenses/LICENSE-2.0
 * <p>
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 *******************************************************************************/

package com.stfalcon.chatkit.messages

import android.content.Context
import android.util.AttributeSet
import androidx.annotation.Nullable
import androidx.recyclerview.widget.DefaultItemAnimator
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.stfalcon.chatkit.commons.models.IMessage

/**
 * Component for displaying list of messages
 */
open class MessagesList @JvmOverloads constructor(
    context: Context,
    @Nullable attrs: AttributeSet? = null,
    defStyle: Int = 0
) : RecyclerView(context, attrs, defStyle) {

    private var messagesListStyle: MessagesListStyle? = null

    init {
        if (attrs != null) {
            parseStyle(context, attrs)
        }
    }

    /**
     * Don't use this method for setting your adapter, otherwise exception will by thrown.
     * Call [setAdapter] with [MessagesListAdapter] instead.
     */
    override fun setAdapter(adapter: RecyclerView.Adapter<*>?) {
        throw IllegalArgumentException("You can't set adapter to MessagesList. Use #setAdapter(MessagesListAdapter) instead.")
    }

    /**
     * Sets adapter for MessagesList
     *
     * @param adapter   Adapter. Must extend MessagesListAdapter
     * @param <MESSAGE> Message model class
     */
    fun <MESSAGE : IMessage> setAdapter(adapter: MessagesListAdapter<MESSAGE>) {
        setAdapter(adapter, true)
    }

    /**
     * Sets adapter for MessagesList
     *
     * @param adapter       Adapter. Must extend MessagesListAdapter
     * @param reverseLayout weather to use reverse layout for layout manager.
     * @param <MESSAGE>     Message model class
     */
    fun <MESSAGE : IMessage> setAdapter(
        adapter: MessagesListAdapter<MESSAGE>,
        reverseLayout: Boolean
    ) {
        val itemAnimator = DefaultItemAnimator()
        itemAnimator.supportsChangeAnimations = false

        val layoutManager = LinearLayoutManager(
            context,
            LinearLayoutManager.VERTICAL,
            reverseLayout
        )

        this.itemAnimator = itemAnimator
        this.layoutManager = layoutManager
        adapter.setLayoutManager(layoutManager)
        adapter.setStyle(messagesListStyle)

        addOnScrollListener(RecyclerScrollMoreListener(layoutManager, adapter))
        super.setAdapter(adapter)
    }

    private fun parseStyle(context: Context, attrs: AttributeSet?) {
        messagesListStyle = MessagesListStyle.parse(context, attrs)
    }
}

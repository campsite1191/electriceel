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

import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView

internal class RecyclerScrollMoreListener(
    layoutManager: LinearLayoutManager,
    private var loadMoreListener: OnLoadMoreListener?
) : RecyclerView.OnScrollListener() {

    private var currentPage = 0
    private var previousTotalItemCount = 0
    private var currentScrollPos = 0
    private var maxScrollPos = 0
    private var loading = true

    private val mLayoutManager: RecyclerView.LayoutManager = layoutManager

    // MOD: fully custom
    // Fix: lastVisibleItemPositions is wrong. Solution: remove it altogether.
    override fun onScrolled(view: RecyclerView, dx: Int, dy: Int) {
        val listener = loadMoreListener ?: return

        // MOD: throttle calls
        // Swallow scrolling up. Continue on scroll down.
        currentScrollPos += dy
        if (currentScrollPos <= maxScrollPos) {
            return
        }
        maxScrollPos += dy

        val totalItemCount = mLayoutManager.itemCount

        if (totalItemCount < previousTotalItemCount) {
            currentPage = 0
            previousTotalItemCount = totalItemCount
            if (totalItemCount == 0) {
                loading = true
            }
        }

        if (loading && totalItemCount > previousTotalItemCount) {
            loading = false
            previousTotalItemCount = totalItemCount
        }

        if (!loading) {
            currentPage++
            listener.onLoadMore(listener.getMessagesCount(), totalItemCount)
            loading = true
        }
    }

    interface OnLoadMoreListener {
        fun onLoadMore(page: Int, total: Int)

        fun getMessagesCount(): Int
    }
}

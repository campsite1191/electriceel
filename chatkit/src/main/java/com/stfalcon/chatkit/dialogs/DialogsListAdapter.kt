/******************************************************************************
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

package com.stfalcon.chatkit.dialogs

import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.util.TypedValue
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.annotation.LayoutRes
import androidx.annotation.Nullable
import androidx.recyclerview.widget.RecyclerView
import com.stfalcon.chatkit.R
import com.stfalcon.chatkit.commons.ImageLoader
import com.stfalcon.chatkit.commons.ViewHolder
import com.stfalcon.chatkit.commons.models.IDialog
import com.stfalcon.chatkit.commons.models.IMessage
import com.stfalcon.chatkit.utils.DateFormatter
import java.lang.reflect.Constructor
import java.util.Comparator
import java.util.Date

/**
 * Adapter for [DialogsList]
 */
open class DialogsListAdapter<DIALOG : IDialog<*>>(
    @LayoutRes private val itemLayoutId: Int,
    private val holderClass: Class<out BaseDialogViewHolder<*>>,
    private var imageLoader: ImageLoader?
) : RecyclerView.Adapter<DialogsListAdapter.BaseDialogViewHolder<*>>() {

    @JvmField
    protected var items: MutableList<DIALOG> = ArrayList()

    private var onDialogClickListener: OnDialogClickListener<DIALOG>? = null
    private var onDialogViewClickListener: OnDialogViewClickListener<DIALOG>? = null
    private var onLongItemClickListener: OnDialogLongClickListener<DIALOG>? = null
    private var onDialogViewLongClickListener: OnDialogViewLongClickListener<DIALOG>? = null
    private var dialogStyle: DialogListStyle? = null
    private var datesFormatter: DateFormatter.Formatter? = null

    /**
     * For default list item layout and view holder
     *
     * @param imageLoader image loading method
     */
    @Suppress("UNCHECKED_CAST")
    constructor(imageLoader: ImageLoader?) : this(
        R.layout.item_dialog,
        DialogViewHolder::class.java as Class<out BaseDialogViewHolder<*>>,
        imageLoader
    )

    /**
     * For custom list item layout and default view holder
     *
     * @param itemLayoutId custom list item resource id
     * @param imageLoader  image loading method
     */
    @Suppress("UNCHECKED_CAST")
    constructor(@LayoutRes itemLayoutId: Int, imageLoader: ImageLoader?) : this(
        itemLayoutId,
        DialogViewHolder::class.java as Class<out BaseDialogViewHolder<*>>,
        imageLoader
    )

    @Suppress("UNCHECKED_CAST")
    override fun onBindViewHolder(holder: BaseDialogViewHolder<*>, position: Int) {
        val typedHolder = holder as BaseDialogViewHolder<DIALOG>
        typedHolder.configure(
            imageLoader,
            onDialogClickListener,
            onDialogViewClickListener,
            onLongItemClickListener,
            onDialogViewLongClickListener,
            datesFormatter
        )
        typedHolder.onBind(items[position])
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): BaseDialogViewHolder<*> {
        val v = LayoutInflater.from(parent.context).inflate(itemLayoutId, parent, false)
        // create view holder by reflection
        return try {
            val constructor: Constructor<out BaseDialogViewHolder<*>> =
                holderClass.getDeclaredConstructor(View::class.java)
            constructor.isAccessible = true
            val baseDialogViewHolder = constructor.newInstance(v)
            if (baseDialogViewHolder is DialogViewHolder<*>) {
                baseDialogViewHolder.applyDialogStyle(dialogStyle)
            }
            baseDialogViewHolder
        } catch (e: Exception) {
            e.printStackTrace()
            throw IllegalStateException("Unable to create dialog ViewHolder", e)
        }
    }

    /**
     * @return size of dialogs list
     */
    override fun getItemCount(): Int = items.size

    /**
     * remove item with id
     *
     * @param id dialog i
     */
    fun deleteById(id: String?) {
        var i = 0
        while (i < items.size) {
            if (items[i].id == id) {
                items.removeAt(i)
                notifyItemRemoved(i)
            }
            i++
        }
    }

    /**
     * Returns `true` if, and only if, dialogs count in adapter is non-zero.
     *
     * @return `true` if size is 0, otherwise `false`
     */
    fun isEmpty(): Boolean = items.isEmpty()

    /**
     * clear dialogs list
     */
    fun clear() {
        items.clear()
        notifyDataSetChanged()
    }

    /**
     * Set dialogs list
     *
     * @param items dialogs list
     */
    @Suppress("UNCHECKED_CAST")
    fun setItems(items: List<DIALOG>) {
        this.items = items as MutableList<DIALOG>
        notifyDataSetChanged()
    }

    /**
     * Add dialogs items
     *
     * @param newItems new dialogs list
     */
    fun addItems(newItems: List<DIALOG>?) {
        if (newItems != null) {
            val curSize = items.size
            items.addAll(newItems)
            notifyItemRangeInserted(curSize, items.size)
        }
    }

    /**
     * Add dialog to the end of dialogs list
     *
     * @param dialog dialog item
     */
    fun addItem(dialog: DIALOG) {
        items.add(dialog)
        notifyItemInserted(items.size - 1)
    }

    /**
     * Add dialog to dialogs list
     *
     * @param dialog   dialog item
     * @param position position in dialogs list
     */
    fun addItem(position: Int, dialog: DIALOG) {
        items.add(position, dialog)
        notifyItemInserted(position)
    }

    /**
     * Move an item
     *
     * @param fromPosition the actual position of the item
     * @param toPosition   the new position of the item
     */
    fun moveItem(fromPosition: Int, toPosition: Int) {
        val dialog = items.removeAt(fromPosition)
        items.add(toPosition, dialog)
        notifyItemMoved(fromPosition, toPosition)
    }

    /**
     * Update dialog by position in dialogs list
     *
     * @param position position in dialogs list
     * @param item     new dialog item
     */
    fun updateItem(position: Int, item: DIALOG) {
        items[position] = item
        notifyItemChanged(position)
    }

    /**
     * Update dialog by dialog id
     *
     * @param item new dialog item
     */
    fun updateItemById(item: DIALOG) {
        for (i in items.indices) {
            if (items[i].id == item.id) {
                items[i] = item
                notifyItemChanged(i)
                break
            }
        }
    }

    /**
     * Upsert dialog in dialogs list or add it to then end of dialogs list
     *
     * @param item dialog item
     */
    fun upsertItem(item: DIALOG) {
        var updated = false
        for (i in items.indices) {
            if (items[i].id == item.id) {
                items[i] = item
                notifyItemChanged(i)
                updated = true
                break
            }
        }
        if (!updated) {
            addItem(item)
        }
    }

    /**
     * Find an item by its id
     *
     * @param id the wanted item's id
     * @return the found item, or null
     */
    @Nullable
    fun getItemById(id: String?): DIALOG? {
        for (item in items) {
            val itemId = item.id
            if (itemId == null && id == null) {
                return item
            } else if (itemId != null && itemId == id) {
                return item
            }
        }
        return null
    }

    /**
     * Update last message in dialog and swap item to top of list.
     *
     * @param dialogId Dialog ID
     * @param message  New message
     * @return false if dialog doesn't exist.
     */
    @Suppress("UNCHECKED_CAST")
    fun updateDialogWithMessage(dialogId: String?, message: IMessage): Boolean {
        var dialogExist = false
        for (i in items.indices) {
            if (items[i].id == dialogId) {
                (items[i] as IDialog<IMessage>).lastMessage = message
                notifyItemChanged(i)
                if (i != 0) {
                    val item = items.removeAt(i)
                    items.add(0, item)
                    notifyItemMoved(i, 0)
                }
                dialogExist = true
                break
            }
        }
        return dialogExist
    }

    /**
     * Sort dialog by last message date
     */
    fun sortByLastMessageDate() {
        items.sortWith(Comparator { o1, o2 ->
            val first = o1.lastMessage?.createdAt
            val second = o2.lastMessage?.createdAt
            when {
                first == null && second == null -> 0
                first == null -> 1
                second == null -> -1
                first.after(second) -> -1
                first.before(second) -> 1
                else -> 0
            }
        })
        notifyDataSetChanged()
    }

    /**
     * Sort items with rules of comparator
     *
     * @param comparator Comparator
     */
    fun sort(comparator: Comparator<DIALOG>) {
        items.sortWith(comparator)
        notifyDataSetChanged()
    }

    /**
     * @return registered image loader
     */
    fun getImageLoader(): ImageLoader? = imageLoader

    /**
     * Register a callback to be invoked when image need to load.
     *
     * @param imageLoader image loading method
     */
    fun setImageLoader(imageLoader: ImageLoader?) {
        this.imageLoader = imageLoader
    }

    /**
     * @return the item click callback.
     */
    fun getOnDialogClickListener(): OnDialogClickListener<DIALOG>? = onDialogClickListener

    /**
     * Register a callback to be invoked when item is clicked.
     *
     * @param onDialogClickListener on click item callback
     */
    fun setOnDialogClickListener(onDialogClickListener: OnDialogClickListener<DIALOG>?) {
        this.onDialogClickListener = onDialogClickListener
    }

    /**
     * @return the view click callback.
     */
    fun getOnDialogViewClickListener(): OnDialogViewClickListener<DIALOG>? = onDialogViewClickListener

    /**
     * Register a callback to be invoked when dialog view is clicked.
     *
     * @param clickListener on click item callback
     */
    fun setOnDialogViewClickListener(clickListener: OnDialogViewClickListener<DIALOG>?) {
        this.onDialogViewClickListener = clickListener
    }

    /**
     * @return on long click item callback
     */
    fun getOnLongItemClickListener(): OnDialogLongClickListener<DIALOG>? = onLongItemClickListener

    /**
     * Register a callback to be invoked when item is long clicked.
     *
     * @param onLongItemClickListener on long click item callback
     */
    fun setOnDialogLongClickListener(onLongItemClickListener: OnDialogLongClickListener<DIALOG>?) {
        this.onLongItemClickListener = onLongItemClickListener
    }

    /**
     * @return on view long click callback
     */
    fun getOnDialogViewLongClickListener(): OnDialogViewLongClickListener<DIALOG>? =
        onDialogViewLongClickListener

    /**
     * Register a callback to be invoked when item view is long clicked.
     *
     * @param clickListener on long click item callback
     */
    fun setOnDialogViewLongClickListener(clickListener: OnDialogViewLongClickListener<DIALOG>?) {
        this.onDialogViewLongClickListener = clickListener
    }

    /**
     * Sets custom [DateFormatter.Formatter] for text representation of last message date.
     */
    fun setDatesFormatter(datesFormatter: DateFormatter.Formatter?) {
        this.datesFormatter = datesFormatter
    }

    // TODO ability to set style programmatically
    internal fun setStyle(dialogStyle: DialogListStyle?) {
        this.dialogStyle = dialogStyle
    }

    /**
     * @return the position of a dialog in the dialogs list.
     */
    fun getDialogPosition(dialog: DIALOG): Int = items.indexOf(dialog)

    /*
     * LISTENERS
     */
    fun interface OnDialogClickListener<DIALOG : IDialog<*>> {
        fun onDialogClick(dialog: DIALOG)
    }

    fun interface OnDialogViewClickListener<DIALOG : IDialog<*>> {
        fun onDialogViewClick(view: View, dialog: DIALOG)
    }

    fun interface OnDialogLongClickListener<DIALOG : IDialog<*>> {
        fun onDialogLongClick(dialog: DIALOG)
    }

    fun interface OnDialogViewLongClickListener<DIALOG : IDialog<*>> {
        fun onDialogViewLongClick(view: View, dialog: DIALOG)
    }

    /*
     * HOLDERS
     */
    abstract class BaseDialogViewHolder<DIALOG : IDialog<*>>(itemView: View) :
        ViewHolder<DIALOG>(itemView) {

        @JvmField
        protected var imageLoader: ImageLoader? = null

        @JvmField
        protected var onDialogClickListener: OnDialogClickListener<DIALOG>? = null

        @JvmField
        protected var onLongItemClickListener: OnDialogLongClickListener<DIALOG>? = null

        @JvmField
        protected var onDialogViewClickListener: OnDialogViewClickListener<DIALOG>? = null

        @JvmField
        protected var onDialogViewLongClickListener: OnDialogViewLongClickListener<DIALOG>? = null

        @JvmField
        protected var datesFormatter: DateFormatter.Formatter? = null

        internal fun setImageLoader(imageLoader: ImageLoader?) {
            this.imageLoader = imageLoader
        }

        protected open fun setOnDialogClickListener(onDialogClickListener: OnDialogClickListener<DIALOG>?) {
            this.onDialogClickListener = onDialogClickListener
        }

        protected open fun setOnDialogViewClickListener(
            onDialogViewClickListener: OnDialogViewClickListener<DIALOG>?
        ) {
            this.onDialogViewClickListener = onDialogViewClickListener
        }

        protected open fun setOnLongItemClickListener(
            onLongItemClickListener: OnDialogLongClickListener<DIALOG>?
        ) {
            this.onLongItemClickListener = onLongItemClickListener
        }

        protected open fun setOnDialogViewLongClickListener(
            onDialogViewLongClickListener: OnDialogViewLongClickListener<DIALOG>?
        ) {
            this.onDialogViewLongClickListener = onDialogViewLongClickListener
        }

        open fun setDatesFormatter(dateHeadersFormatter: DateFormatter.Formatter?) {
            this.datesFormatter = dateHeadersFormatter
        }

        internal fun configure(
            imageLoader: ImageLoader?,
            onDialogClickListener: OnDialogClickListener<DIALOG>?,
            onDialogViewClickListener: OnDialogViewClickListener<DIALOG>?,
            onLongItemClickListener: OnDialogLongClickListener<DIALOG>?,
            onDialogViewLongClickListener: OnDialogViewLongClickListener<DIALOG>?,
            datesFormatter: DateFormatter.Formatter?
        ) {
            setImageLoader(imageLoader)
            setOnDialogClickListener(onDialogClickListener)
            setOnDialogViewClickListener(onDialogViewClickListener)
            setOnLongItemClickListener(onLongItemClickListener)
            setOnDialogViewLongClickListener(onDialogViewLongClickListener)
            setDatesFormatter(datesFormatter)
        }
    }

    open class DialogViewHolder<DIALOG : IDialog<*>>(itemView: View) :
        BaseDialogViewHolder<DIALOG>(itemView) {

        @JvmField
        protected var dialogStyle: DialogListStyle? = null

        @JvmField
        protected var container: ViewGroup? = null

        @JvmField
        protected var root: ViewGroup? = null

        @JvmField
        protected var tvName: TextView? = null

        @JvmField
        protected var tvDate: TextView? = null

        @JvmField
        protected var ivAvatar: ImageView? = null

        @JvmField
        protected var ivLastMessageUser: ImageView? = null

        @JvmField
        protected var tvLastMessage: TextView? = null

        @JvmField
        protected var tvBubble: TextView? = null

        @JvmField
        protected var dividerContainer: ViewGroup? = null

        @JvmField
        protected var divider: View? = null

        init {
            root = itemView.findViewById(R.id.dialogRootLayout)
            container = itemView.findViewById(R.id.dialogContainer)
            tvName = itemView.findViewById(R.id.dialogName)
            tvDate = itemView.findViewById(R.id.dialogDate)
            tvLastMessage = itemView.findViewById(R.id.dialogLastMessage)
            tvBubble = itemView.findViewById(R.id.dialogUnreadBubble)
            ivLastMessageUser = itemView.findViewById(R.id.dialogLastMessageUserAvatar)
            ivAvatar = itemView.findViewById(R.id.dialogAvatar)
            dividerContainer = itemView.findViewById(R.id.dialogDividerContainer)
            divider = itemView.findViewById(R.id.dialogDivider)
        }

        private fun applyStyle() {
            val style = dialogStyle ?: return

            // Texts
            tvName?.setTextSize(TypedValue.COMPLEX_UNIT_PX, style.getDialogTitleTextSize().toFloat())
            tvLastMessage?.setTextSize(
                TypedValue.COMPLEX_UNIT_PX,
                style.getDialogMessageTextSize().toFloat()
            )
            tvDate?.setTextSize(TypedValue.COMPLEX_UNIT_PX, style.getDialogDateSize().toFloat())

            // Divider
            divider?.setBackgroundColor(style.getDialogDividerColor())
            dividerContainer?.setPadding(
                style.getDialogDividerLeftPadding(),
                0,
                style.getDialogDividerRightPadding(),
                0
            )

            // Avatar
            ivAvatar?.layoutParams?.let {
                it.width = style.getDialogAvatarWidth()
                it.height = style.getDialogAvatarHeight()
            }

            // Last message user avatar
            ivLastMessageUser?.layoutParams?.let {
                it.width = style.getDialogMessageAvatarWidth()
                it.height = style.getDialogMessageAvatarHeight()
            }

            // Unread bubble
            tvBubble?.let { bubble ->
                val bgShape = bubble.background as? GradientDrawable
                bgShape?.setColor(style.getDialogUnreadBubbleBackgroundColor())
                bubble.visibility = if (style.isDialogDividerEnabled()) View.VISIBLE else View.GONE
                bubble.setTextSize(
                    TypedValue.COMPLEX_UNIT_PX,
                    style.getDialogUnreadBubbleTextSize().toFloat()
                )
                bubble.setTextColor(style.getDialogUnreadBubbleTextColor())
                bubble.setTypeface(bubble.typeface, style.getDialogUnreadBubbleTextStyle())
            }
        }

        private fun applyDefaultStyle() {
            val style = dialogStyle ?: return

            root?.setBackgroundColor(style.getDialogItemBackground())
            tvName?.let {
                it.setTextColor(style.getDialogTitleTextColor())
                it.setTypeface(Typeface.DEFAULT, style.getDialogTitleTextStyle())
            }
            tvDate?.let {
                it.setTextColor(style.getDialogDateColor())
                it.setTypeface(Typeface.DEFAULT, style.getDialogDateStyle())
            }
            tvLastMessage?.let {
                it.setTextColor(style.getDialogMessageTextColor())
                it.setTypeface(Typeface.DEFAULT, style.getDialogMessageTextStyle())
            }
        }

        private fun applyUnreadStyle() {
            val style = dialogStyle ?: return

            root?.setBackgroundColor(style.getDialogUnreadItemBackground())
            tvName?.let {
                it.setTextColor(style.getDialogUnreadTitleTextColor())
                it.setTypeface(Typeface.DEFAULT, style.getDialogUnreadTitleTextStyle())
            }
            tvDate?.let {
                it.setTextColor(style.getDialogUnreadDateColor())
                it.setTypeface(Typeface.DEFAULT, style.getDialogUnreadDateStyle())
            }
            tvLastMessage?.let {
                it.setTextColor(style.getDialogUnreadMessageTextColor())
                it.setTypeface(Typeface.DEFAULT, style.getDialogUnreadMessageTextStyle())
            }
        }

        override fun onBind(dialog: DIALOG) {
            if (dialog.unreadCount > 0) {
                applyUnreadStyle()
            } else {
                applyDefaultStyle()
            }

            // Set Name
            tvName?.setText(dialog.dialogName)

            // Set Date
            val lastMessage = dialog.lastMessage
            if (lastMessage != null) {
                val lastMessageDate = lastMessage.createdAt
                var formattedDate: String? = null
                if (datesFormatter != null) formattedDate = datesFormatter?.format(lastMessageDate)
                tvDate?.setText(
                    formattedDate ?: getDateString(lastMessageDate)
                )
            } else {
                tvDate?.setText(null)
            }

            // Set Dialog avatar
            if (imageLoader != null) {
                ivAvatar?.let { imageLoader?.loadImage(it, dialog.dialogPhoto, null) }
            }

            // Set Last message user avatar with check if there is last message
            if (imageLoader != null && lastMessage != null) {
                ivLastMessageUser?.let {
                    imageLoader?.loadImage(it, lastMessage.user?.avatar, null)
                }
            }
            val avatarEnabled = dialogStyle?.isDialogMessageAvatarEnabled() == true &&
                dialog.users.size > 1 &&
                lastMessage != null
            ivLastMessageUser?.visibility = if (avatarEnabled) View.VISIBLE else View.GONE

            // Set Last message text
            tvLastMessage?.setText(lastMessage?.text)

            // Set Unread message count bubble
            tvBubble?.text = dialog.unreadCount.toString()
            val bubbleVisible = dialogStyle?.isDialogUnreadBubbleEnabled() == true &&
                dialog.unreadCount > 0
            tvBubble?.visibility = if (bubbleVisible) View.VISIBLE else View.GONE

            container?.setOnClickListener { view ->
                onDialogClickListener?.onDialogClick(dialog)
                onDialogViewClickListener?.onDialogViewClick(view, dialog)
            }

            container?.setOnLongClickListener { view ->
                onLongItemClickListener?.onDialogLongClick(dialog)
                onDialogViewLongClickListener?.onDialogViewLongClick(view, dialog)
                onLongItemClickListener != null || onDialogViewLongClickListener != null
            }
        }

        protected open fun getDateString(date: Date?): String =
            DateFormatter.format(date, DateFormatter.Template.TIME)

        protected open fun getDialogStyle(): DialogListStyle? = dialogStyle

        protected open fun setDialogStyle(dialogStyle: DialogListStyle?) {
            this.dialogStyle = dialogStyle
            applyStyle()
        }

        internal fun applyDialogStyle(dialogStyle: DialogListStyle?) {
            setDialogStyle(dialogStyle)
        }
    }
}

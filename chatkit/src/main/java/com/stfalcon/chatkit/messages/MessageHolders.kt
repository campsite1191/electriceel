package com.stfalcon.chatkit.messages

import android.annotation.SuppressLint
import android.text.Spannable
import android.text.method.LinkMovementMethod
import android.util.SparseArray
import android.util.TypedValue
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.RelativeLayout
import android.widget.TextView
import androidx.annotation.LayoutRes
import androidx.core.view.ViewCompat
import com.stfalcon.chatkit.R
import com.stfalcon.chatkit.commons.ImageLoader
import com.stfalcon.chatkit.commons.ViewHolder
import com.stfalcon.chatkit.commons.models.IMessage
import com.stfalcon.chatkit.commons.models.MessageContentType
import com.stfalcon.chatkit.utils.DateFormatter
import com.stfalcon.chatkit.utils.RoundedImageView
import java.lang.reflect.Constructor
import java.util.Date
import kotlin.math.abs

/*
 * Created by troy379 on 31.03.17.
 */
open class MessageHolders {

    private var dateHeaderHolder: Class<out ViewHolder<Date>> = DefaultDateHeaderViewHolder::class.java
    private var stringHeaderHolder: Class<out ViewHolder<String>> = DefaultStringHeaderViewHolder::class.java
    private var dateHeaderLayout: Int = R.layout.item_date_header

    private var incomingTextConfig = HolderConfig(
        DefaultIncomingTextMessageViewHolder::class.java,
        R.layout.item_incoming_text_message
    )
    private var outcomingTextConfig = HolderConfig(
        DefaultOutcomingTextMessageViewHolder::class.java,
        R.layout.item_outcoming_text_message
    )
    private var incomingImageConfig = HolderConfig(
        DefaultIncomingImageMessageViewHolder::class.java,
        R.layout.item_incoming_image_message
    )
    private var outcomingImageConfig = HolderConfig(
        DefaultOutcomingImageMessageViewHolder::class.java,
        R.layout.item_outcoming_image_message
    )

    private val customContentTypes = ArrayList<ContentTypeConfig>()
    private var contentChecker: ContentChecker<IMessage>? = null

    /**
     * Sets both of custom view holder class and layout resource for incoming text message.
     */
    open fun setIncomingTextConfig(
        holder: Class<out BaseMessageViewHolder<out IMessage>>,
        @LayoutRes layout: Int
    ): MessageHolders {
        this.incomingTextConfig.holder = holder
        this.incomingTextConfig.layout = layout
        return this
    }

    /**
     * Sets both of custom view holder class and layout resource for incoming text message.
     */
    open fun setIncomingTextConfig(
        holder: Class<out BaseMessageViewHolder<out IMessage>>,
        @LayoutRes layout: Int,
        payload: Any?
    ): MessageHolders {
        this.incomingTextConfig.holder = holder
        this.incomingTextConfig.layout = layout
        this.incomingTextConfig.payload = payload
        return this
    }

    /**
     * Sets custom view holder class for incoming text message.
     */
    open fun setIncomingTextHolder(holder: Class<out BaseMessageViewHolder<out IMessage>>): MessageHolders {
        this.incomingTextConfig.holder = holder
        return this
    }

    /**
     * Sets custom view holder class for incoming text message.
     */
    open fun setIncomingTextHolder(
        holder: Class<out BaseMessageViewHolder<out IMessage>>,
        payload: Any?
    ): MessageHolders {
        this.incomingTextConfig.holder = holder
        this.incomingTextConfig.payload = payload
        return this
    }

    /**
     * Sets custom layout resource for incoming text message.
     */
    open fun setIncomingTextLayout(@LayoutRes layout: Int): MessageHolders {
        this.incomingTextConfig.layout = layout
        return this
    }

    /**
     * Sets custom layout resource for incoming text message.
     */
    open fun setIncomingTextLayout(@LayoutRes layout: Int, payload: Any?): MessageHolders {
        this.incomingTextConfig.layout = layout
        this.incomingTextConfig.payload = payload
        return this
    }

    /**
     * Sets both of custom view holder class and layout resource for outcoming text message.
     */
    open fun setOutcomingTextConfig(
        holder: Class<out BaseMessageViewHolder<out IMessage>>,
        @LayoutRes layout: Int
    ): MessageHolders {
        this.outcomingTextConfig.holder = holder
        this.outcomingTextConfig.layout = layout
        return this
    }

    /**
     * Sets both of custom view holder class and layout resource for outcoming text message.
     */
    open fun setOutcomingTextConfig(
        holder: Class<out BaseMessageViewHolder<out IMessage>>,
        @LayoutRes layout: Int,
        payload: Any?
    ): MessageHolders {
        this.outcomingTextConfig.holder = holder
        this.outcomingTextConfig.layout = layout
        this.outcomingTextConfig.payload = payload
        return this
    }

    /**
     * Sets custom view holder class for outcoming text message.
     */
    open fun setOutcomingTextHolder(holder: Class<out BaseMessageViewHolder<out IMessage>>): MessageHolders {
        this.outcomingTextConfig.holder = holder
        return this
    }

    /**
     * Sets custom view holder class for outcoming text message.
     */
    open fun setOutcomingTextHolder(
        holder: Class<out BaseMessageViewHolder<out IMessage>>,
        payload: Any?
    ): MessageHolders {
        this.outcomingTextConfig.holder = holder
        this.outcomingTextConfig.payload = payload
        return this
    }

    /**
     * Sets custom layout resource for outcoming text message.
     */
    open fun setOutcomingTextLayout(@LayoutRes layout: Int): MessageHolders {
        this.outcomingTextConfig.layout = layout
        return this
    }

    /**
     * Sets custom layout resource for outcoming text message.
     */
    open fun setOutcomingTextLayout(@LayoutRes layout: Int, payload: Any?): MessageHolders {
        this.outcomingTextConfig.layout = layout
        this.outcomingTextConfig.payload = payload
        return this
    }

    /**
     * Sets both of custom view holder class and layout resource for incoming image message.
     */
    open fun setIncomingImageConfig(
        holder: Class<out BaseMessageViewHolder<out MessageContentType.Image>>,
        @LayoutRes layout: Int
    ): MessageHolders {
        this.incomingImageConfig.holder = holder
        this.incomingImageConfig.layout = layout
        return this
    }

    /**
     * Sets both of custom view holder class and layout resource for incoming image message.
     */
    open fun setIncomingImageConfig(
        holder: Class<out BaseMessageViewHolder<out MessageContentType.Image>>,
        @LayoutRes layout: Int,
        payload: Any?
    ): MessageHolders {
        this.incomingImageConfig.holder = holder
        this.incomingImageConfig.layout = layout
        this.incomingImageConfig.payload = payload
        return this
    }

    /**
     * Sets custom view holder class for incoming image message.
     */
    open fun setIncomingImageHolder(
        holder: Class<out BaseMessageViewHolder<out MessageContentType.Image>>
    ): MessageHolders {
        this.incomingImageConfig.holder = holder
        return this
    }

    /**
     * Sets custom view holder class for incoming image message.
     */
    open fun setIncomingImageHolder(
        holder: Class<out BaseMessageViewHolder<out MessageContentType.Image>>,
        payload: Any?
    ): MessageHolders {
        this.incomingImageConfig.holder = holder
        this.incomingImageConfig.payload = payload
        return this
    }

    /**
     * Sets custom layout resource for incoming image message.
     */
    open fun setIncomingImageLayout(@LayoutRes layout: Int): MessageHolders {
        this.incomingImageConfig.layout = layout
        return this
    }

    /**
     * Sets custom layout resource for incoming image message.
     */
    open fun setIncomingImageLayout(@LayoutRes layout: Int, payload: Any?): MessageHolders {
        this.incomingImageConfig.layout = layout
        this.incomingImageConfig.payload = payload
        return this
    }

    /**
     * Sets both of custom view holder class and layout resource for outcoming image message.
     */
    open fun setOutcomingImageConfig(
        holder: Class<out BaseMessageViewHolder<out MessageContentType.Image>>,
        @LayoutRes layout: Int
    ): MessageHolders {
        this.outcomingImageConfig.holder = holder
        this.outcomingImageConfig.layout = layout
        return this
    }

    /**
     * Sets both of custom view holder class and layout resource for outcoming image message.
     */
    open fun setOutcomingImageConfig(
        holder: Class<out BaseMessageViewHolder<out MessageContentType.Image>>,
        @LayoutRes layout: Int,
        payload: Any?
    ): MessageHolders {
        this.outcomingImageConfig.holder = holder
        this.outcomingImageConfig.layout = layout
        this.outcomingImageConfig.payload = payload
        return this
    }

    /**
     * Sets custom view holder class for outcoming image message.
     */
    open fun setOutcomingImageHolder(
        holder: Class<out BaseMessageViewHolder<out MessageContentType.Image>>
    ): MessageHolders {
        this.outcomingImageConfig.holder = holder
        return this
    }

    /**
     * Sets custom view holder class for outcoming image message.
     */
    open fun setOutcomingImageHolder(
        holder: Class<out BaseMessageViewHolder<out MessageContentType.Image>>,
        payload: Any?
    ): MessageHolders {
        this.outcomingImageConfig.holder = holder
        this.outcomingImageConfig.payload = payload
        return this
    }

    /**
     * Sets custom layout resource for outcoming image message.
     */
    open fun setOutcomingImageLayout(@LayoutRes layout: Int): MessageHolders {
        this.outcomingImageConfig.layout = layout
        return this
    }

    /**
     * Sets custom layout resource for outcoming image message.
     */
    open fun setOutcomingImageLayout(@LayoutRes layout: Int, payload: Any?): MessageHolders {
        this.outcomingImageConfig.layout = layout
        this.outcomingImageConfig.payload = payload
        return this
    }

    /**
     * Sets both of custom view holder class and layout resource for date header.
     */
    open fun setDateHeaderConfig(
        holder: Class<out ViewHolder<Date>>,
        @LayoutRes layout: Int
    ): MessageHolders {
        this.dateHeaderHolder = holder
        this.dateHeaderLayout = layout
        return this
    }

    /**
     * Sets custom view holder class for date header.
     */
    open fun setDateHeaderHolder(holder: Class<out ViewHolder<Date>>): MessageHolders {
        this.dateHeaderHolder = holder
        return this
    }

    /**
     * Sets custom layout resource for date header.
     */
    open fun setDateHeaderLayout(@LayoutRes layout: Int): MessageHolders {
        this.dateHeaderLayout = layout
        return this
    }

    /**
     * Registers custom content type (e.g. multimedia, events etc.)
     */
    open fun <TYPE : MessageContentType> registerContentType(
        type: Byte,
        holder: Class<out BaseMessageViewHolder<TYPE>>,
        @LayoutRes incomingLayout: Int,
        @LayoutRes outcomingLayout: Int,
        contentChecker: ContentChecker<TYPE>
    ): MessageHolders {
        return registerContentType(
            type,
            holder,
            incomingLayout,
            holder,
            outcomingLayout,
            contentChecker
        )
    }

    /**
     * Registers custom content type (e.g. multimedia, events etc.)
     */
    open fun <TYPE : MessageContentType> registerContentType(
        type: Byte,
        incomingHolder: Class<out BaseMessageViewHolder<TYPE>>,
        @LayoutRes incomingLayout: Int,
        outcomingHolder: Class<out BaseMessageViewHolder<TYPE>>,
        @LayoutRes outcomingLayout: Int,
        contentChecker: ContentChecker<TYPE>
    ): MessageHolders {
        if (type == 0.toByte()) {
            throw IllegalArgumentException("content type must be greater or less than '0'!")
        }

        @Suppress("UNCHECKED_CAST")
        customContentTypes.add(
            ContentTypeConfig(
                type,
                HolderConfig(incomingHolder, incomingLayout),
                HolderConfig(outcomingHolder, outcomingLayout)
            )
        )
        @Suppress("UNCHECKED_CAST")
        this.contentChecker = contentChecker as ContentChecker<IMessage>
        return this
    }

    /**
     * Registers custom content type (e.g. multimedia, events etc.)
     */
    open fun <TYPE : MessageContentType> registerContentType(
        type: Byte,
        incomingHolder: Class<out BaseMessageViewHolder<TYPE>>,
        incomingPayload: Any?,
        @LayoutRes incomingLayout: Int,
        outcomingHolder: Class<out BaseMessageViewHolder<TYPE>>,
        outcomingPayload: Any?,
        @LayoutRes outcomingLayout: Int,
        contentChecker: ContentChecker<TYPE>
    ): MessageHolders {
        if (type == 0.toByte()) {
            throw IllegalArgumentException("content type must be greater or less than '0'!")
        }

        customContentTypes.add(
            ContentTypeConfig(
                type,
                HolderConfig(incomingHolder, incomingLayout, incomingPayload),
                HolderConfig(outcomingHolder, outcomingLayout, outcomingPayload)
            )
        )
        @Suppress("UNCHECKED_CAST")
        this.contentChecker = contentChecker as ContentChecker<IMessage>
        return this
    }

    /*
     * INTERFACES
     */

    /**
     * The interface, which contains logic for checking the availability of content.
     */
    fun interface ContentChecker<MESSAGE : IMessage> {
        /**
         * Checks the availability of content.
         *
         * @param message current message in list.
         * @param type    content type, for which content availability is determined.
         * @return weather the message has content for the current message.
         */
        fun hasContentFor(message: MESSAGE, type: Byte): Boolean
    }

    /*
     * PRIVATE METHODS
     */

    open fun getHolder(
        parent: ViewGroup,
        viewType: Int,
        messagesListStyle: MessagesListStyle?
    ): ViewHolder<*> {
        when (viewType) {
            VIEW_TYPE_DATE_HEADER ->
                return getHolder(parent, dateHeaderLayout, dateHeaderHolder, messagesListStyle, null)
            VIEW_TYPE_STRING_HEADER ->
                return getHolder(parent, dateHeaderLayout, stringHeaderHolder, messagesListStyle, null)
            VIEW_TYPE_TEXT_MESSAGE ->
                return getHolder(parent, incomingTextConfig, messagesListStyle)
            -VIEW_TYPE_TEXT_MESSAGE ->
                return getHolder(parent, outcomingTextConfig, messagesListStyle)
            VIEW_TYPE_IMAGE_MESSAGE ->
                return getHolder(parent, incomingImageConfig, messagesListStyle)
            -VIEW_TYPE_IMAGE_MESSAGE ->
                return getHolder(parent, outcomingImageConfig, messagesListStyle)
            else -> {
                for (typeConfig in customContentTypes) {
                    if (abs(typeConfig.type.toInt()) == abs(viewType)) {
                        return if (viewType > 0) {
                            getHolder(parent, typeConfig.incomingConfig, messagesListStyle)
                        } else {
                            getHolder(parent, typeConfig.outcomingConfig, messagesListStyle)
                        }
                    }
                }
            }
        }
        throw IllegalStateException("Wrong message view type. Please, report this issue on GitHub with full stacktrace in description.")
    }

    open fun bind(
        holder: ViewHolder<*>,
        item: Any?,
        isSelected: Boolean,
        imageLoader: ImageLoader?,
        onMessageClickListener: View.OnClickListener?,
        onMessageLongClickListener: View.OnLongClickListener?,
        onMessageFocusChangeListener: View.OnFocusChangeListener?,
        dateHeadersFormatter: DateFormatter.Formatter?,
        clickListenersArray: SparseArray<MessagesListAdapter.OnMessageViewClickListener<*>?>
    ) {
        if (item is IMessage) {
            val message = item
            (holder as BaseMessageViewHolder<*>).bindState(isSelected, imageLoader)
            holder.itemView.setOnLongClickListener(onMessageLongClickListener)
            holder.itemView.setOnClickListener(onMessageClickListener)
            holder.itemView.setOnFocusChangeListener(onMessageFocusChangeListener)

            for (i in 0 until clickListenersArray.size()) {
                val key = clickListenersArray.keyAt(i)
                val view = holder.itemView.findViewById<View>(key)
                if (view != null) {
                    val listener = clickListenersArray.get(key)
                        as? MessagesListAdapter.OnMessageViewClickListener<IMessage>
                    view.setOnClickListener { listener?.onMessageViewClick(view, message) }
                }
            }
        } else if (item is Date) {
            (holder as DefaultDateHeaderViewHolder).setDateHeadersFormatter(dateHeadersFormatter)
        }

        @Suppress("UNCHECKED_CAST")
        (holder as ViewHolder<Any?>).onBind(item)
    }

    open fun getViewType(item: Any?, senderId: String?): Int {
        var isOutcoming = false
        val viewType: Int

        if (item is IMessage) {
            val message = item
            isOutcoming = message.user?.id == senderId
            viewType = getContentViewType(message)
        } else if (item is String) {
            viewType = VIEW_TYPE_STRING_HEADER
        } else {
            viewType = VIEW_TYPE_DATE_HEADER
        }

        return if (isOutcoming) viewType * -1 else viewType
    }

    private fun getHolder(
        parent: ViewGroup,
        holderConfig: HolderConfig,
        style: MessagesListStyle?
    ): ViewHolder<*> {
        return getHolder(parent, holderConfig.layout, holderConfig.holder, style, holderConfig.payload)
    }

    private fun getHolder(
        parent: ViewGroup,
        @LayoutRes layout: Int,
        holderClass: Class<*>,
        style: MessagesListStyle?,
        payload: Any?
    ): ViewHolder<*> {
        val v = LayoutInflater.from(parent.context).inflate(layout, parent, false)
        try {
            var holder: ViewHolder<*>
            try {
                val constructor: Constructor<*> =
                    holderClass.getDeclaredConstructor(View::class.java, Any::class.java)
                constructor.isAccessible = true
                holder = constructor.newInstance(v, payload) as ViewHolder<*>
            } catch (e: NoSuchMethodException) {
                val constructor = holderClass.getDeclaredConstructor(View::class.java)
                constructor.isAccessible = true
                holder = constructor.newInstance(v) as ViewHolder<*>
            }
            if (holder is DefaultMessageViewHolder && style != null) {
                holder.applyStyle(style)
            }
            return holder
        } catch (e: Exception) {
            throw UnsupportedOperationException(
                "Somehow we couldn't create the ViewHolder for message. Please, report this issue on GitHub with full stacktrace in description.",
                e
            )
        }
    }

    private fun getContentViewType(message: IMessage): Int {
        if (message is MessageContentType.Image && message.imageUrl != null) {
            return VIEW_TYPE_IMAGE_MESSAGE
        }

        // other default types will be here

        if (message is MessageContentType) {
            for (i in customContentTypes.indices) {
                val config = customContentTypes[i]
                val checker = contentChecker
                    ?: throw IllegalArgumentException("ContentChecker cannot be null when using custom content types!")
                val hasContent = checker.hasContentFor(message, config.type)
                if (hasContent) return config.type.toInt()
            }
        }

        return VIEW_TYPE_TEXT_MESSAGE
    }

    /*
     * HOLDERS
     */

    /**
     * The base class for view holders for incoming and outcoming message.
     * You can extend it to create your own holder in conjuction with custom layout or even using default layout.
     */
    abstract class BaseMessageViewHolder<MESSAGE : IMessage> : ViewHolder<MESSAGE> {

        @JvmField
        protected var isSelected = false

        /**
         * For setting custom data to ViewHolder
         */
        @JvmField
        protected var payload: Any? = null

        /**
         * Callback for implementing images loading in message list
         */
        @JvmField
        protected var imageLoader: ImageLoader? = null

        @Deprecated("Use constructor with payload")
        constructor(itemView: View) : super(itemView)

        constructor(itemView: View, payload: Any?) : super(itemView) {
            this.payload = payload
        }

        internal fun bindState(selected: Boolean, loader: ImageLoader?) {
            isSelected = selected
            imageLoader = loader
        }

        /**
         * Returns whether is item selected
         *
         * @return weather is item selected.
         */
        open fun isSelected(): Boolean = isSelected

        /**
         * Returns weather is selection mode enabled
         *
         * @return weather is selection mode enabled.
         */
        open fun isSelectionModeEnabled(): Boolean = MessagesListAdapter.isSelectionModeEnabled

        /**
         * Getter for [imageLoader]
         *
         * @return image loader interface.
         */
        open fun getImageLoader(): ImageLoader? = imageLoader

        protected open fun configureLinksBehavior(text: TextView) {
            text.linksClickable = false
            text.movementMethod = object : LinkMovementMethod() {
                override fun onTouchEvent(widget: TextView, buffer: Spannable, event: MotionEvent): Boolean {
                    var result = false
                    if (!MessagesListAdapter.isSelectionModeEnabled) {
                        result = super.onTouchEvent(widget, buffer, event)
                    }
                    itemView.onTouchEvent(event)
                    return result
                }
            }
        }
    }

    /**
     * Default view holder implementation for incoming text message
     */
    open class IncomingTextMessageViewHolder<MESSAGE : IMessage> :
        BaseIncomingMessageViewHolder<MESSAGE> {

        @JvmField
        protected var bubble: ViewGroup? = null

        @JvmField
        protected var text: TextView? = null

        // See: item_incoming_text_message.xml
        @JvmField
        protected var wrapper: RelativeLayout? = null

        @Deprecated("Use constructor with payload")
        constructor(itemView: View) : super(itemView) {
            setup(itemView)
        }

        constructor(itemView: View, payload: Any?) : super(itemView, payload) {
            setup(itemView)
        }

        override fun onBind(message: MESSAGE) {
            super.onBind(message)
            bubble?.isSelected = isSelected()
            text?.setText(message.text)
        }

        @SuppressLint("WrongConstant")
        override fun applyStyle(style: MessagesListStyle) {
            super.applyStyle(style)
            bubble?.let { bubble ->
                bubble.setPadding(
                    style.getIncomingDefaultBubblePaddingLeft(),
                    style.getIncomingDefaultBubblePaddingTop(),
                    style.getIncomingDefaultBubblePaddingRight(),
                    style.getIncomingDefaultBubblePaddingBottom()
                )
                ViewCompat.setBackground(bubble, style.getIncomingBubbleDrawable())
            }

            text?.let { text ->
                text.setTextColor(style.getIncomingTextColor())
                text.setTextSize(TypedValue.COMPLEX_UNIT_PX, style.getIncomingTextSize().toFloat())
                text.setTypeface(text.typeface, style.getIncomingTextStyle())
                text.autoLinkMask = style.getTextAutoLinkMask()
                text.setLinkTextColor(style.getIncomingTextLinkColor())

                // Link configurator makes textView focusable.
                if (style.isMessageFocusable()) {
                    configureLinksBehavior(text)
                    wrapper?.isFocusable = true
                }
            }
        }

        private fun setup(itemView: View) {
            bubble = itemView.findViewById(R.id.bubble)
            text = itemView.findViewById(R.id.messageText)
            wrapper = itemView as RelativeLayout
        }
    }

    /**
     * Default view holder implementation for outcoming text message
     */
    open class OutcomingTextMessageViewHolder<MESSAGE : IMessage> :
        BaseOutcomingMessageViewHolder<MESSAGE> {

        @JvmField
        protected var bubble: ViewGroup? = null

        @JvmField
        protected var text: TextView? = null

        // See: item_outcoming_text_message.xml
        @JvmField
        protected var wrapper: RelativeLayout? = null

        @Deprecated("Use constructor with payload")
        constructor(itemView: View) : super(itemView) {
            setup(itemView)
        }

        constructor(itemView: View, payload: Any?) : super(itemView, payload) {
            setup(itemView)
        }

        override fun onBind(message: MESSAGE) {
            super.onBind(message)
            bubble?.isSelected = isSelected()
            text?.setText(message.text)
        }

        @SuppressLint("WrongConstant")
        final override fun applyStyle(style: MessagesListStyle) {
            super.applyStyle(style)
            bubble?.let { bubble ->
                bubble.setPadding(
                    style.getOutcomingDefaultBubblePaddingLeft(),
                    style.getOutcomingDefaultBubblePaddingTop(),
                    style.getOutcomingDefaultBubblePaddingRight(),
                    style.getOutcomingDefaultBubblePaddingBottom()
                )
                ViewCompat.setBackground(bubble, style.getOutcomingBubbleDrawable())
            }

            text?.let { text ->
                text.setTextColor(style.getOutcomingTextColor())
                text.setTextSize(TypedValue.COMPLEX_UNIT_PX, style.getOutcomingTextSize().toFloat())
                text.setTypeface(text.typeface, style.getOutcomingTextStyle())
                text.autoLinkMask = style.getTextAutoLinkMask()
                text.setLinkTextColor(style.getOutcomingTextLinkColor())

                // Link configurator makes textView focusable.
                if (style.isMessageFocusable()) {
                    configureLinksBehavior(text)
                    wrapper?.let { wrapper ->
                        wrapper.isFocusable = true
                        wrapper.isFocusableInTouchMode = true
                        wrapper.isClickable = true
                        wrapper.descendantFocusability = ViewGroup.FOCUS_BLOCK_DESCENDANTS
                        wrapper.requestFocus()
                    }
                }
            }
        }

        private fun setup(itemView: View) {
            bubble = itemView.findViewById(R.id.bubble)
            text = itemView.findViewById(R.id.messageText)
            wrapper = itemView as RelativeLayout
        }
    }

    /**
     * Default view holder implementation for incoming image message
     */
    open class IncomingImageMessageViewHolder<MESSAGE : MessageContentType.Image> :
        BaseIncomingMessageViewHolder<MESSAGE> {

        @JvmField
        protected var image: ImageView? = null

        @JvmField
        protected var imageOverlay: View? = null

        @Deprecated("Use constructor with payload")
        constructor(itemView: View) : super(itemView) {
            setup(itemView)
        }

        constructor(itemView: View, payload: Any?) : super(itemView, payload) {
            setup(itemView)
        }

        override fun onBind(message: MESSAGE) {
            super.onBind(message)
            val imageView = image
            if (imageView != null && imageLoader != null) {
                imageLoader?.loadImage(imageView, message.imageUrl, getPayloadForImageLoader(message))
            }

            imageOverlay?.isSelected = isSelected()
        }

        @SuppressLint("WrongConstant")
        final override fun applyStyle(style: MessagesListStyle) {
            super.applyStyle(style)
            time?.let { time ->
                time.setTextColor(style.getIncomingImageTimeTextColor())
                time.setTextSize(
                    TypedValue.COMPLEX_UNIT_PX,
                    style.getIncomingImageTimeTextSize().toFloat()
                )
                time.setTypeface(time.typeface, style.getIncomingImageTimeTextStyle())
            }

            imageOverlay?.let { overlay ->
                ViewCompat.setBackground(overlay, style.getIncomingImageOverlayDrawable())
            }
        }

        /**
         * Override this method to have ability to pass custom data in ImageLoader for loading image(not avatar).
         *
         * @param message Message with image
         */
        protected open fun getPayloadForImageLoader(message: MESSAGE): Any? {
            return null
        }

        private fun setup(itemView: View) {
            image = itemView.findViewById(R.id.image)
            imageOverlay = itemView.findViewById(R.id.imageOverlay)

            val imageView = image
            if (imageView is RoundedImageView) {
                imageView.setCorners(
                    R.dimen.message_bubble_corners_radius,
                    R.dimen.message_bubble_corners_radius,
                    R.dimen.message_bubble_corners_radius,
                    0
                )
            }
        }
    }

    /**
     * Default view holder implementation for outcoming image message
     */
    open class OutcomingImageMessageViewHolder<MESSAGE : MessageContentType.Image> :
        BaseOutcomingMessageViewHolder<MESSAGE> {

        @JvmField
        protected var image: ImageView? = null

        @JvmField
        protected var imageOverlay: View? = null

        @Deprecated("Use constructor with payload")
        constructor(itemView: View) : super(itemView) {
            setup(itemView)
        }

        constructor(itemView: View, payload: Any?) : super(itemView, payload) {
            setup(itemView)
        }

        override fun onBind(message: MESSAGE) {
            super.onBind(message)
            val imageView = image
            if (imageView != null && imageLoader != null) {
                imageLoader?.loadImage(imageView, message.imageUrl, getPayloadForImageLoader(message))
            }

            imageOverlay?.isSelected = isSelected()
        }

        @SuppressLint("WrongConstant")
        final override fun applyStyle(style: MessagesListStyle) {
            super.applyStyle(style)
            time?.let { time ->
                time.setTextColor(style.getOutcomingImageTimeTextColor())
                time.setTextSize(
                    TypedValue.COMPLEX_UNIT_PX,
                    style.getOutcomingImageTimeTextSize().toFloat()
                )
                time.setTypeface(time.typeface, style.getOutcomingImageTimeTextStyle())
            }

            imageOverlay?.let { overlay ->
                ViewCompat.setBackground(overlay, style.getOutcomingImageOverlayDrawable())
            }
        }

        /**
         * Override this method to have ability to pass custom data in ImageLoader for loading image(not avatar).
         *
         * @param message Message with image
         */
        protected open fun getPayloadForImageLoader(message: MESSAGE): Any? {
            return null
        }

        private fun setup(itemView: View) {
            image = itemView.findViewById(R.id.image)
            imageOverlay = itemView.findViewById(R.id.imageOverlay)

            val imageView = image
            if (imageView is RoundedImageView) {
                imageView.setCorners(
                    R.dimen.message_bubble_corners_radius,
                    R.dimen.message_bubble_corners_radius,
                    0,
                    R.dimen.message_bubble_corners_radius
                )
            }
        }
    }

    /**
     * Default view holder implementation for date header
     */
    open class DefaultDateHeaderViewHolder(itemView: View) :
        ViewHolder<Date>(itemView), DefaultMessageViewHolder {

        @JvmField
        protected var text: TextView? = itemView.findViewById(R.id.messageText)

        @JvmField
        protected var dateFormat: String? = null

        @JvmField
        protected var dateHeadersFormatter: DateFormatter.Formatter? = null

        override fun onBind(date: Date) {
            val textView = text ?: return
            var formattedDate: String? = null
            if (dateHeadersFormatter != null) formattedDate = dateHeadersFormatter?.format(date)
            textView.setText(
                formattedDate ?: DateFormatter.format(
                    date,
                    dateFormat ?: DateFormatter.Template.STRING_DAY_MONTH_YEAR.get()
                )
            )
        }

        @SuppressLint("WrongConstant")
        override fun applyStyle(style: MessagesListStyle) {
            text?.let { text ->
                text.setTextColor(style.getDateHeaderTextColor())
                text.setTextSize(TypedValue.COMPLEX_UNIT_PX, style.getDateHeaderTextSize().toFloat())
                text.setTypeface(text.typeface, style.getDateHeaderTextStyle())
                text.setPadding(
                    style.getDateHeaderPadding(),
                    style.getDateHeaderPadding(),
                    style.getDateHeaderPadding(),
                    style.getDateHeaderPadding()
                )
            }
            dateFormat = style.getDateHeaderFormat() ?: DateFormatter.Template.STRING_DAY_MONTH_YEAR.get()
        }

        internal fun setDateHeadersFormatter(formatter: DateFormatter.Formatter?) {
            dateHeadersFormatter = formatter
        }
    }

    open class DefaultStringHeaderViewHolder(itemView: View) :
        ViewHolder<String>(itemView), DefaultMessageViewHolder {

        @JvmField
        protected var text: TextView? = itemView.findViewById(R.id.messageText)

        override fun onBind(message: String) {
            text?.setText(message)
        }

        @SuppressLint("WrongConstant")
        override fun applyStyle(style: MessagesListStyle) {
            text?.let { text ->
                text.setTextColor(style.getDateHeaderTextColor())
                text.setTextSize(TypedValue.COMPLEX_UNIT_PX, style.getDateHeaderTextSize().toFloat())
                text.setTypeface(text.typeface, style.getDateHeaderTextStyle())
                text.setPadding(
                    style.getDateHeaderPadding(),
                    style.getDateHeaderPadding(),
                    style.getDateHeaderPadding(),
                    style.getDateHeaderPadding()
                )
            }
        }
    }

    /**
     * Base view holder for incoming message
     */
    abstract class BaseIncomingMessageViewHolder<MESSAGE : IMessage> :
        BaseMessageViewHolder<MESSAGE>, DefaultMessageViewHolder {

        @JvmField
        protected var time: TextView? = null

        @JvmField
        protected var userAvatar: ImageView? = null

        @Deprecated("Use constructor with payload")
        constructor(itemView: View) : super(itemView) {
            setup(itemView)
        }

        constructor(itemView: View, payload: Any?) : super(itemView, payload) {
            setup(itemView)
        }

        override fun onBind(message: MESSAGE) {
            time?.setText(DateFormatter.format(message.createdAt, DateFormatter.Template.TIME))

            userAvatar?.let { avatarView ->
                val avatar = message.user?.avatar
                val isAvatarExists = imageLoader != null && avatar != null && avatar.isNotEmpty()

                avatarView.visibility = if (isAvatarExists) View.VISIBLE else View.GONE
                if (isAvatarExists) {
                    imageLoader?.loadImage(avatarView, avatar, null)
                }
            }
        }

        @SuppressLint("WrongConstant")
        override fun applyStyle(style: MessagesListStyle) {
            time?.let { time ->
                time.visibility = if (style.showIncomingTime()) View.VISIBLE else View.GONE
                time.setTextColor(style.getIncomingTimeTextColor())
                time.setTextSize(TypedValue.COMPLEX_UNIT_PX, style.getIncomingTimeTextSize().toFloat())
                time.setTypeface(time.typeface, style.getIncomingTimeTextStyle())
            }

            userAvatar?.layoutParams?.let {
                it.width = style.getIncomingAvatarWidth()
                it.height = style.getIncomingAvatarHeight()
            }
        }

        private fun setup(itemView: View) {
            time = itemView.findViewById(R.id.messageTime)
            userAvatar = itemView.findViewById(R.id.messageUserAvatar)
        }
    }

    /**
     * Base view holder for outcoming message
     */
    abstract class BaseOutcomingMessageViewHolder<MESSAGE : IMessage> :
        BaseMessageViewHolder<MESSAGE>, DefaultMessageViewHolder {

        @JvmField
        protected var time: TextView? = null

        @Deprecated("Use constructor with payload")
        constructor(itemView: View) : super(itemView) {
            setup(itemView)
        }

        constructor(itemView: View, payload: Any?) : super(itemView, payload) {
            setup(itemView)
        }

        override fun onBind(message: MESSAGE) {
            time?.setText(DateFormatter.format(message.createdAt, DateFormatter.Template.TIME))
        }

        @SuppressLint("WrongConstant")
        override fun applyStyle(style: MessagesListStyle) {
            time?.let { time ->
                time.visibility = if (style.showOutcomingTime()) View.VISIBLE else View.GONE
                time.setTextColor(style.getOutcomingTimeTextColor())
                time.setTextSize(TypedValue.COMPLEX_UNIT_PX, style.getOutcomingTimeTextSize().toFloat())
                time.setTypeface(time.typeface, style.getOutcomingTimeTextStyle())
            }
        }

        private fun setup(itemView: View) {
            time = itemView.findViewById(R.id.messageTime)
        }
    }

    /*
     * DEFAULTS
     */

    interface DefaultMessageViewHolder {
        fun applyStyle(style: MessagesListStyle)
    }

    private class DefaultIncomingTextMessageViewHolder(itemView: View) :
        IncomingTextMessageViewHolder<IMessage>(itemView, null)

    private class DefaultOutcomingTextMessageViewHolder(itemView: View) :
        OutcomingTextMessageViewHolder<IMessage>(itemView, null)

    private class DefaultIncomingImageMessageViewHolder(itemView: View) :
        IncomingImageMessageViewHolder<MessageContentType.Image>(itemView, null)

    private class DefaultOutcomingImageMessageViewHolder(itemView: View) :
        OutcomingImageMessageViewHolder<MessageContentType.Image>(itemView, null)

    private class ContentTypeConfig(
        val type: Byte,
        val incomingConfig: HolderConfig,
        val outcomingConfig: HolderConfig
    )

    private class HolderConfig(
        var holder: Class<*>,
        var layout: Int,
        var payload: Any? = null
    )

    companion object {
        private const val VIEW_TYPE_DATE_HEADER = 130
        private const val VIEW_TYPE_STRING_HEADER = 133
        private const val VIEW_TYPE_TEXT_MESSAGE = 131
        private const val VIEW_TYPE_IMAGE_MESSAGE = 132
    }
}

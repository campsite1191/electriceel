package com.campsite1191.cove.sharedutils.dialogs

import android.annotation.SuppressLint
import android.content.Context
import android.content.res.TypedArray
import android.util.TypedValue
import android.view.LayoutInflater
import android.view.View
import android.view.View.OnClickListener
import android.view.ViewGroup
import android.widget.CheckedTextView
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import com.campsite1191.cove.smartyoutubetv2.common.R
import com.campsite1191.cove.sharedutils.dialogs.GenericSelectorDialog.DialogSourceBase.DialogItem
import com.campsite1191.cove.sharedutils.dialogs.GenericSelectorDialog.DialogSourceBase.MultiDialogItem
import com.campsite1191.cove.sharedutils.dialogs.GenericSelectorDialog.DialogSourceBase.SingleDialogItem
import java.util.ArrayList

abstract class GenericSelectorDialog(
    activity: Context?,
    dialogSource: DialogSourceBase?,
    themeResId: Int
) : OnClickListener {
    private val mActivity: Context? = activity
    @JvmField
    protected var mAlertDialog: AlertDialog? = null
    private val mDialogSource: DialogSourceBase? = dialogSource
    private val mThemeResId: Int = themeResId
    private var mDialogItems: ArrayList<CheckedTextView>? = null

    companion object {
        protected const val SINGLE_CHOICE = 0
        protected const val MULTI_CHOICE = 1
    }

    interface DialogSourceBase {
        open class DialogItem(title: String?, checked: Boolean) {
            private val mTitle: String? = title
            private var mChecked: Boolean = checked

            companion object {
                @JvmStatic
                fun create(title: String?, checked: Boolean): DialogItem {
                    return DialogItem(title, checked)
                }
            }

            open fun getTitle(): String? {
                return mTitle
            }

            open fun getChecked(): Boolean {
                return mChecked
            }

            open fun setChecked(checked: Boolean) {
                mChecked = checked
            }

            open fun doRender(): Boolean {
                return true
            }
        }

        open class SingleDialogItem(title: String?, checked: Boolean) : DialogItem(title, checked)

        open class MultiDialogItem(title: String?, checked: Boolean) : DialogItem(title, checked)

        /**
         * Your data
         * @return pairs that consist of item text and tag
         */
        @JvmSuppressWildcards
        fun getItems(): List<DialogItem>

        /**
         * Get dialog main title
         * @return dialog title
         */
        fun getTitle(): String?

        fun onDismiss()
    }

    interface CombinedDialogSource : DialogSourceBase

    interface SingleDialogSource : DialogSourceBase

    interface MultiDialogSource : DialogSourceBase

    open fun run() {
        showDialog()
    }

    private fun showDialog() {
        val builder = AlertDialog.Builder(mActivity!!, mThemeResId)
        val title = createCustomTitle(builder.context)
        val dialog = builder.setCustomTitle(title).setView(buildView(builder.context)).create()
        mAlertDialog = dialog
        dialog.show()
        updateViews(getRoot()!!, true)
        setUpDismissListener()
    }

    private fun setUpDismissListener() {
        val dialog = mAlertDialog
        if (dialog != null) {
            dialog.setOnDismissListener { _ ->
                mDialogSource?.onDismiss()
            }
        }
    }

    protected open fun getRoot(): View? {
        return mAlertDialog!!.findViewById(R.id.root)
    }

    private fun createCustomTitle(context: Context): View {
        val title = mDialogSource!!.getTitle()
        val inflater = LayoutInflater.from(context)
        val titleView = inflater.inflate(R.layout.dialog_custom_title, null)
        val textView: TextView = titleView.findViewById(R.id.title)
        textView.setText(title)
        return titleView
    }

    @SuppressLint("InflateParams")
    private fun buildView(context: Context): View {
        val inflater = LayoutInflater.from(context)
        val view = inflater.inflate(R.layout.generic_selection_dialog, null)
        val root: ViewGroup = view.findViewById(R.id.root)

        val attributeArray: TypedArray = context.theme.obtainStyledAttributes(
            intArrayOf(android.R.attr.selectableItemBackground)
        )
        val selectableItemBackgroundResourceId = attributeArray.getResourceId(0, 0)
        attributeArray.recycle()

        val dialogItems = ArrayList<CheckedTextView>()
        mDialogItems = dialogItems

        for (item in mDialogSource!!.getItems()) {
            val dialogItem = createDialogItem(inflater, root, item)
            dialogItem.setBackgroundResource(selectableItemBackgroundResourceId)
            dialogItem.setText(item.getTitle())

            dialogItem.isFocusable = true
            dialogItem.setTag(item)
            dialogItem.setTextSize(
                TypedValue.COMPLEX_UNIT_PX,
                mActivity!!.resources.getDimension(R.dimen.dialog_text_size)
            )
            dialogItem.setOnClickListener(this)
            dialogItems.add(dialogItem)
            root.addView(dialogItem)
        }

        return view
    }

    protected open fun updateViews(root: View) {
        updateViews(root, false)
    }

    private fun updateViews(root: View, focusDefault: Boolean) {
        val items = mDialogSource!!.getItems()

        val enableFocus = focusDefault && (mDialogSource is CombinedDialogSource || mDialogSource is SingleDialogSource)

        for (item in items) {
            val view: CheckedTextView? = root.findViewWithTag<CheckedTextView>(item)

            if (view == null) {
                throw IllegalStateException("Please, don't create 'DialogItems' in the 'getItems' method. For such purposed use constructor.")
            }

            view.isChecked = item.getChecked()
            view.visibility = if (item.doRender()) View.VISIBLE else View.GONE

            if (enableFocus && item.getChecked() && item.doRender()) {
                view.requestFocus()
            }
        }
    }

    protected open fun getItemType(item: DialogItem?): Int {
        if (item is SingleDialogItem) {
            return SINGLE_CHOICE
        }

        if (item is MultiDialogItem) {
            return MULTI_CHOICE
        }

        throw IllegalStateException("Incorrect DialogItem supplied")
    }

    protected abstract fun createDialogItem(inflater: LayoutInflater, root: ViewGroup, item: DialogItem): CheckedTextView
}

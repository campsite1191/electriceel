package com.liskovsoft.smartyoutubetv2.tv.ui.dialogs.other

import android.os.Bundle
import android.view.KeyEvent
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import androidx.annotation.NonNull
import androidx.annotation.Nullable
import androidx.leanback.widget.VerticalGridView
import androidx.preference.DialogPreference
import androidx.recyclerview.widget.RecyclerView
import com.liskovsoft.smartyoutubetv2.tv.R
import com.liskovsoft.smartyoutubetv2.tv.ui.mod.leanback.preference.LeanbackListPreferenceDialogFragment
import com.liskovsoft.smartyoutubetv2.tv.util.ViewUtil
import java.util.ArrayList

/**
 * A list put in order with the remote: OK picks an entry up (its handle turns into arrows), up and down move it, OK puts it down.
 * The preference is told of the new order at each move, so leaving the list with Back keeps it.
 */
class ReorderListPreferenceDialogFragment : LeanbackListPreferenceDialogFragment() {
    private var isTransparent = false
    private var gridView: VerticalGridView? = null

    override fun onCreateAdapter(): RecyclerView.Adapter<LeanbackListPreferenceDialogFragment.ViewHolder> {
        return AdapterReorder()
    }

    @Nullable
    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View? {
        val view = super.onCreateView(inflater, container, savedInstanceState)

        if (view != null) {
            if (isTransparent) {
                ViewUtil.enableTransparentDialog(activity, view)
            }

            gridView = view.findViewById(android.R.id.list)
        }

        return view
    }

    fun enableTransparent(enable: Boolean) {
        isTransparent = enable
    }

    private inner class AdapterReorder : RecyclerView.Adapter<LeanbackListPreferenceDialogFragment.ViewHolder>(),
        LeanbackListPreferenceDialogFragment.ViewHolder.OnItemClickListener {
        // The entries by their place
        private val order = ArrayList<Int>()
        private var pickedPosition = RecyclerView.NO_POSITION

        init {
            val size = mEntries?.size ?: 0

            for (i in 0 until size) {
                order.add(i)
            }
        }

        @NonNull
        override fun onCreateViewHolder(@NonNull parent: ViewGroup, viewType: Int): LeanbackListPreferenceDialogFragment.ViewHolder {
            val view = LayoutInflater.from(parent.context).inflate(R.layout.dialog_list_preference_item_reorder, parent, false)
            val holder = LeanbackListPreferenceDialogFragment.ViewHolder(view, this)
            holder.container.setOnKeyListener { _, keyCode, event -> onKey(holder, keyCode, event) }
            return holder
        }

        override fun onBindViewHolder(@NonNull holder: LeanbackListPreferenceDialogFragment.ViewHolder, position: Int) {
            holder.titleView.text = String.format("%s %s", position + 1, mEntries[order[position]])
            val handle = holder.itemView.findViewById<ImageView>(R.id.reorder_handle)
            handle.setImageResource(
                if (position == pickedPosition) R.drawable.dialog_list_preference_item_reorder_move
                else R.drawable.dialog_list_preference_item_reorder_handle
            )
        }

        override fun onBindViewHolder(
            @NonNull holder: LeanbackListPreferenceDialogFragment.ViewHolder,
            position: Int,
            @NonNull payloads: MutableList<Any>
        ) {
            onBindViewHolder(holder, position)
        }

        override fun getItemCount(): Int {
            return order.size
        }

        /**
         * Picks the entry up, or puts it down
         */
        override fun onItemClick(holder: LeanbackListPreferenceDialogFragment.ViewHolder) {
            val position = holder.bindingAdapterPosition

            if (position == RecyclerView.NO_POSITION) {
                return
            }

            val pickedPosition = pickedPosition
            this.pickedPosition = if (pickedPosition == position) RecyclerView.NO_POSITION else position

            notifyItemChanged(position, PAYLOAD_NUMBER)

            if (pickedPosition != RecyclerView.NO_POSITION && pickedPosition != position) {
                notifyItemChanged(pickedPosition, PAYLOAD_NUMBER)
            }
        }

        /**
         * The keys of the entry picked up: up and down move it. It keeps the focus while it's moved.
         */
        private fun onKey(holder: LeanbackListPreferenceDialogFragment.ViewHolder, keyCode: Int, event: KeyEvent): Boolean {
            val position = holder.bindingAdapterPosition

            if (position == RecyclerView.NO_POSITION || position != pickedPosition) {
                return false
            }

            val isDown = event.action == KeyEvent.ACTION_DOWN

            return when (keyCode) {
                KeyEvent.KEYCODE_DPAD_UP -> {
                    if (isDown) {
                        move(position, position - 1)
                    }
                    true
                }
                KeyEvent.KEYCODE_DPAD_DOWN -> {
                    if (isDown) {
                        move(position, position + 1)
                    }
                    true
                }
                KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_DPAD_RIGHT -> true
                else -> false
            }
        }

        private fun move(from: Int, to: Int) {
            if (to < 0 || to >= order.size) {
                return
            }

            order.add(to, order.removeAt(from))
            pickedPosition = to
            notifyItemMoved(from, to)
            // Their numbers
            notifyItemChanged(from, PAYLOAD_NUMBER)
            notifyItemChanged(to, PAYLOAD_NUMBER)

            gridView?.selectedPosition = to

            onReorder()
        }

        private fun onReorder() {
            val preference = preference ?: return

            val values = ArrayList<String>()

            for (index in order) {
                values.add(mEntryValues[index].toString())
            }

            preference.callChangeListener(values)
        }
    }

    companion object {
        // Rebinds an entry in place: a new view would take the focus away from the one moved
        private val PAYLOAD_NUMBER = Any()

        @JvmStatic
        fun newInstance(key: String?): ReorderListPreferenceDialogFragment {
            val args = Bundle(1)
            args.putString(ARG_KEY, key)

            val fragment = ReorderListPreferenceDialogFragment()
            fragment.arguments = args

            return fragment
        }
    }
}

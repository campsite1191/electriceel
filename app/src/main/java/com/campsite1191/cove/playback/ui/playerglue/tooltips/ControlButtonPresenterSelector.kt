/*
 * Copyright (C) 2014 The Android Open Source Project
 *
 * Licensed under the Apache License, Version 2.0 (the "License"); you may not use this file except
 * in compliance with the License. You may obtain a copy of the License at
 *
 * http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software distributed under the License
 * is distributed on an "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express
 * or implied. See the License for the specific language governing permissions and limitations under
 * the License.
 */
package com.campsite1191.cove.playback.ui.playerglue.tooltips

import android.text.TextUtils
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.accessibility.AccessibilityEvent
import android.widget.ImageView
import android.widget.TextView
import androidx.leanback.widget.Action
import androidx.leanback.widget.PlaybackControlsRow
import androidx.leanback.widget.Presenter
import androidx.leanback.widget.PresenterSelector
import com.campsite1191.cove.playback.ui.actions.LeanbackPlaybackAction
import com.campsite1191.cove.playback.ui.actions.PaddingAction
import androidx.leanback.R as LbR

/**
 * Displays primary and secondary controls for a [PlaybackControlsRow].
 *
 * Binds to items of type [Action].
 */
open class ControlButtonPresenterSelector @JvmOverloads constructor(
    tooltipsEnabled: Boolean,
    primaryLayoutId: Int = androidx.leanback.R.layout.lb_control_button_primary,
    secondaryLayoutId: Int = androidx.leanback.R.layout.lb_control_button_secondary
) : PresenterSelector() {
    private val primaryPresenter = ControlButtonPresenter(primaryLayoutId)
    private val secondaryPresenter = ControlButtonPresenter(secondaryLayoutId)
    private val presenters = arrayOf<Presenter>(primaryPresenter)

    init {
        primaryPresenter.tooltipsEnabled = tooltipsEnabled
        secondaryPresenter.tooltipsEnabled = tooltipsEnabled
    }

    /**
     * Returns the presenter for primary controls.
     */
    open fun getPrimaryPresenter(): Presenter {
        return primaryPresenter
    }

    /**
     * Returns the presenter for secondary controls.
     */
    open fun getSecondaryPresenter(): Presenter {
        return secondaryPresenter
    }

    /**
     * Always returns the presenter for primary controls.
     */
    override fun getPresenter(item: Any?): Presenter {
        return primaryPresenter
    }

    override fun getPresenters(): Array<Presenter> {
        return presenters
    }

    internal class ActionViewHolder(view: View) : Presenter.ViewHolder(view) {
        val icon: ImageView = view.findViewById(LbR.id.icon)
        val label: TextView? = view.findViewById(LbR.id.label)
        val focusableView: View = view.findViewById(LbR.id.button)
    }

    open class ControlButtonPresenter(private val layoutResourceId: Int) : Presenter() {
        var tooltipsEnabled = false

        override fun onCreateViewHolder(parent: ViewGroup): ViewHolder {
            val v = LayoutInflater.from(parent.context)
                .inflate(layoutResourceId, parent, false)
            return ActionViewHolder(v)
        }

        // Used inside: com.campsite1191.cove.playback.ui.playerglue.tweaks.ControlBarPresenter.ViewHolder.bindControlToAction()
        // Restore focus: com.campsite1191.cove.playback.ui.playerglue.tweaks.ControlBar.onRequestFocusInDescendants()
        override fun onBindViewHolder(viewHolder: ViewHolder, item: Any?) {
            val action = item as Action
            val vh = viewHolder as ActionViewHolder

            vh.icon.setImageDrawable(action.icon)
            // The classic row holds the bridge of an app-owned action
            val playbackAction = (action as? LeanbackPlaybackAction)?.delegate
            if (playbackAction is PaddingAction) {
                val padding = playbackAction.padding
                if (padding > 0) {
                    vh.icon.setPadding(padding, padding, padding, padding)
                }
            }
            vh.label?.let { label ->
                if (action.icon == null) {
                    label.text = action.label1
                } else {
                    label.text = null
                }
            }
            val contentDescription = if (TextUtils.isEmpty(action.label2)) action.label1 else action.label2
            if (!TextUtils.equals(vh.focusableView.contentDescription, contentDescription)) {
                vh.focusableView.contentDescription = contentDescription
                vh.focusableView.sendAccessibilityEvent(AccessibilityEvent.TYPE_VIEW_ACCESSIBILITY_FOCUSED)

                // MOD: enable control tooltips
                if (tooltipsEnabled) {
                    TooltipCompatHandler.setTooltipText(vh.focusableView, action.label1)
                }
            }
        }

        override fun onUnbindViewHolder(viewHolder: ViewHolder) {
            val vh = viewHolder as ActionViewHolder
            vh.icon.setImageDrawable(null)
            vh.label?.text = null
            vh.focusableView.contentDescription = null
        }

        override fun setOnClickListener(viewHolder: ViewHolder, listener: View.OnClickListener?) {
            (viewHolder as ActionViewHolder).focusableView.setOnClickListener(listener)
        }

        fun setOnLongClickListener(viewHolder: ViewHolder, listener: View.OnLongClickListener?) {
            (viewHolder as ActionViewHolder).focusableView.setOnLongClickListener(listener)
        }
    }
}

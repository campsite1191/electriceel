package com.campsite1191.cove.ui.modern.widgets

import android.content.Context
import android.util.AttributeSet
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityManager
import android.view.accessibility.AccessibilityNodeInfo
import android.widget.CheckBox
import android.widget.LinearLayout
import android.widget.RadioButton
import android.widget.Switch
import androidx.core.util.ObjectsCompat

/**
 * Row of a settings page. Its switch, checkbox or radio state is drawn as an icon only,
 * so the row tells accessibility services (and UI tests) whether it's checked.
 */
class OptionRow(
    context: Context,
    attrs: AttributeSet?,
    defStyleAttr: Int
) : LinearLayout(context, attrs, defStyleAttr) {
    constructor(context: Context, attrs: AttributeSet?) : this(context, attrs, 0)

    constructor(context: Context) : this(context, null, 0)

    private var checked: Boolean? = null
    private var role = ROLE_NONE

    fun setCheckedState(role: Int, checked: Boolean) {
        val state = if (role != ROLE_NONE) checked else null

        if (this.role == role && ObjectsCompat.equals(this.checked, state)) {
            return
        }

        this.role = role
        this.checked = state

        val manager = context.getSystemService(Context.ACCESSIBILITY_SERVICE) as? AccessibilityManager
        val parent = parent

        if (manager != null && manager.isEnabled && parent != null) {
            parent.notifySubtreeAccessibilityStateChanged(this, this, AccessibilityEvent.CONTENT_CHANGE_TYPE_UNDEFINED)
        }
    }

    override fun onInitializeAccessibilityNodeInfo(info: AccessibilityNodeInfo) {
        super.onInitializeAccessibilityNodeInfo(info)
        info.isCheckable = checked != null
        info.isChecked = checked == true

        when (role) {
            ROLE_SWITCH -> info.className = Switch::class.java.name
            ROLE_CHECKBOX -> info.className = CheckBox::class.java.name
            ROLE_RADIO -> info.className = RadioButton::class.java.name
        }
    }

    companion object {
        const val ROLE_NONE = 0
        const val ROLE_SWITCH = 1
        const val ROLE_CHECKBOX = 2
        const val ROLE_RADIO = 3
    }
}

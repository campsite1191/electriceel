/*
 * Copyright (C) 2015 The Android Open Source Project
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License
 */
package com.liskovsoft.smartyoutubetv2.tv.ui.mod.leanback.preference

import android.app.Fragment
import android.os.Build
import androidx.preference.DialogPreference
import androidx.preference.Preference

open class LeanbackPreferenceDialogFragment : Fragment() {
    private var pref: Preference? = null

    init {
        if (Build.VERSION.SDK_INT >= 21) {
            LeanbackPreferenceFragmentTransitionHelperApi21.addTransitions(this)
        }
    }

    // MOD: Fix Android 9 error by allowing null fragments
    // Target fragment doesn't belongs to this fragment manager
    override fun setTargetFragment(fragment: Fragment?, requestCode: Int) {
        // NOP
    }

    fun setPreference(pref: Preference?) {
        this.pref = pref
    }

    // MOD: allow use this fragment without target fragment
    val preference: DialogPreference?
        get() = pref as? DialogPreference

    companion object {
        const val ARG_KEY = "key"
    }
}

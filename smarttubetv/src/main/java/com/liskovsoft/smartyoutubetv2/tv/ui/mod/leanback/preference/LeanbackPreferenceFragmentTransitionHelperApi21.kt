/*
 * Copyright 2018 The Android Open Source Project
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
 * limitations under the License.
 */
package com.liskovsoft.smartyoutubetv2.tv.ui.mod.leanback.preference

import android.app.Fragment
import android.transition.Transition
import android.view.Gravity
import androidx.annotation.RequiresApi
import com.liskovsoft.smartyoutubetv2.tv.ui.mod.leanback.transition.FadeAndShortSlide

/**
 * @hide
 */
@RequiresApi(21)
object LeanbackPreferenceFragmentTransitionHelperApi21 {
    @JvmStatic
    fun addTransitions(f: Fragment) {
        val transitionStartEdge: Transition = FadeAndShortSlide(Gravity.START)
        val transitionEndEdge: Transition = FadeAndShortSlide(Gravity.END)

        f.enterTransition = transitionEndEdge
        f.exitTransition = transitionStartEdge
        f.reenterTransition = transitionStartEdge
        f.returnTransition = transitionEndEdge
    }
}

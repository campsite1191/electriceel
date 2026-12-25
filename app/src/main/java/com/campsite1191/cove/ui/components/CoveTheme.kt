package com.campsite1191.cove.ui.components

import androidx.compose.runtime.Composable

/**
 * The Material theme of every Cove Compose screen: delegates directly to [CoveExpressiveTheme].
 */
@Composable
fun CoveTheme(content: @Composable () -> Unit) {
    CoveExpressiveTheme(content)
}

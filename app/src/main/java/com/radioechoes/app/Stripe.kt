package com.radioechoes.app

import androidx.compose.foundation.background
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/**
 * Spreadsheet-style row shading: every second row gets a light grey band, the others stay plain. The grey is taken from
 * the theme's text colour at a low strength, so it is a light grey on light themes and a lighter shade on dark ones.
 * Pass the row's position in its list; a negative number means "no shading".
 */
@Composable
fun Modifier.stripe(index: Int): Modifier =
    if (index >= 0 && index % 2 == 1) this.background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.07f)) else this

package com.sgbread.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.sgbread.app.ui.theme.RiceGreenDark

/**
 * A row of small dots marking progress through a fixed number of steps -- for example,
 * one dot per letter in "Blend and Read" that fills in as each letter is tapped. Purely
 * presentational; callers decide what "filled" means for their activity.
 */
@Composable
fun ProgressDots(
    total: Int,
    filled: Int,
    modifier: Modifier = Modifier,
    dotSize: Dp = 12.dp,
    spacing: Dp = 8.dp
) {
    Row(modifier = modifier, horizontalArrangement = Arrangement.spacedBy(spacing)) {
        repeat(total) { index ->
            Box(
                modifier = Modifier
                    .size(dotSize)
                    .background(
                        color = if (index < filled) RiceGreenDark else Color(0x33000000),
                        shape = CircleShape
                    )
            )
        }
    }
}

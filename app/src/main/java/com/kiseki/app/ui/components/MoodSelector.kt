package com.kiseki.app.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kiseki.app.domain.model.Constants
import com.kiseki.app.domain.model.MoodLevel
import com.kiseki.app.ui.theme.LocalIsDarkTheme
import com.kiseki.app.ui.theme.MoodColors

@Composable
fun MoodSelectorRow(
    selectedMood: MoodLevel?,
    onMoodSelected: (MoodLevel) -> Unit,
    modifier: Modifier = Modifier
) {
    val isDark = LocalIsDarkTheme.current

    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        MoodLevel.entries.forEach { level ->
            val isSelected = selectedMood == level
            val moodColor = MoodColors.getColor(level, isDark)
            val containerColor = MoodColors.getContainerColor(level, isDark)

            val pillWidth by animateDpAsState(
                targetValue = if (isSelected) 84.dp else 48.dp,
                animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                label = "pill_width"
            )

            val targetContainerColor by animateColorAsState(
                targetValue = if (isSelected) containerColor else MaterialTheme.colorScheme.surfaceContainerHigh,
                animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                label = "pill_bg"
            )

            Surface(
                onClick = { onMoodSelected(level) },
                shape = RoundedCornerShape(24.dp),
                color = targetContainerColor,
                tonalElevation = if (isSelected) 3.dp else 0.dp,
                modifier = Modifier
                    .height(48.dp)
                    .width(pillWidth)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(if (isSelected) 22.dp else 24.dp)
                            .background(moodColor, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        if (isSelected) {
                            Icon(
                                imageVector = Icons.Default.Check,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }

                    if (isSelected) {
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = Constants.getMoodLabel(level),
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = FontWeight.Bold,
                                color = moodColor,
                                fontSize = 11.sp
                            ),
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

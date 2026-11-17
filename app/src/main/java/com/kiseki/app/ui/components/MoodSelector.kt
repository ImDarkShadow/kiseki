package com.kiseki.app.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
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
    modifier: Modifier = Modifier,
    showSelectedLabel: Boolean = true
) {
    val isDark = LocalIsDarkTheme.current

    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            MoodLevel.entries.forEach { level ->
                val isSelected = selectedMood == level
                val moodColor = MoodColors.getColor(level, isDark)

                val scale by animateFloatAsState(
                    targetValue = if (isSelected) 1.15f else 1.0f,
                    animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                    label = "mood_scale"
                )

                val moodLabel = Constants.getMoodLabel(level)
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .semantics {
                            role = Role.RadioButton
                            selected = isSelected
                            contentDescription = "$moodLabel mood"
                        }
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = ripple(bounded = false, radius = 24.dp)
                        ) { onMoodSelected(level) },
                    contentAlignment = Alignment.Center
                ) {
                    // Outer Ring when selected
                    if (isSelected) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .border(
                                    width = 2.dp,
                                    color = if (isDark) Color.White.copy(alpha = 0.85f) else MaterialTheme.colorScheme.onSurface,
                                    shape = CircleShape
                                )
                        )
                    }

                    // Inner Colored Dot
                    Box(
                        modifier = Modifier
                            .scale(scale)
                            .size(if (isSelected) 26.dp else 28.dp)
                            .clip(CircleShape)
                            .background(moodColor)
                    )
                }
            }
        }

        if (showSelectedLabel) {
            Spacer(modifier = Modifier.height(6.dp))
            AnimatedVisibility(
                visible = selectedMood != null,
                enter = fadeIn(),
                exit = fadeOut()
            ) {
                if (selectedMood != null) {
                    Text(
                        text = Constants.getMoodLabel(selectedMood),
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.Medium,
                            color = MoodColors.getColor(selectedMood, isDark),
                            letterSpacing = 0.4.sp
                        )
                    )
                }
            }
        }
    }
}

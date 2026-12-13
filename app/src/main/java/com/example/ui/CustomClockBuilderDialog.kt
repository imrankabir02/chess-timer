package com.example.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.HourglassBottom
import androidx.compose.material.icons.filled.HourglassTop
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Vibration
import androidx.compose.material.icons.filled.VolumeMute
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.model.TimingStyle
import com.example.ui.design.Depth

/** Builds a custom time control: base time, extra time per move, and an optional name. */
@Composable
fun CustomClockBuilderDialog(
    onDismiss: () -> Unit,
    onSave: (name: String, totalTimeMs: Long, style: TimingStyle, incSec: Int, dSec: Int) -> Unit
) {
    var minutes by remember { mutableStateOf(5.0f) }
    var seconds by remember { mutableStateOf(0.0f) }
    var incSecs by remember { mutableStateOf(0.0f) }
    var delaySecs by remember { mutableStateOf(0.0f) }
    var timingMode by remember { mutableStateOf(TimingStyle.NONE) }
    var presetName by remember { mutableStateOf("") }

    val scrollState = rememberScrollState()

    Dialog(onDismissRequest = onDismiss) {
        Card(
            colors = CardDefaults.cardColors(
                containerColor = Depth.Slab,
                contentColor = Color.White
            ),
            shape = RoundedCornerShape(28.dp),
            border = androidx.compose.foundation.BorderStroke(1.dp, Color.White.copy(alpha = 0.15f)),
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 16.dp)
        ) {
            Column(
                modifier = Modifier
                    .padding(24.dp)
                    .verticalScroll(scrollState)
            ) {
                Text(
                    text = "Custom time control",
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.5.sp
                    ),
                    modifier = Modifier.padding(bottom = 16.dp)
                )

                // Minutes slider
                Text(
                    text = "Minutes: ${minutes.toInt()}",
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold)
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp)
                ) {
                    IconButton(
                        onClick = { if (minutes > 0f) minutes = (minutes - 1f).coerceAtLeast(0f) },
                        modifier = Modifier.size(36.dp).testTag("minutes_minus")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Remove,
                            contentDescription = "Decrease minutes",
                            tint = Depth.Violet
                        )
                    }
                    Slider(
                        value = minutes,
                        onValueChange = { minutes = it },
                        valueRange = 0f..180f,
                        colors = SliderDefaults.colors(
                            activeTrackColor = Depth.Violet,
                            thumbColor = Depth.Violet
                        ),
                        modifier = Modifier.weight(1f).testTag("minutes_slider")
                    )
                    IconButton(
                        onClick = { if (minutes < 180f) minutes = (minutes + 1f).coerceAtMost(180f) },
                        modifier = Modifier.size(36.dp).testTag("minutes_plus")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Add,
                            contentDescription = "Increase minutes",
                            tint = Depth.Violet
                        )
                    }
                }

                // Seconds slider
                Text(
                    text = "Seconds: ${seconds.toInt()}",
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold)
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp)
                ) {
                    IconButton(
                        onClick = { if (seconds > 0f) seconds = (seconds - 1f).coerceAtLeast(0f) },
                        modifier = Modifier.size(36.dp).testTag("seconds_minus")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Remove,
                            contentDescription = "Decrease seconds",
                            tint = Depth.Violet
                        )
                    }
                    Slider(
                        value = seconds,
                        onValueChange = { seconds = it },
                        valueRange = 0f..59f,
                        colors = SliderDefaults.colors(
                            activeTrackColor = Depth.Violet,
                            thumbColor = Depth.Violet
                        ),
                        modifier = Modifier.weight(1f).testTag("seconds_slider")
                    )
                    IconButton(
                        onClick = { if (seconds < 59f) seconds = (seconds + 1f).coerceAtMost(59f) },
                        modifier = Modifier.size(36.dp).testTag("seconds_plus")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Add,
                            contentDescription = "Increase seconds",
                            tint = Depth.Violet
                        )
                    }
                }

                HorizontalDivider(color = Color.White.copy(alpha = 0.1f), modifier = Modifier.padding(vertical = 12.dp))

                // Timer Delay Mode Switcher
                Text(
                    text = "Extra time per move",
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp
                    ),
                    modifier = Modifier.padding(bottom = 8.dp)
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    val styles = listOf(
                        Triple(TimingStyle.NONE, "None", Icons.Default.HourglassBottom),
                        Triple(TimingStyle.INCREMENT, "Fischer", Icons.Default.Add),
                        Triple(TimingStyle.DELAY, "Delay", Icons.Default.HourglassTop)
                    )

                    styles.forEach { (style, label, icon) ->
                        val isSelected = timingMode == style
                        val borderCol = if (isSelected) Depth.Violet else Color.White.copy(alpha = 0.15f)
                        val bgCol = if (isSelected) Depth.Violet.copy(alpha = 0.15f) else Color.Transparent

                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(12.dp))
                                .background(bgCol)
                                .border(1.dp, borderCol, RoundedCornerShape(12.dp))
                                .clickable { timingMode = style }
                                .padding(vertical = 10.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                Icon(
                                    imageVector = icon,
                                    contentDescription = label,
                                    tint = if (isSelected) Depth.Violet else Color.White.copy(alpha = 0.7f),
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = label,
                                    fontSize = 11.sp,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                    color = if (isSelected) Depth.Violet else Color.White.copy(alpha = 0.8f)
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Conditionally show delay or increment parameters
                if (timingMode == TimingStyle.INCREMENT) {
                    Text(
                        text = "Fischer Increment (seconds): ${incSecs.toInt()}s",
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold)
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp)
                    ) {
                        IconButton(
                            onClick = { if (incSecs > 0f) incSecs = (incSecs - 1f).coerceAtLeast(0f) },
                            modifier = Modifier.size(36.dp).testTag("increment_minus")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Remove,
                                contentDescription = "Decrease increment",
                                tint = Depth.Violet
                            )
                        }
                        Slider(
                            value = incSecs,
                            onValueChange = { incSecs = it },
                            valueRange = 0f..60f,
                            colors = SliderDefaults.colors(
                                activeTrackColor = Depth.Violet,
                                thumbColor = Depth.Violet
                            ),
                            modifier = Modifier.weight(1f).testTag("increment_slider")
                        )
                        IconButton(
                            onClick = { if (incSecs < 60f) incSecs = (incSecs + 1f).coerceAtMost(60f) },
                            modifier = Modifier.size(36.dp).testTag("increment_plus")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Add,
                                contentDescription = "Increase increment",
                                tint = Depth.Violet
                            )
                        }
                    }
                }

                if (timingMode == TimingStyle.DELAY) {
                    Text(
                        text = "Simple USCF delay (seconds): ${delaySecs.toInt()}s",
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold)
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp)
                    ) {
                        IconButton(
                            onClick = { if (delaySecs > 0f) delaySecs = (delaySecs - 1f).coerceAtLeast(0f) },
                            modifier = Modifier.size(36.dp).testTag("delay_minus")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Remove,
                                contentDescription = "Decrease delay",
                                tint = Depth.Violet
                            )
                        }
                        Slider(
                            value = delaySecs,
                            onValueChange = { delaySecs = it },
                            valueRange = 0f..60f,
                            colors = SliderDefaults.colors(
                                activeTrackColor = Depth.Violet,
                                thumbColor = Depth.Violet
                            ),
                            modifier = Modifier.weight(1f).testTag("delay_slider")
                        )
                        IconButton(
                            onClick = { if (delaySecs < 60f) delaySecs = (delaySecs + 1f).coerceAtMost(60f) },
                            modifier = Modifier.size(36.dp).testTag("delay_plus")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Add,
                                contentDescription = "Increase delay",
                                tint = Depth.Violet
                            )
                        }
                    }
                }

                // Custom Title (Optional)
                OutlinedTextField(
                    value = presetName,
                    onValueChange = { presetName = it },
                    label = { Text("Name (optional)") },
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = Depth.Violet,
                        focusedLabelColor = Depth.Violet,
                        unfocusedBorderColor = Color.White.copy(alpha = 0.2f),
                        unfocusedLabelColor = Color.White.copy(alpha = 0.5f)
                    ),
                    modifier = Modifier.fillMaxWidth().testTag("preset_name_input"),
                    singleLine = true
                )

                Spacer(modifier = Modifier.height(24.dp))

                // Actions buttons
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    Button(
                        onClick = onDismiss,
                        colors = ButtonDefaults.buttonColors(containerColor = Color.Transparent, contentColor = Color.White.copy(alpha = 0.8f))
                    ) {
                        Text("Cancel")
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = {
                            val computedMinutes = minutes.toInt()
                            val computedSeconds = seconds.toInt()
                            val totalTimeMs = (computedMinutes * 60 + computedSeconds) * 1000L
                            
                            // Prevent empty setup
                            if (totalTimeMs > 0) {
                                onSave(
                                    presetName,
                                    totalTimeMs,
                                    timingMode,
                                    incSecs.toInt(),
                                    delaySecs.toInt()
                                )
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = Depth.Violet, contentColor = Depth.Ink),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.testTag("apply_preset_submit")
                    ) {
                        Text("Apply & Save", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}


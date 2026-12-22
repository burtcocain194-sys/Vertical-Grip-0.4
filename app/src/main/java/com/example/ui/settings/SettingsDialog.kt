package com.example.ui.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.MusicOff
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.model.AppSettings
import com.example.model.GraphicsQuality
import com.example.ui.theme.CarabinerGold
import com.example.ui.theme.ChalkWhite
import com.example.ui.theme.SafetyOrange
import com.example.ui.theme.SandMuted
import com.example.ui.theme.SlateBorder
import com.example.ui.theme.SlateCard
import com.example.ui.theme.SlateDeep
import com.example.ui.theme.SlateSurface
import kotlin.math.roundToInt

@Composable
fun SettingsDialog(
    settings: AppSettings,
    onSelectQuality: (GraphicsQuality) -> Unit,
    onMusicVolumeChange: (Float) -> Unit,
    onToggleMusicMute: (Boolean) -> Unit,
    onSfxVolumeChange: (Float) -> Unit,
    onToggleSfxMute: (Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = SlateSurface,
            tonalElevation = 10.dp,
            border = BorderStroke(1.dp, SlateBorder),
            modifier = Modifier
                .padding(horizontal = 20.dp, vertical = 28.dp)
                .fillMaxWidth()
                .heightIn(max = 680.dp)
        ) {
            Column(modifier = Modifier.padding(20.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Filled.Tune,
                            contentDescription = null,
                            tint = CarabinerGold,
                            modifier = Modifier.size(24.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = "Einstellungen",
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            color = ChalkWhite
                        )
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("settings_close_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = "Schließen",
                            tint = SandMuted
                        )
                    }
                }

                HorizontalDivider(color = SlateBorder, modifier = Modifier.padding(vertical = 10.dp))

                Column(
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState())
                ) {
                    // Graphics quality section
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "Grafik-Qualität",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = ChalkWhite
                        )
                        Text(
                            text = "Passe Auflösung, Felsdetails, Schatten & Haarphysik an dein Smartphone an.",
                            style = MaterialTheme.typography.bodySmall,
                            color = SandMuted
                        )
                        GraphicsQuality.entries.forEach { q ->
                            val selected = settings.graphicsQuality == q
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = if (selected) SafetyOrange.copy(alpha = 0.20f) else SlateCard,
                                border = BorderStroke(
                                    width = if (selected) 1.5.dp else 1.dp,
                                    color = if (selected) SafetyOrange else SlateBorder
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable { onSelectQuality(q) }
                                    .testTag("quality_${q.name.lowercase()}")
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = q.displayName,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = if (selected) ChalkWhite else ChalkWhite.copy(alpha = 0.90f)
                                        )
                                        Text(
                                            text = q.shortDesc,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = SandMuted
                                        )
                                    }
                                    if (selected) {
                                        Surface(
                                            color = SafetyOrange,
                                            shape = RoundedCornerShape(8.dp)
                                        ) {
                                            Text(
                                                text = "Aktiv",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = ChalkWhite,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    HorizontalDivider(color = SlateBorder.copy(alpha = 0.7f))

                    // Music volume & mute
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(SlateCard)
                            .padding(14.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = if (settings.musicMuted) Icons.Filled.MusicOff else Icons.Filled.MusicNote,
                                    contentDescription = null,
                                    tint = if (settings.musicMuted) SandMuted else CarabinerGold,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Musik (Live zum Puls)",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = ChalkWhite
                                )
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = if (settings.musicMuted) "Stumm" else "${(settings.musicVolume * 100).roundToInt()}%",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = SandMuted
                                )
                                IconButton(
                                    onClick = { onToggleMusicMute(!settings.musicMuted) },
                                    modifier = Modifier.testTag("music_mute_button")
                                ) {
                                    Icon(
                                        imageVector = if (settings.musicMuted) Icons.Filled.MusicOff else Icons.Filled.MusicNote,
                                        contentDescription = if (settings.musicMuted) "Musik einschalten" else "Musik stummschalten",
                                        tint = if (settings.musicMuted) SafetyOrange else ChalkWhite
                                    )
                                }
                            }
                        }
                        Slider(
                            value = if (settings.musicMuted) 0f else settings.musicVolume,
                            onValueChange = { v ->
                                if (settings.musicMuted && v > 0f) onToggleMusicMute(false)
                                onMusicVolumeChange(v)
                            },
                            colors = SliderDefaults.colors(
                                thumbColor = CarabinerGold,
                                activeTrackColor = CarabinerGold,
                                inactiveTrackColor = SlateDeep
                            ),
                            modifier = Modifier.testTag("music_volume_slider")
                        )
                    }

                    // SFX volume & mute
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(SlateCard)
                            .padding(14.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Filled.GraphicEq,
                                    contentDescription = null,
                                    tint = if (settings.sfxMuted) SandMuted else SafetyOrange,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Soundeffekte & Natur",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = ChalkWhite
                                )
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = if (settings.sfxMuted) "Stumm" else "${(settings.sfxVolume * 100).roundToInt()}%",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = SandMuted
                                )
                                IconButton(
                                    onClick = { onToggleSfxMute(!settings.sfxMuted) },
                                    modifier = Modifier.testTag("sfx_mute_button")
                                ) {
                                    Icon(
                                        imageVector = if (settings.sfxMuted) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp,
                                        contentDescription = if (settings.sfxMuted) "Effekte einschalten" else "Effekte stummschalten",
                                        tint = if (settings.sfxMuted) SafetyOrange else ChalkWhite
                                    )
                                }
                            }
                        }
                        Slider(
                            value = if (settings.sfxMuted) 0f else settings.sfxVolume,
                            onValueChange = { v ->
                                if (settings.sfxMuted && v > 0f) onToggleSfxMute(false)
                                onSfxVolumeChange(v)
                            },
                            colors = SliderDefaults.colors(
                                thumbColor = SafetyOrange,
                                activeTrackColor = SafetyOrange,
                                inactiveTrackColor = SlateDeep
                            ),
                            modifier = Modifier.testTag("sfx_volume_slider")
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                Button(
                    onClick = onDismiss,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = SafetyOrange,
                        contentColor = ChalkWhite
                    ),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("settings_done_button")
                ) {
                    Text(
                        text = "Fertig",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

package com.example.ui.home

import android.graphics.BitmapFactory
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Terrain
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.ClimberEntity
import com.example.data.RouteRecord
import com.example.model.CareerCharacter
import com.example.model.CharacterAppearance
import com.example.model.CharacterSkills
import com.example.model.CragArea
import com.example.model.CragClimateResolver
import com.example.model.GlassesStyle
import com.example.model.MuscleGroup
import com.example.model.RouteDifficultyAdvisor
import com.example.model.monthNameFull
import com.example.ui.theme.CarabinerGold
import com.example.ui.theme.ChalkWhite
import com.example.ui.theme.GripExcellent
import com.example.ui.theme.SafetyOrange
import com.example.ui.theme.SandMuted
import com.example.ui.theme.SlateBorder
import com.example.ui.theme.SlateCard
import com.example.ui.theme.SlateDeep
import com.example.ui.theme.SlateSurface
import kotlin.math.roundToInt

@Composable
fun HomeScreen(
    characters: List<CareerCharacter>,
    climberEntities: Map<String, ClimberEntity>,
    portraits: Map<String, String> = emptyMap(),
    selectedCharacterId: String,
    crags: List<CragArea>,
    selectedCragId: String,
    routeRecords: Map<String, RouteRecord>,
    currentMonth: Int,
    bannerMessage: String?,
    onDismissBanner: () -> Unit,
    onSelectCharacter: (String) -> Unit,
    onEditCharacter: (String) -> Unit,
    onSelectCrag: (String) -> Unit,
    onOpenCrag: (String) -> Unit,
    onOpenSettings: () -> Unit,
    onOpenGuide: () -> Unit
) {
    var expandSkills by remember { mutableStateOf(false) }

    val activeBase = characters.firstOrNull { it.id == selectedCharacterId } ?: characters.first()
    val activeEntity = climberEntities[activeBase.id]
    val activeName = activeEntity?.displayName ?: activeBase.name
    val activeIsFemale = activeEntity?.isFemale ?: activeBase.isFemale
    val activeHeightCm = activeEntity?.heightCm ?: activeBase.heightCm
    val activeSkills = activeEntity?.toSkills() ?: activeBase.baseSkills
    val activeAppearance = activeEntity?.toAppearance(activeBase.appearance) ?: activeBase.appearance
    val activeSeason = CragClimateResolver.resolve(selectedCragId, currentMonth)

    val (comfortLbl, optimalLbl, chalLbl) = RouteDifficultyAdvisor.rangeLabels(activeSkills, activeIsFemale)

    val bgTop = Color(
        red = activeSeason.skyTop.r.coerceIn(0f, 1f) * 0.45f,
        green = activeSeason.skyTop.g.coerceIn(0f, 1f) * 0.45f,
        blue = activeSeason.skyTop.b.coerceIn(0f, 1f) * 0.50f
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(bgTop, SlateDeep, Color(0xFF0E1619))
                )
            )
            .windowInsetsPadding(WindowInsets.safeDrawing)
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(bottom = 24.dp)
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 680.dp)
                    .fillMaxWidth()
            ) {
                // Header with Vertical Grip logo, Month badge, Settings & Guide
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        VerticalGripLogo(modifier = Modifier.size(40.dp))
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = "Vertical Grip",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.ExtraBold,
                                color = ChalkWhite,
                                letterSpacing = 0.5.sp
                            )
                            Text(
                                text = "12 Kletterplätze · 120 Routen",
                                style = MaterialTheme.typography.labelSmall,
                                color = SandMuted
                            )
                        }
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = onOpenGuide,
                            modifier = Modifier.testTag("home_guide_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.HelpOutline,
                                contentDescription = "Steuerung anzeigen",
                                tint = ChalkWhite
                            )
                        }
                        IconButton(
                            onClick = onOpenSettings,
                            modifier = Modifier.testTag("home_settings_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Tune,
                                contentDescription = "Einstellungen öffnen",
                                tint = CarabinerGold
                            )
                        }
                    }
                }

                // Current season / month chip
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(horizontal = 16.dp)
                ) {
                    Surface(
                        color = SlateSurface.copy(alpha = 0.85f),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, SlateBorder)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.CalendarMonth,
                                contentDescription = null,
                                tint = CarabinerGold,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "${activeSeason.currentWeatherShort} · ${activeSeason.season.label}",
                                style = MaterialTheme.typography.labelMedium,
                                color = ChalkWhite
                            )
                        }
                    }
                }

                if (!bannerMessage.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = GripExcellent.copy(alpha = 0.18f),
                        border = BorderStroke(1.dp, GripExcellent.copy(alpha = 0.6f)),
                        modifier = Modifier
                            .padding(horizontal = 16.dp)
                            .fillMaxWidth()
                            .clickable { onDismissBanner() }
                    ) {
                        Text(
                            text = bannerMessage,
                            style = MaterialTheme.typography.bodySmall,
                            color = ChalkWhite,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // --- TOP CAROUSEL: CLIMBERS ---
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                ) {
                    Text(
                        text = "Kletterer wählen",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = ChalkWhite
                    )
                    OutlinedButton(
                        onClick = { onEditCharacter(activeBase.id) },
                        border = BorderStroke(1.dp, CarabinerGold.copy(alpha = 0.7f)),
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("edit_character_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Edit,
                            contentDescription = null,
                            tint = CarabinerGold,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Bearbeiten",
                            style = MaterialTheme.typography.labelMedium,
                            color = CarabinerGold
                        )
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(characters, key = { it.id }) { c ->
                        val e = climberEntities[c.id]
                        val name = e?.displayName ?: c.name
                        val isFem = e?.isFemale ?: c.isFemale
                        val hCm = e?.heightCm ?: c.heightCm
                        val sk = e?.toSkills() ?: c.baseSkills
                        val app = e?.toAppearance(c.appearance) ?: c.appearance
                        val isSelected = c.id == selectedCharacterId

                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = if (isSelected) SlateCard else SlateSurface.copy(alpha = 0.72f),
                            border = BorderStroke(
                                width = if (isSelected) 2.dp else 1.dp,
                                color = if (isSelected) SafetyOrange else SlateBorder
                            ),
                            modifier = Modifier
                                .width(154.dp)
                                .clip(RoundedCornerShape(18.dp))
                                .clickable { onSelectCharacter(c.id) }
                                .testTag("character_card_${c.id}")
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    ClimberAvatarBadge(
                                        appearance = app,
                                        portraitPath = portraits[c.id],
                                        isSelected = isSelected,
                                        modifier = Modifier.size(48.dp)
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = name,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = ChalkWhite,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${if (isFem) "w" else "m"} · $hCm cm",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = SandMuted
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = "${sk.bodyWeightKg().roundToInt()} kg · Ø ${sk.average.roundToInt()}",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (isSelected) CarabinerGold else ChalkWhite.copy(alpha = 0.8f)
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = if (isFem) "Faktor: 0,70× Kraft" else "Faktor: 0,85× Flex",
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                    color = SandMuted.copy(alpha = 0.85f)
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Active Character compact summary + expandable 5 muscles
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = SlateSurface.copy(alpha = 0.9f),
                    border = BorderStroke(1.dp, SlateBorder),
                    modifier = Modifier
                        .padding(horizontal = 16.dp)
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .clickable { expandSkills = !expandSkills }
                        .testTag("character_skills_toggle")
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "$activeName · Komfort $comfortLbl · Optimal $optimalLbl · Schwer $chalLbl",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = ChalkWhite
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = "Skelett ${"%.1f".format(activeSkills.baseFrameKg)} kg · Muskel ${"%.1f".format(activeSkills.muscleMassKg())} kg · Fett ${"%.1f".format(activeSkills.fatKg)} kg",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = SandMuted
                                )
                            }
                            Icon(
                                imageVector = if (expandSkills) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                                contentDescription = if (expandSkills) "Werte einklappen" else "Werte anzeigen",
                                tint = SandMuted
                            )
                        }

                        AnimatedVisibility(visible = expandSkills) {
                            Column(
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.padding(top = 12.dp)
                            ) {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    MiniStatPill("AUS", activeSkills.ausdauer, Modifier.weight(1f))
                                    MiniStatPill("KRF", activeSkills.muscleAverage, Modifier.weight(1f))
                                    MiniStatPill("FLX", activeSkills.gelenkigkeit, Modifier.weight(1f))
                                    MiniStatPill("MUT", activeSkills.mut, Modifier.weight(1f))
                                }
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    MiniStatPill("BAL", activeSkills.balance, Modifier.weight(1f))
                                    MiniStatPill("GRF", activeSkills.griffkraft, Modifier.weight(1f))
                                    MiniStatPill("KON", activeSkills.konzentration, Modifier.weight(1f))
                                    Spacer(modifier = Modifier.weight(1f))
                                }
                                Text(
                                    text = "5 Muskelgruppen (Physik: ${if (activeIsFemale) "w = 0,70× Kraft" else "m = 0,85× Flexibilität"})",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = CarabinerGold,
                                    modifier = Modifier.padding(top = 4.dp)
                                )
                                MuscleGroup.entries.forEach { mg ->
                                    val v = activeSkills.getMuscle(mg)
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(
                                            text = mg.displayName,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = ChalkWhite,
                                            modifier = Modifier.width(104.dp)
                                        )
                                        LinearProgressIndicator(
                                            progress = { (v / 100f).coerceIn(0f, 1f) },
                                            color = SafetyOrange,
                                            trackColor = SlateDeep,
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(6.dp)
                                                .clip(RoundedCornerShape(4.dp))
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = "${v.roundToInt()}",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = ChalkWhite,
                                            modifier = Modifier.width(26.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(22.dp))

                // --- BOTTOM CAROUSEL: 10 CLIMATE-ZONE CRAGS ---
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                ) {
                    Text(
                        text = "Kletterplätze weltweit",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = ChalkWhite
                    )
                    Text(
                        text = "Wechsel = +1 Monat",
                        style = MaterialTheme.typography.labelSmall,
                        color = CarabinerGold
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(crags, key = { it.id }) { crag ->
                        val isSelected = crag.id == selectedCragId
                        val seasonProf = CragClimateResolver.resolve(crag.id, currentMonth)
                        val doneCount = crag.routes.count { (routeRecords[it.id]?.completedCount ?: 0) > 0 }
                        val closedCount = CragClimateResolver.closedRouteCount(crag.id, currentMonth)
                        val thumbRes = cragThumbnailRes(crag.id)

                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            border = BorderStroke(
                                width = if (isSelected) 2.5.dp else 1.dp,
                                color = if (isSelected) SafetyOrange else SlateBorder
                            ),
                            color = SlateCard,
                            modifier = Modifier
                                .width(236.dp)
                                .height(176.dp)
                                .clip(RoundedCornerShape(20.dp))
                                .clickable { onSelectCrag(crag.id) }
                                .testTag("crag_card_${crag.id}")
                        ) {
                            Box(modifier = Modifier.fillMaxSize()) {
                                Image(
                                    painter = painterResource(thumbRes),
                                    contentDescription = crag.name,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(
                                            Brush.verticalGradient(
                                                colors = listOf(
                                                    SlateDeep.copy(alpha = 0.25f),
                                                    SlateDeep.copy(alpha = 0.45f),
                                                    SlateDeep.copy(alpha = 0.90f)
                                                )
                                            )
                                        )
                                )
                                Column(
                                    verticalArrangement = Arrangement.SpaceBetween,
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(12.dp)
                                ) {
                                    Row(
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Surface(
                                            color = SlateDeep.copy(alpha = 0.80f),
                                            shape = RoundedCornerShape(8.dp)
                                        ) {
                                            Text(
                                                text = "UIAA ${crag.gradeRange}",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = CarabinerGold,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                            )
                                        }
                                        Surface(
                                            color = if (doneCount == crag.routes.size) GripExcellent.copy(alpha = 0.88f) else SlateDeep.copy(alpha = 0.78f),
                                            shape = RoundedCornerShape(8.dp)
                                        ) {
                                            Text(
                                                text = "$doneCount/${crag.routes.size}",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = ChalkWhite,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                            )
                                        }
                                    }

                                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        val alertText = when {
                                            seasonProf.conditionAlert != null -> seasonProf.conditionAlert
                                            closedCount > 0 -> "Nistzeit · $closedCount gesperrt"
                                            else -> null
                                        }
                                        if (alertText != null) {
                                            val alertBg = when {
                                                seasonProf.isIceRisk -> Color(0xFF2B6CB0).copy(alpha = 0.90f)
                                                seasonProf.isFireRisk -> Color(0xFFB91C1C).copy(alpha = 0.90f)
                                                else -> Color(0xFFB45309).copy(alpha = 0.90f)
                                            }
                                            Surface(
                                                color = alertBg,
                                                shape = RoundedCornerShape(6.dp)
                                            ) {
                                                Text(
                                                    text = alertText,
                                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                                    fontWeight = FontWeight.Bold,
                                                    color = ChalkWhite,
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                )
                                            }
                                        }
                                        Text(
                                            text = crag.name,
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = ChalkWhite,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = CragClimateResolver.highlightForCrag(crag.id),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = ChalkWhite.copy(alpha = 0.88f),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = seasonProf.currentWeatherShort,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = CarabinerGold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(18.dp))

                // Primary CTA to enter selected crag
                val selectedCrag = crags.firstOrNull { it.id == selectedCragId } ?: crags.first()
                Button(
                    onClick = { onOpenCrag(selectedCrag.id) },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = SafetyOrange,
                        contentColor = ChalkWhite
                    ),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .padding(horizontal = 16.dp)
                        .fillMaxWidth()
                        .height(54.dp)
                        .testTag("open_crag_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Terrain,
                        contentDescription = null,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = "${selectedCrag.name} erkunden",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.ExtraBold
                    )
                }
            }
        }
    }
}

@Composable
private fun MiniStatPill(label: String, value: Float, modifier: Modifier = Modifier) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = SlateDeep,
        modifier = modifier
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(vertical = 6.dp)
        ) {
            Text(text = label, style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp), color = SandMuted)
            Text(
                text = "${value.roundToInt()}",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = ChalkWhite
            )
        }
    }
}

@Composable
fun VerticalGripLogo(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        // Rounded dark granite badge
        drawRoundRect(
            brush = Brush.verticalGradient(listOf(Color(0xFF283A44), Color(0xFF141E22))),
            cornerRadius = androidx.compose.ui.geometry.CornerRadius(w * 0.24f, w * 0.24f)
        )
        // Stylized peak silhouette
        val peak = Path().apply {
            moveTo(w * 0.14f, h * 0.78f)
            lineTo(w * 0.44f, h * 0.20f)
            lineTo(w * 0.62f, h * 0.50f)
            lineTo(w * 0.74f, h * 0.30f)
            lineTo(w * 0.88f, h * 0.78f)
            close()
        }
        drawPath(peak, color = Color(0xFFE86A2C))
        // Crisp climbing rope curve across peak
        val rope = Path().apply {
            moveTo(w * 0.24f, h * 0.80f)
            cubicTo(w * 0.36f, h * 0.52f, w * 0.58f, h * 0.56f, w * 0.48f, h * 0.26f)
        }
        drawPath(rope, color = Color(0xFFF5F1E8), style = Stroke(width = w * 0.065f, cap = StrokeCap.Round))
    }
}

@Composable
private fun ClimberAvatarBadge(
    appearance: CharacterAppearance,
    portraitPath: String? = null,
    isSelected: Boolean = false,
    modifier: Modifier = Modifier
) {
    val bmp = remember(portraitPath) {
        portraitPath?.let { path ->
            runCatching { BitmapFactory.decodeFile(path)?.asImageBitmap() }.getOrNull()
        }
    }
    if (bmp != null) {
        Surface(
            shape = CircleShape,
            color = SlateDeep,
            border = BorderStroke(
                width = if (isSelected) 2.dp else 1.2.dp,
                color = if (isSelected) SafetyOrange else ChalkWhite.copy(alpha = 0.35f)
            ),
            modifier = modifier.clip(CircleShape)
        ) {
            Image(
                bitmap = bmp,
                contentDescription = "Charakter-Porträt",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }
        return
    }
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val shirt = Color(appearance.shirtR, appearance.shirtG, appearance.shirtB)
        val skin = Color(appearance.skinR, appearance.skinG, appearance.skinB)
        val hair = Color(appearance.hairR, appearance.hairG, appearance.hairB)

        drawCircle(color = SlateDeep)
        drawArc(
            color = shirt,
            startAngle = 180f,
            sweepAngle = 180f,
            useCenter = true,
            topLeft = Offset(w * 0.14f, h * 0.62f),
            size = Size(w * 0.72f, h * 0.68f)
        )
        drawCircle(color = skin, radius = w * 0.24f, center = Offset(w * 0.5f, h * 0.42f))
        drawArc(
            color = hair,
            startAngle = 180f,
            sweepAngle = 180f,
            useCenter = true,
            topLeft = Offset(w * 0.25f, h * 0.16f),
            size = Size(w * 0.50f, h * 0.34f)
        )
        if (appearance.glassesStyle != GlassesStyle.NONE) {
            val gColor = if (appearance.glassesStyle == GlassesStyle.SUNGLASSES) Color(0xFF1A1E24) else Color(0xFF3A3E44)
            drawRect(gColor, Offset(w * 0.32f, h * 0.39f), Size(w * 0.14f, h * 0.09f))
            drawRect(gColor, Offset(w * 0.54f, h * 0.39f), Size(w * 0.14f, h * 0.09f))
        }
        drawCircle(color = ChalkWhite.copy(alpha = 0.25f), radius = w * 0.49f, style = Stroke(width = 2f))
    }
}

private fun cragThumbnailRes(cragId: String): Int = when (cragId) {
    "pfalz" -> R.drawable.thumb_pfalz
    "elbsandstein" -> R.drawable.thumb_elbsandstein
    "mittelmeer" -> R.drawable.thumb_mittelmeer
    "goa" -> R.drawable.thumb_goa
    "ardeche" -> R.drawable.thumb_ardeche
    "arizona" -> R.drawable.thumb_arizona
    "russland" -> R.drawable.thumb_russland
    "utah" -> R.drawable.thumb_utah
    "dolomiten" -> R.drawable.thumb_dolomiten
    "rushmore" -> R.drawable.thumb_rushmore
    "kanada" -> R.drawable.thumb_kanada
    "rockies" -> R.drawable.thumb_rockies
    else -> R.drawable.thumb_pfalz
}

package com.example.ui.editor

import android.graphics.BitmapFactory
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.engine3d.RenderOverlayState
import com.example.engine3d.RockSurfaceField
import com.example.model.CareerCharacter
import com.example.model.CharacterAppearance
import com.example.model.CharacterSkills
import com.example.model.CharacterVisualProfile
import com.example.model.GlassesStyle
import com.example.model.GraphicsQuality
import com.example.model.HairStyle
import com.example.model.LifeStage
import com.example.model.PantsStyle
import com.example.model.PhysicsSnapshot
import com.example.model.TopStyle
import com.example.ui.game.ClimbingGLView
import com.example.ui.theme.CarabinerGold
import com.example.ui.theme.ChalkWhite
import com.example.ui.theme.SafetyOrange
import com.example.ui.theme.SandMuted
import com.example.ui.theme.SlateBorder
import com.example.ui.theme.SlateCard
import com.example.ui.theme.SlateDeep
import com.example.ui.theme.SlateSurface
import kotlin.math.roundToInt

private val skinSwatches = listOf(
    Color(0xFFF0C9B0), Color(0xFFDFB294), Color(0xFFC99474),
    Color(0xFFA87352), Color(0xFF7D5236), Color(0xFF523422)
)
private val hairSwatches = listOf(
    Color(0xFF161312), Color(0xFF3E2618), Color(0xFF6B4226),
    Color(0xFF94703E), Color(0xFFDCBA60), Color(0xFFA83E28), Color(0xFF6E7680)
)
private val clothingSwatches = listOf(
    Color(0xFF1E2228), Color(0xFFF2F2EE), Color(0xFF751C2E), Color(0xFF9E3D61),
    Color(0xFF2458C2), Color(0xFF1CAEA8), Color(0xFF3D6E48), Color(0xFFDDB72E),
    Color(0xFFE0642A), Color(0xFF5A6878)
)

@Composable
fun CharacterEditorScreen(
    baseCharacter: CareerCharacter,
    initialName: String,
    initialIsFemale: Boolean,
    initialHeightCm: Int,
    initialSkills: CharacterSkills,
    initialAppearance: CharacterAppearance,
    portraitPath: String? = null,
    surfaceField: RockSurfaceField,
    snapshot: PhysicsSnapshot,
    cragId: String,
    currentMonth: Int,
    graphicsQuality: GraphicsQuality,
    onSave: (String, Boolean, Int, Float, Float, CharacterAppearance) -> Unit,
    onReset: () -> Unit,
    onBack: () -> Unit
) {
    BackHandler { onBack() }

    var name by remember(baseCharacter.id, initialName) { mutableStateOf(initialName) }
    var isFemale by remember(baseCharacter.id, initialIsFemale) { mutableStateOf(initialIsFemale) }
    var heightCm by remember(baseCharacter.id, initialHeightCm) { mutableFloatStateOf(initialHeightCm.toFloat()) }
    var weightKg by remember(baseCharacter.id, initialSkills) { mutableFloatStateOf(initialSkills.bodyWeightKg()) }
    var muscleMass by remember(baseCharacter.id, initialSkills) { mutableFloatStateOf(initialSkills.muscleAverage) }
    var appearance by remember(baseCharacter.id, initialAppearance) { mutableStateOf(initialAppearance) }

    var tabIndex by remember { mutableIntStateOf(0) }
    var yawDeg by remember { mutableFloatStateOf(0f) }
    var pitchDeg by remember { mutableFloatStateOf(6f) }
    var zoom by remember { mutableFloatStateOf(2.55f) }

    val previewSkills = remember(initialSkills, muscleMass, weightKg) {
        val baseAvg = initialSkills.muscleAverage.coerceAtLeast(1f)
        val ratio = muscleMass.coerceIn(5f, 100f) / baseAvg
        val ua = (initialSkills.muskelUnterarm * ratio).coerceIn(5f, 100f)
        val oa = (initialSkills.muskelOberarm * ratio).coerceIn(5f, 100f)
        val os = (initialSkills.muskelOberschenkel * ratio).coerceIn(5f, 100f)
        val wd = (initialSkills.muskelWaden * ratio).coerceIn(5f, 100f)
        val ru = (initialSkills.muskelRumpf * ratio).coerceIn(5f, 100f)
        val k = (ua + oa + os + wd + ru) / 5f
        val mKg = (k / 100f) * 9.5f
        val bKg = (weightKg - mKg - initialSkills.fatKg).coerceIn(32f, 120f)
        initialSkills.copy(
            kraft = k,
            muskelUnterarm = ua,
            muskelOberarm = oa,
            muskelOberschenkel = os,
            muskelWaden = wd,
            muskelRumpf = ru,
            baseFrameKg = bKg
        ).let { it.copy(gewicht = it.bodyWeightKg()) }
    }

    val previewVisual = remember(baseCharacter, isFemale, heightCm, previewSkills, appearance) {
        CharacterVisualProfile.from(
            character = baseCharacter,
            stage = LifeStage.ADULT_PRO,
            skills = previewSkills,
            overrideAppearance = appearance.copy(isFemale = isFemale),
            overrideHeightCm = heightCm.roundToInt()
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(SlateDeep)
            .windowInsetsPadding(WindowInsets.safeDrawing)
    ) {
        // Top Bar
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier
                .fillMaxWidth()
                .background(SlateSurface)
                .padding(horizontal = 8.dp, vertical = 6.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.testTag("editor_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Zurück",
                        tint = ChalkWhite
                    )
                }
                val portraitBmp = remember(portraitPath) {
                    portraitPath?.let { p -> runCatching { BitmapFactory.decodeFile(p)?.asImageBitmap() }.getOrNull() }
                }
                if (portraitBmp != null) {
                    Surface(
                        shape = CircleShape,
                        border = BorderStroke(1.2.dp, CarabinerGold),
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                    ) {
                        Image(
                            bitmap = portraitBmp,
                            contentDescription = "Aktuelles 3D-Porträt",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                }
                Text(
                    text = "Charakter-Editor",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = ChalkWhite
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = {
                        name = baseCharacter.name
                        isFemale = baseCharacter.isFemale
                        heightCm = baseCharacter.heightCm.toFloat()
                        weightKg = baseCharacter.baseSkills.bodyWeightKg()
                        muscleMass = baseCharacter.baseSkills.muscleAverage
                        appearance = baseCharacter.appearance
                        onReset()
                    },
                    modifier = Modifier.testTag("editor_reset_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.RestartAlt,
                        contentDescription = "Auf Standard zurücksetzen",
                        tint = SandMuted
                    )
                }
                Button(
                    onClick = {
                        onSave(
                            name.trim().ifEmpty { baseCharacter.name },
                            isFemale,
                            heightCm.roundToInt(),
                            weightKg,
                            muscleMass,
                            appearance.copy(isFemale = isFemale, baseHeightFactor = heightCm / 178f)
                        )
                        onBack()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = SafetyOrange, contentColor = ChalkWhite),
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("editor_save_button")
                ) {
                    Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Speichern", fontWeight = FontWeight.Bold)
                }
            }
        }

        // Live 3D Orbit Preview
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(0.46f)
        ) {
            ClimbingGLView(
                surfaceField = surfaceField,
                overlayState = RenderOverlayState(
                    snapshot = snapshot,
                    cragId = cragId,
                    currentMonth = currentMonth,
                    graphicsQuality = graphicsQuality,
                    characterVisual = previewVisual,
                    editorMode = true,
                    editorYawDeg = yawDeg,
                    editorPitchDeg = pitchDeg,
                    editorZoom = zoom
                ),
                onPhysicsStep = { snapshot },
                onOrbitDrag = { dYaw, dPitch ->
                    yawDeg = (yawDeg - dYaw).coerceIn(-180f, 180f)
                    pitchDeg = (pitchDeg + dPitch).coerceIn(-25f, 38f)
                },
                onResetOrbit = {
                    yawDeg = 0f
                    pitchDeg = 6f
                    zoom = 2.55f
                },
                modifier = Modifier.fillMaxSize()
            )
            // Hint & zoom buttons
            Surface(
                color = SlateDeep.copy(alpha = 0.72f),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(10.dp)
            ) {
                Text(
                    text = "Ziehen zum Drehen · Doppeltipp = Reset",
                    style = MaterialTheme.typography.labelSmall,
                    color = ChalkWhite,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                )
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(10.dp)
            ) {
                Surface(
                    shape = CircleShape,
                    color = SlateDeep.copy(alpha = 0.80f),
                    border = BorderStroke(1.dp, SlateBorder)
                ) {
                    IconButton(onClick = { zoom = (zoom + 0.35f).coerceAtMost(4.2f) }) {
                        Icon(Icons.Filled.Remove, contentDescription = "Herauszoomen", tint = ChalkWhite)
                    }
                }
                Surface(
                    shape = CircleShape,
                    color = SlateDeep.copy(alpha = 0.80f),
                    border = BorderStroke(1.dp, SlateBorder)
                ) {
                    IconButton(onClick = { zoom = (zoom - 0.35f).coerceAtLeast(1.45f) }) {
                        Icon(Icons.Filled.Add, contentDescription = "Heranzoomen", tint = ChalkWhite)
                    }
                }
            }
        }

        // Tabs + Editing Controls
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(0.54f)
                .background(SlateSurface)
        ) {
            val tabs = listOf("Profil", "Aussehen", "Kleidung")
            TabRow(
                selectedTabIndex = tabIndex,
                containerColor = SlateSurface,
                contentColor = CarabinerGold,
                indicator = { positions ->
                    Box(
                        Modifier
                            .tabIndicatorOffset(positions[tabIndex])
                            .height(3.dp)
                            .background(SafetyOrange)
                    )
                }
            ) {
                tabs.forEachIndexed { idx, label ->
                    Tab(
                        selected = tabIndex == idx,
                        onClick = { tabIndex = idx },
                        text = {
                            Text(
                                text = label,
                                fontWeight = if (tabIndex == idx) FontWeight.Bold else FontWeight.Medium,
                                color = if (tabIndex == idx) ChalkWhite else SandMuted
                            )
                        }
                    )
                }
            }

            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp)
            ) {
                when (tabIndex) {
                    0 -> { // Profil
                        OutlinedTextField(
                            value = name,
                            onValueChange = { if (it.length <= 20) name = it },
                            label = { Text("Name") },
                            singleLine = true,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedTextColor = ChalkWhite,
                                unfocusedTextColor = ChalkWhite,
                                focusedBorderColor = SafetyOrange,
                                unfocusedBorderColor = SlateBorder,
                                focusedLabelColor = CarabinerGold,
                                unfocusedLabelColor = SandMuted
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("editor_name_input")
                        )

                        Text("Geschlecht (Balance-Faktoren)", style = MaterialTheme.typography.labelLarge, color = ChalkWhite)
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            FilterChip(
                                selected = isFemale,
                                onClick = { isFemale = true },
                                label = { Text("Weiblich (0,70× Kraft)") },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = SafetyOrange,
                                    selectedLabelColor = ChalkWhite
                                ),
                                modifier = Modifier.height(48.dp)
                            )
                            FilterChip(
                                selected = !isFemale,
                                onClick = { isFemale = false },
                                label = { Text("Männlich (0,85× Flex)") },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = SafetyOrange,
                                    selectedLabelColor = ChalkWhite
                                ),
                                modifier = Modifier.height(48.dp)
                            )
                        }

                        Text("Körpergröße: ${heightCm.roundToInt()} cm", style = MaterialTheme.typography.labelLarge, color = ChalkWhite)
                        Slider(
                            value = heightCm,
                            onValueChange = { heightCm = it },
                            valueRange = 152f..205f,
                            colors = SliderDefaults.colors(thumbColor = CarabinerGold, activeTrackColor = SafetyOrange)
                        )

                        Text("Gewicht: ${weightKg.roundToInt()} kg", style = MaterialTheme.typography.labelLarge, color = ChalkWhite)
                        Slider(
                            value = weightKg,
                            onValueChange = { weightKg = it },
                            valueRange = 46f..115f,
                            colors = SliderDefaults.colors(thumbColor = CarabinerGold, activeTrackColor = SafetyOrange)
                        )

                        Text("Muskelmasse: ${muscleMass.roundToInt()} %", style = MaterialTheme.typography.labelLarge, color = ChalkWhite)
                        Slider(
                            value = muscleMass,
                            onValueChange = { muscleMass = it },
                            valueRange = 5f..100f,
                            colors = SliderDefaults.colors(thumbColor = CarabinerGold, activeTrackColor = SafetyOrange),
                            modifier = Modifier.testTag("editor_muscle_slider")
                        )
                    }

                    1 -> { // Aussehen
                        Text("Hautton", style = MaterialTheme.typography.labelLarge, color = ChalkWhite)
                        SwatchRow(skinSwatches) { c ->
                            appearance = appearance.copy(skinR = c.red, skinG = c.green, skinB = c.blue)
                        }

                        Text("Frisur", style = MaterialTheme.typography.labelLarge, color = ChalkWhite)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(HairStyle.entries) { style ->
                                FilterChip(
                                    selected = appearance.hairStyle == style,
                                    onClick = { appearance = appearance.copy(hairStyle = style) },
                                    label = { Text(style.label) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = SafetyOrange,
                                        selectedLabelColor = ChalkWhite
                                    ),
                                    modifier = Modifier.height(48.dp)
                                )
                            }
                        }

                        Text("Haarfarbe", style = MaterialTheme.typography.labelLarge, color = ChalkWhite)
                        SwatchRow(hairSwatches) { c ->
                            appearance = appearance.copy(hairR = c.red, hairG = c.green, hairB = c.blue)
                        }

                        Text("Brille", style = MaterialTheme.typography.labelLarge, color = ChalkWhite)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(GlassesStyle.entries) { g ->
                                FilterChip(
                                    selected = appearance.glassesStyle == g,
                                    onClick = { appearance = appearance.copy(glassesStyle = g) },
                                    label = { Text(g.label) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = SafetyOrange,
                                        selectedLabelColor = ChalkWhite
                                    ),
                                    modifier = Modifier.height(48.dp)
                                )
                            }
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Sommersprossen", color = ChalkWhite)
                            Switch(
                                checked = appearance.hasFreckles,
                                onCheckedChange = { appearance = appearance.copy(hasFreckles = it) },
                                colors = SwitchDefaults.colors(checkedTrackColor = SafetyOrange)
                            )
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Ziegenbart", color = ChalkWhite)
                            Switch(
                                checked = appearance.hasGoatee,
                                onCheckedChange = { appearance = appearance.copy(hasGoatee = it) },
                                colors = SwitchDefaults.colors(checkedTrackColor = SafetyOrange)
                            )
                        }
                    }

                    2 -> { // Kleidung
                        Text("Oberteil", style = MaterialTheme.typography.labelLarge, color = ChalkWhite)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(TopStyle.entries) { t ->
                                FilterChip(
                                    selected = appearance.topStyle == t,
                                    onClick = { appearance = appearance.copy(topStyle = t) },
                                    label = { Text(t.label) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = SafetyOrange,
                                        selectedLabelColor = ChalkWhite
                                    ),
                                    modifier = Modifier.height(48.dp)
                                )
                            }
                        }
                        SwatchRow(clothingSwatches) { c ->
                            appearance = appearance.copy(shirtR = c.red, shirtG = c.green, shirtB = c.blue)
                        }

                        Text("Hose", style = MaterialTheme.typography.labelLarge, color = ChalkWhite)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(PantsStyle.entries) { p ->
                                FilterChip(
                                    selected = appearance.pantsStyle == p,
                                    onClick = { appearance = appearance.copy(pantsStyle = p) },
                                    label = { Text(p.label) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = SafetyOrange,
                                        selectedLabelColor = ChalkWhite
                                    ),
                                    modifier = Modifier.height(48.dp)
                                )
                            }
                        }
                        SwatchRow(clothingSwatches) { c ->
                            appearance = appearance.copy(pantsR = c.red, pantsG = c.green, pantsB = c.blue)
                        }

                        Text("Klettergurt-Farbe", style = MaterialTheme.typography.labelLarge, color = ChalkWhite)
                        SwatchRow(clothingSwatches) { c ->
                            appearance = appearance.copy(harnessR = c.red, harnessG = c.green, harnessB = c.blue)
                        }

                        Text("Kletterschuhe", style = MaterialTheme.typography.labelLarge, color = ChalkWhite)
                        SwatchRow(clothingSwatches) { c ->
                            appearance = appearance.copy(shoeR = c.red, shoeG = c.green, shoeB = c.blue)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SwatchRow(colors: List<Color>, onPick: (Color) -> Unit) {
    LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        items(colors) { c ->
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .clickable { onPick(c) }
            ) {
                Surface(
                    shape = CircleShape,
                    color = c,
                    border = BorderStroke(1.5.dp, ChalkWhite.copy(alpha = 0.55f)),
                    modifier = Modifier.size(36.dp)
                ) {}
            }
        }
    }
}

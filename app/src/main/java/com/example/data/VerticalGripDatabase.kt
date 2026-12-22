package com.example.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import com.example.model.CareerCatalog
import com.example.model.CharacterAppearance
import com.example.model.CharacterSkills
import com.example.model.GlassesStyle
import com.example.model.HairStyle
import com.example.model.MuscleGroup
import com.example.model.PantsStyle
import com.example.model.SkillType
import com.example.model.TopStyle
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "route_records")
data class RouteRecord(
    @PrimaryKey val routeId: String,
    val bestTimeMs: Long? = null,
    val bestFalls: Int? = null,
    val completedCount: Int = 0,
    val totalAttempts: Int = 0
)

@Entity(tableName = "climbers")
data class ClimberEntity(
    @PrimaryKey val characterId: String,
    val displayName: String,
    val isFemale: Boolean,
    val heightCm: Int,
    val baseFrameKg: Float,
    val ausdauer: Float,
    val kraft: Float,
    val gelenkigkeit: Float,
    val mut: Float,
    val balance: Float,
    val griffkraft: Float,
    val konzentration: Float,
    val muskelUnterarm: Float,
    val muskelOberarm: Float,
    val muskelOberschenkel: Float,
    val muskelWaden: Float,
    val muskelRumpf: Float,
    val fatKg: Float,
    val lastClimbedAtMs: Long = 0L,
    val isActive: Boolean = false,
    // Editable Character Appearance overrides
    val skinColorArgb: Int = 0,
    val hairColorArgb: Int = 0,
    val shirtColorArgb: Int = 0,
    val pantsColorArgb: Int = 0,
    val harnessColorArgb: Int = 0,
    val shoeColorArgb: Int = 0,
    val hairStyleName: String = HairStyle.SHORT_CROP.name,
    val glassesStyleName: String = GlassesStyle.NONE.name,
    val topStyleName: String = TopStyle.TSHIRT.name,
    val pantsStyleName: String = PantsStyle.LOOSE.name,
    val hasFreckles: Boolean = false,
    val hasGoatee: Boolean = false,
    val hasCustomAppearance: Boolean = false
) {
    fun toSkills(): CharacterSkills = CharacterSkills(
        ausdauer = ausdauer,
        kraft = (muskelUnterarm + muskelOberarm + muskelOberschenkel + muskelWaden + muskelRumpf) / 5f,
        gelenkigkeit = gelenkigkeit,
        mut = mut,
        balance = balance,
        griffkraft = griffkraft,
        konzentration = konzentration,
        muskelUnterarm = muskelUnterarm,
        muskelOberarm = muskelOberarm,
        muskelOberschenkel = muskelOberschenkel,
        muskelWaden = muskelWaden,
        muskelRumpf = muskelRumpf,
        fatKg = fatKg,
        baseFrameKg = baseFrameKg
    ).let { it.copy(gewicht = it.bodyWeightKg()) }

    fun toAppearance(fallback: CharacterAppearance): CharacterAppearance {
        if (!hasCustomAppearance) return fallback
        fun r(argb: Int) = ((argb ushr 16) and 0xFF) / 255f
        fun g(argb: Int) = ((argb ushr 8) and 0xFF) / 255f
        fun b(argb: Int) = (argb and 0xFF) / 255f
        return fallback.copy(
            skinR = r(skinColorArgb), skinG = g(skinColorArgb), skinB = b(skinColorArgb),
            hairR = r(hairColorArgb), hairG = g(hairColorArgb), hairB = b(hairColorArgb),
            shirtR = r(shirtColorArgb), shirtG = g(shirtColorArgb), shirtB = b(shirtColorArgb),
            pantsR = r(pantsColorArgb), pantsG = g(pantsColorArgb), pantsB = b(pantsColorArgb),
            harnessR = r(harnessColorArgb), harnessG = g(harnessColorArgb), harnessB = b(harnessColorArgb),
            shoeR = r(shoeColorArgb), shoeG = g(shoeColorArgb), shoeB = b(shoeColorArgb),
            isFemale = isFemale,
            baseHeightFactor = heightCm / 178f,
            hairStyle = runCatching { HairStyle.valueOf(hairStyleName) }.getOrDefault(fallback.hairStyle),
            glassesStyle = runCatching { GlassesStyle.valueOf(glassesStyleName) }.getOrDefault(fallback.glassesStyle),
            topStyle = runCatching { TopStyle.valueOf(topStyleName) }.getOrDefault(fallback.topStyle),
            pantsStyle = runCatching { PantsStyle.valueOf(pantsStyleName) }.getOrDefault(fallback.pantsStyle),
            hasFreckles = hasFreckles,
            hasGoatee = hasGoatee
        )
    }
}

@Dao
interface RouteRecordDao {
    @Query("SELECT * FROM route_records")
    fun observeAll(): Flow<List<RouteRecord>>

    @Query("SELECT * FROM route_records WHERE routeId = :routeId LIMIT 1")
    suspend fun getByRouteId(routeId: String): RouteRecord?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(record: RouteRecord)
}

@Dao
interface ClimberDao {
    @Query("SELECT * FROM climbers")
    fun observeAll(): Flow<List<ClimberEntity>>

    @Query("SELECT * FROM climbers WHERE characterId = :id LIMIT 1")
    suspend fun getById(id: String): ClimberEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: ClimberEntity)

    @Query("UPDATE climbers SET isActive = (characterId = :activeId)")
    suspend fun setActive(activeId: String)
}

@Database(
    entities = [RouteRecord::class, ClimberEntity::class],
    version = 1,
    exportSchema = false
)
abstract class VerticalGripDatabase : RoomDatabase() {
    abstract fun routeRecordDao(): RouteRecordDao
    abstract fun climberDao(): ClimberDao

    companion object {
        @Volatile
        private var INSTANCE: VerticalGripDatabase? = null

        fun getInstance(context: Context): VerticalGripDatabase =
            INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    VerticalGripDatabase::class.java,
                    "vertical_grip_logbook.db"
                )
                    .fallbackToDestructiveMigration(dropAllTables = true)
                    .fallbackToDestructiveMigrationOnDowngrade(dropAllTables = true)
                    .build()
                    .also { INSTANCE = it }
            }
    }
}

class RouteProgressRepository(private val dao: RouteRecordDao) {
    val allRecords: Flow<List<RouteRecord>> = dao.observeAll()

    suspend fun recordAttempt(routeId: String) {
        val existing = dao.getByRouteId(routeId) ?: RouteRecord(routeId = routeId)
        dao.upsert(existing.copy(totalAttempts = existing.totalAttempts + 1))
    }

    /** Returns Pair(isNewBest, isFirstAscent). */
    suspend fun recordSummit(routeId: String, timeMs: Long, falls: Int): Pair<Boolean, Boolean> {
        val existing = dao.getByRouteId(routeId) ?: RouteRecord(routeId = routeId)
        val isFirstAscent = existing.completedCount == 0
        val isNewBest = existing.bestTimeMs == null || timeMs < existing.bestTimeMs
        val updatedBestFalls = when {
            existing.bestFalls == null -> falls
            falls < existing.bestFalls -> falls
            else -> existing.bestFalls
        }
        dao.upsert(
            existing.copy(
                bestTimeMs = if (isNewBest) timeMs else existing.bestTimeMs,
                bestFalls = updatedBestFalls,
                completedCount = existing.completedCount + 1
            )
        )
        return isNewBest to isFirstAscent
    }
}

class ClimberRepository(private val dao: ClimberDao) {
    val allClimbers: Flow<List<ClimberEntity>> = dao.observeAll()

    private fun rgbToArgb(r: Float, g: Float, b: Float): Int {
        val ri = (r * 255f).toInt().coerceIn(0, 255)
        val gi = (g * 255f).toInt().coerceIn(0, 255)
        val bi = (b * 255f).toInt().coerceIn(0, 255)
        return (0xFF shl 24) or (ri shl 16) or (gi shl 8) or bi
    }

    fun defaultEntity(characterId: String, active: Boolean = false): ClimberEntity {
        val c = CareerCatalog.characterById(characterId)
        val base = c.baseSkills
        val app = c.appearance
        return ClimberEntity(
            characterId = c.id,
            displayName = c.name,
            isFemale = c.isFemale,
            heightCm = c.heightCm,
            baseFrameKg = base.baseFrameKg,
            ausdauer = base.ausdauer,
            kraft = base.muscleAverage,
            gelenkigkeit = base.gelenkigkeit,
            mut = base.mut,
            balance = base.balance,
            griffkraft = base.griffkraft,
            konzentration = base.konzentration,
            muskelUnterarm = base.muskelUnterarm,
            muskelOberarm = base.muskelOberarm,
            muskelOberschenkel = base.muskelOberschenkel,
            muskelWaden = base.muskelWaden,
            muskelRumpf = base.muskelRumpf,
            fatKg = base.fatKg,
            lastClimbedAtMs = System.currentTimeMillis(),
            isActive = active,
            skinColorArgb = rgbToArgb(app.skinR, app.skinG, app.skinB),
            hairColorArgb = rgbToArgb(app.hairR, app.hairG, app.hairB),
            shirtColorArgb = rgbToArgb(app.shirtR, app.shirtG, app.shirtB),
            pantsColorArgb = rgbToArgb(app.pantsR, app.pantsG, app.pantsB),
            harnessColorArgb = rgbToArgb(app.harnessR, app.harnessG, app.harnessB),
            shoeColorArgb = rgbToArgb(app.shoeR, app.shoeG, app.shoeB),
            hairStyleName = app.hairStyle.name,
            glassesStyleName = app.glassesStyle.name,
            topStyleName = app.topStyle.name,
            pantsStyleName = app.pantsStyle.name,
            hasFreckles = app.hasFreckles,
            hasGoatee = app.hasGoatee,
            hasCustomAppearance = false
        )
    }

    private fun entityWithSkills(
        existing: ClimberEntity,
        skills: CharacterSkills,
        lastClimbedAtMs: Long = existing.lastClimbedAtMs
    ): ClimberEntity = existing.copy(
        ausdauer = skills.ausdauer,
        kraft = skills.muscleAverage,
        gelenkigkeit = skills.gelenkigkeit,
        mut = skills.mut,
        balance = skills.balance,
        griffkraft = skills.griffkraft,
        konzentration = skills.konzentration,
        muskelUnterarm = skills.muskelUnterarm,
        muskelOberarm = skills.muskelOberarm,
        muskelOberschenkel = skills.muskelOberschenkel,
        muskelWaden = skills.muskelWaden,
        muskelRumpf = skills.muskelRumpf,
        fatKg = skills.fatKg,
        lastClimbedAtMs = lastClimbedAtMs
    )

    suspend fun selectClimber(characterId: String): ClimberEntity {
        val existing = dao.getById(characterId) ?: defaultEntity(characterId, active = true)
        val now = System.currentTimeMillis()
        val days = if (existing.lastClimbedAtMs > 0L) ((now - existing.lastClimbedAtMs) / 86_400_000f).coerceAtLeast(0f) else 0f
        val refreshed = if (days > 7f) {
            entityWithSkills(existing, existing.toSkills().applyDetraining(days), now)
        } else {
            existing.copy(lastClimbedAtMs = if (existing.lastClimbedAtMs <= 0L) now else existing.lastClimbedAtMs)
        }
        dao.upsert(refreshed.copy(isActive = true))
        dao.setActive(characterId)
        return refreshed.copy(isActive = true)
    }

    suspend fun saveCustomProfile(
        characterId: String,
        displayName: String,
        isFemale: Boolean,
        heightCm: Int,
        targetWeightKg: Float,
        appearance: CharacterAppearance,
        muscleMassPercent: Float? = null
    ): ClimberEntity {
        val existing = dao.getById(characterId) ?: defaultEntity(characterId, active = true)
        val beforeAvg = existing.toSkills().muscleAverage.coerceAtLeast(1f)
        val ratio = if (muscleMassPercent != null) (muscleMassPercent.coerceIn(5f, 100f) / beforeAvg) else 1f
        val newUa = if (muscleMassPercent != null) (existing.muskelUnterarm * ratio).coerceIn(5f, 100f) else existing.muskelUnterarm
        val newOa = if (muscleMassPercent != null) (existing.muskelOberarm * ratio).coerceIn(5f, 100f) else existing.muskelOberarm
        val newOs = if (muscleMassPercent != null) (existing.muskelOberschenkel * ratio).coerceIn(5f, 100f) else existing.muskelOberschenkel
        val newWd = if (muscleMassPercent != null) (existing.muskelWaden * ratio).coerceIn(5f, 100f) else existing.muskelWaden
        val newRu = if (muscleMassPercent != null) (existing.muskelRumpf * ratio).coerceIn(5f, 100f) else existing.muskelRumpf
        val newKraft = (newUa + newOa + newOs + newWd + newRu) / 5f
        val muscleKg = (newKraft / 100f) * 9.5f
        val newBaseKg = (targetWeightKg - muscleKg - existing.fatKg).coerceIn(32f, 120f)
        val updated = existing.copy(
            displayName = displayName.trim().ifEmpty { existing.displayName },
            isFemale = isFemale,
            heightCm = heightCm.coerceIn(145, 210),
            baseFrameKg = newBaseKg,
            kraft = newKraft,
            muskelUnterarm = newUa,
            muskelOberarm = newOa,
            muskelOberschenkel = newOs,
            muskelWaden = newWd,
            muskelRumpf = newRu,
            skinColorArgb = rgbToArgb(appearance.skinR, appearance.skinG, appearance.skinB),
            hairColorArgb = rgbToArgb(appearance.hairR, appearance.hairG, appearance.hairB),
            shirtColorArgb = rgbToArgb(appearance.shirtR, appearance.shirtG, appearance.shirtB),
            pantsColorArgb = rgbToArgb(appearance.pantsR, appearance.pantsG, appearance.pantsB),
            harnessColorArgb = rgbToArgb(appearance.harnessR, appearance.harnessG, appearance.harnessB),
            shoeColorArgb = rgbToArgb(appearance.shoeR, appearance.shoeG, appearance.shoeB),
            hairStyleName = appearance.hairStyle.name,
            glassesStyleName = appearance.glassesStyle.name,
            topStyleName = appearance.topStyle.name,
            pantsStyleName = appearance.pantsStyle.name,
            hasFreckles = appearance.hasFreckles,
            hasGoatee = appearance.hasGoatee,
            hasCustomAppearance = true
        )
        dao.upsert(updated)
        return updated
    }

    suspend fun resetAppearance(characterId: String): ClimberEntity {
        val existing = dao.getById(characterId) ?: return defaultEntity(characterId, active = true)
        val def = defaultEntity(characterId, active = existing.isActive)
        val updated = def.copy(
            ausdauer = existing.ausdauer,
            kraft = existing.kraft,
            gelenkigkeit = existing.gelenkigkeit,
            mut = existing.mut,
            balance = existing.balance,
            griffkraft = existing.griffkraft,
            konzentration = existing.konzentration,
            muskelUnterarm = existing.muskelUnterarm,
            muskelOberarm = existing.muskelOberarm,
            muskelOberschenkel = existing.muskelOberschenkel,
            muskelWaden = existing.muskelWaden,
            muskelRumpf = existing.muskelRumpf,
            fatKg = existing.fatKg,
            lastClimbedAtMs = existing.lastClimbedAtMs
        )
        dao.upsert(updated)
        return updated
    }

    suspend fun applySkillGains(
        characterId: String,
        gains: Map<SkillType, Float>,
        muscleGains: Map<MuscleGroup, Float> = emptyMap(),
        fatDeltaKg: Float = 0f
    ): Pair<CharacterSkills, CharacterSkills> {
        val existing = dao.getById(characterId) ?: defaultEntity(characterId, active = true)
        val before = existing.toSkills()
        var skills = before
        for ((skill, delta) in gains) {
            if (delta > 0f && skill != SkillType.KRAFT && skill != SkillType.GEWICHT) {
                skills = skills.add(skill, delta)
            } else if (delta > 0f && skill == SkillType.KRAFT && muscleGains.isEmpty()) {
                skills = skills.add(skill, delta)
            }
        }
        for ((group, delta) in muscleGains) {
            if (delta > 0f) skills = skills.addMuscle(group, delta)
        }
        if (fatDeltaKg != 0f) skills = skills.adjustFat(fatDeltaKg)
        val updated = entityWithSkills(existing, skills, lastClimbedAtMs = System.currentTimeMillis())
        dao.upsert(updated)
        return before to skills
    }

    suspend fun applySkillPenalties(
        characterId: String,
        penalties: Map<SkillType, Float>
    ): Pair<CharacterSkills, CharacterSkills> {
        val existing = dao.getById(characterId) ?: defaultEntity(characterId, active = true)
        val before = existing.toSkills()
        var skills = before
        for ((skill, delta) in penalties) {
            if (delta < 0f && skill != SkillType.GEWICHT) {
                skills = skills.add(skill, delta)
            }
        }
        val updated = entityWithSkills(existing, skills, lastClimbedAtMs = System.currentTimeMillis())
        dao.upsert(updated)
        return before to skills
    }
}

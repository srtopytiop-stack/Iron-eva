package com.example.data.local

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.net.Uri
import com.example.data.DefaultRoster
import com.example.model.FighterDNA
import com.example.model.FightingStyle
import com.example.model.HairStyle
import com.example.model.VisorStyle
import com.example.model.WeaponType
import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import kotlin.math.abs

@JsonClass(generateAdapter = true)
data class ExportPayload(
    val version: Int = 1,
    val fighters: List<FighterExportItem>
)

@JsonClass(generateAdapter = true)
data class FighterExportItem(
    val id: String,
    val name: String,
    val title: String,
    val style: String,
    val height: Float,
    val shoulderWidth: Float,
    val torsoBulk: Float,
    val armThickness: Float,
    val legLength: Float,
    val stanceLean: Float,
    val skinArgb: Long,
    val primaryArgb: Long,
    val secondaryArgb: Long,
    val accentArgb: Long,
    val hairArgb: Long,
    val beltArgb: Long,
    val hairStyle: String,
    val visorStyle: String,
    val weaponType: String,
    val scarfLength: Float,
    val beltTailLength: Float,
    val hasCape: Boolean,
    val launcherStyle: String,
    val sweepStyle: String,
    val homingStyle: String,
    val armorStyle: String,
    val throwStyle: String,
    val rageStyle: String
)

class ForgeRepository(
    private val context: Context,
    private val dao: ForgeDao
) {
    private val moshi: Moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()

    private val exportAdapter = moshi.adapter(ExportPayload::class.java).indent("  ")

    val customFighters: Flow<List<FighterDNA>> = dao.observeCustomFighters().map { list ->
        list.map { it.toDomain() }
    }

    val recentMatches: Flow<List<MatchRecordEntity>> = dao.observeRecentMatches()

    val settings: Flow<AppSettingsEntity> = dao.observeSettings().map { it ?: AppSettingsEntity() }

    suspend fun saveFighter(dna: FighterDNA) {
        dao.upsertFighter(dna.toEntity())
    }

    suspend fun deleteFighter(id: String) {
        dao.deleteFighterById(id)
    }

    suspend fun saveMatchRecord(record: MatchRecordEntity) {
        dao.insertMatchRecord(record)
    }

    suspend fun saveSettings(settings: AppSettingsEntity) {
        dao.saveSettings(settings)
    }

    suspend fun resetAllData() {
        dao.deleteAllCustomFighters()
        dao.clearMatchRecords()
        dao.saveSettings(AppSettingsEntity())
    }

    suspend fun exportCustomFightersJson(): String = withContext(Dispatchers.IO) {
        val entities = dao.observeCustomFighters().first()
        val payload = ExportPayload(
            version = 1,
            fighters = entities.map { e ->
                FighterExportItem(
                    id = e.id, name = e.name, title = e.title, style = e.style,
                    height = e.height, shoulderWidth = e.shoulderWidth, torsoBulk = e.torsoBulk,
                    armThickness = e.armThickness, legLength = e.legLength, stanceLean = e.stanceLean,
                    skinArgb = e.skinArgb, primaryArgb = e.primaryArgb, secondaryArgb = e.secondaryArgb,
                    accentArgb = e.accentArgb, hairArgb = e.hairArgb, beltArgb = e.beltArgb,
                    hairStyle = e.hairStyle, visorStyle = e.visorStyle, weaponType = e.weaponType,
                    scarfLength = e.scarfLength, beltTailLength = e.beltTailLength, hasCape = e.hasCape,
                    launcherStyle = e.launcherStyle, sweepStyle = e.sweepStyle, homingStyle = e.homingStyle,
                    armorStyle = e.armorStyle, throwStyle = e.throwStyle, rageStyle = e.rageStyle
                )
            }
        )
        exportAdapter.toJson(payload)
    }

    suspend fun importCustomFightersJson(rawJson: String): Int = withContext(Dispatchers.IO) {
        val parsed = exportAdapter.fromJson(rawJson) ?: return@withContext 0
        var count = 0
        for (item in parsed.fighters) {
            dao.upsertFighter(
                CustomFighterEntity(
                    id = item.id, name = item.name.take(18), title = item.title.take(28),
                    style = item.style,
                    height = item.height.coerceIn(0.84f, 1.24f),
                    shoulderWidth = item.shoulderWidth.coerceIn(0.82f, 1.38f),
                    torsoBulk = item.torsoBulk.coerceIn(0.80f, 1.38f),
                    armThickness = item.armThickness.coerceIn(0.80f, 1.38f),
                    legLength = item.legLength.coerceIn(0.85f, 1.22f),
                    stanceLean = item.stanceLean.coerceIn(-0.08f, 0.36f),
                    skinArgb = item.skinArgb, primaryArgb = item.primaryArgb,
                    secondaryArgb = item.secondaryArgb, accentArgb = item.accentArgb,
                    hairArgb = item.hairArgb, beltArgb = item.beltArgb,
                    hairStyle = item.hairStyle, visorStyle = item.visorStyle, weaponType = item.weaponType,
                    scarfLength = item.scarfLength.coerceIn(0f, 1f),
                    beltTailLength = item.beltTailLength.coerceIn(0f, 1f),
                    hasCape = item.hasCape, portraitPath = null,
                    launcherStyle = item.launcherStyle, sweepStyle = item.sweepStyle,
                    homingStyle = item.homingStyle, armorStyle = item.armorStyle,
                    throwStyle = item.throwStyle, rageStyle = item.rageStyle
                )
            )
            count++
        }
        count
    }

    /**
     * Copies a zero-permission Photo Picker image into app-private storage with optional chroma-key cleanup.
     */
    suspend fun savePortraitFromUri(
        uri: Uri,
        fighterId: String,
        removeChromaBg: Boolean
    ): String? = withContext(Dispatchers.IO) {
        try {
            val stream = context.contentResolver.openInputStream(uri) ?: return@withContext null
            val decoded = stream.use { BitmapFactory.decodeStream(it) } ?: return@withContext null
            val scaled = Bitmap.createScaledBitmap(decoded, 256, 256, true)
            val outputBmp = if (removeChromaBg) applyChromaKey(scaled) else scaled

            val dir = File(context.filesDir, "portraits").apply { mkdirs() }
            val file = File(dir, "${fighterId}.png")
            FileOutputStream(file).use { out ->
                outputBmp.compress(Bitmap.CompressFormat.PNG, 92, out)
            }
            if (scaled !== decoded) decoded.recycle()
            if (outputBmp !== scaled) scaled.recycle()
            outputBmp.recycle()
            file.absolutePath
        } catch (_: Exception) {
            null
        }
    }

    private fun applyChromaKey(src: Bitmap): Bitmap {
        val w = src.width
        val h = src.height
        val out = src.copy(Bitmap.Config.ARGB_8888, true)
        val pixels = IntArray(w * h)
        out.getPixels(pixels, 0, w, 0, 0, w, h)
        val key = pixels[0]
        val kr = Color.red(key)
        val kg = Color.green(key)
        val kb = Color.blue(key)

        for (i in pixels.indices) {
            val p = pixels[i]
            val r = Color.red(p)
            val g = Color.green(p)
            val b = Color.blue(p)
            val dist = abs(r - kr) + abs(g - kg) + abs(b - kb)
            val isGreenScreen = g > 135 && g > r + 40 && g > b + 40
            if (dist < 62 || isGreenScreen) {
                pixels[i] = Color.TRANSPARENT
            }
        }
        out.setPixels(pixels, 0, w, 0, 0, w, h)
        return out
    }

    private fun CustomFighterEntity.toDomain(): FighterDNA {
        val baseStyle = enumOrDefault(style, FightingStyle.IRON_KARATE)
        val lStyle = enumOrDefault(launcherStyle, baseStyle)
        val sStyle = enumOrDefault(sweepStyle, baseStyle)
        val hStyle = enumOrDefault(homingStyle, baseStyle)
        val aStyle = enumOrDefault(armorStyle, baseStyle)
        val tStyle = enumOrDefault(throwStyle, baseStyle)
        val rStyle = enumOrDefault(rageStyle, baseStyle)
        return FighterDNA(
            id = id,
            name = name,
            title = title,
            style = baseStyle,
            isCustom = true,
            height = height,
            shoulderWidth = shoulderWidth,
            torsoBulk = torsoBulk,
            armThickness = armThickness,
            legLength = legLength,
            stanceLean = stanceLean,
            skinArgb = skinArgb,
            primaryArgb = primaryArgb,
            secondaryArgb = secondaryArgb,
            accentArgb = accentArgb,
            hairArgb = hairArgb,
            beltArgb = beltArgb,
            hairStyle = enumOrDefault(hairStyle, HairStyle.SPIKED),
            visorStyle = enumOrDefault(visorStyle, VisorStyle.HEADBAND),
            weaponType = enumOrDefault(weaponType, WeaponType.NONE),
            scarfLength = scarfLength,
            beltTailLength = beltTailLength,
            hasCape = hasCape,
            portraitPath = portraitPath,
            launcherStyle = lStyle,
            sweepStyle = sStyle,
            homingStyle = hStyle,
            armorStyle = aStyle,
            throwStyle = tStyle,
            rageStyle = rStyle,
            moves = DefaultRoster.buildMoveset(baseStyle, lStyle, sStyle, hStyle, aStyle, tStyle, rStyle)
        )
    }

    private fun FighterDNA.toEntity(): CustomFighterEntity = CustomFighterEntity(
        id = id,
        name = name,
        title = title,
        style = style.name,
        height = height,
        shoulderWidth = shoulderWidth,
        torsoBulk = torsoBulk,
        armThickness = armThickness,
        legLength = legLength,
        stanceLean = stanceLean,
        skinArgb = skinArgb,
        primaryArgb = primaryArgb,
        secondaryArgb = secondaryArgb,
        accentArgb = accentArgb,
        hairArgb = hairArgb,
        beltArgb = beltArgb,
        hairStyle = hairStyle.name,
        visorStyle = visorStyle.name,
        weaponType = weaponType.name,
        scarfLength = scarfLength,
        beltTailLength = beltTailLength,
        hasCape = hasCape,
        portraitPath = portraitPath,
        launcherStyle = launcherStyle.name,
        sweepStyle = sweepStyle.name,
        homingStyle = homingStyle.name,
        armorStyle = armorStyle.name,
        throwStyle = throwStyle.name,
        rageStyle = rageStyle.name
    )

    private inline fun <reified T : Enum<T>> enumOrDefault(name: String, default: T): T {
        return try {
            enumValueOf<T>(name)
        } catch (_: IllegalArgumentException) {
            default
        }
    }
}

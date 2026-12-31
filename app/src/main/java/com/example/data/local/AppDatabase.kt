package com.example.data.local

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
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "custom_fighters")
data class CustomFighterEntity(
    @PrimaryKey val id: String,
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
    val portraitPath: String?,
    val launcherStyle: String,
    val sweepStyle: String,
    val homingStyle: String,
    val armorStyle: String,
    val throwStyle: String,
    val rageStyle: String,
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "match_records")
data class MatchRecordEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val mode: String,
    val p1Name: String,
    val p2Name: String,
    val stageId: String,
    val p1Won: Boolean,
    val maxCombo: Int,
    val counterHits: Int,
    val damageDealt: Int,
    val durationSeconds: Int,
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(tableName = "app_settings")
data class AppSettingsEntity(
    @PrimaryKey val id: Int = 1,
    val languageCode: String = "en",
    val sfxVolume: Float = 0.85f,
    val bgmVolume: Float = 0.35f,
    val graphicsQuality: String = "HIGH",
    val hapticsEnabled: Boolean = true,
    val aiDifficulty: String = "NORMAL",
    val buttonScale: Float = 1.0f,
    val showHitboxesDefault: Boolean = false
)

@Dao
interface ForgeDao {
    @Query("SELECT * FROM custom_fighters ORDER BY updatedAt DESC")
    fun observeCustomFighters(): Flow<List<CustomFighterEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertFighter(entity: CustomFighterEntity)

    @Query("DELETE FROM custom_fighters WHERE id = :id")
    suspend fun deleteFighterById(id: String)

    @Query("DELETE FROM custom_fighters")
    suspend fun deleteAllCustomFighters()

    @Query("SELECT * FROM match_records ORDER BY timestamp DESC LIMIT 25")
    fun observeRecentMatches(): Flow<List<MatchRecordEntity>>

    @Insert
    suspend fun insertMatchRecord(record: MatchRecordEntity)

    @Query("DELETE FROM match_records")
    suspend fun clearMatchRecords()

    @Query("SELECT * FROM app_settings WHERE id = 1")
    fun observeSettings(): Flow<AppSettingsEntity?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveSettings(settings: AppSettingsEntity)
}

@Database(
    entities = [
        CustomFighterEntity::class,
        MatchRecordEntity::class,
        AppSettingsEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun forgeDao(): ForgeDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getInstance(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "iron_fist_forge.db"
                )
                    .fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}

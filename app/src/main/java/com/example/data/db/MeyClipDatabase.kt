package com.example.data.db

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
import com.example.data.TimelineProject
import kotlinx.coroutines.flow.Flow
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Entity(tableName = "animation_projects")
data class AnimationProjectEntity(
    @PrimaryKey val id: String,
    val title: String,
    val slug: String,
    val worldPreset: String,
    val moodPreset: String,
    val durationSec: Float,
    val projectJson: String,
    val lastRenderedMp4Path: String? = null,
    val lastThumbnailPath: String? = null,
    val updatedAtMs: Long = System.currentTimeMillis()
)

@Dao
interface ProjectDao {
    @Query("SELECT * FROM animation_projects ORDER BY updatedAtMs DESC")
    fun observeProjects(): Flow<List<AnimationProjectEntity>>

    @Query("SELECT COUNT(*) FROM animation_projects")
    suspend fun countProjects(): Int

    @Query("SELECT * FROM animation_projects WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): AnimationProjectEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProject(project: AnimationProjectEntity)

    @Query("DELETE FROM animation_projects WHERE id = :id")
    suspend fun deleteById(id: String)
}

@Database(
    entities = [AnimationProjectEntity::class],
    version = 1,
    exportSchema = false
)
abstract class MeyClipDatabase : RoomDatabase() {
    abstract fun projectDao(): ProjectDao

    companion object {
        @Volatile
        private var INSTANCE: MeyClipDatabase? = null

        fun getInstance(context: Context): MeyClipDatabase {
            return INSTANCE ?: synchronized(this) {
                val db = Room.databaseBuilder(
                    context.applicationContext,
                    MeyClipDatabase::class.java,
                    "mey_clip_projects.db"
                ).fallbackToDestructiveMigration(dropAllTables = true).build()
                INSTANCE = db
                db
            }
        }
    }
}

class ProjectRepository(private val dao: ProjectDao) {
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    val projects: Flow<List<AnimationProjectEntity>> = dao.observeProjects()

    suspend fun ensureSeedProjects() {
        if (dao.countProjects() == 0) {
            saveProject(TimelineProject())
            saveProject(TimelineProject.defaultScienceLabProject())
        }
    }

    suspend fun saveProject(
        project: TimelineProject,
        renderedMp4Path: String? = null,
        thumbnailPath: String? = null
    ) {
        val existing = dao.getById(project.id)
        val entity = AnimationProjectEntity(
            id = project.id,
            title = project.title,
            slug = project.slug,
            worldPreset = project.worldPreset.name,
            moodPreset = project.moodPreset.name,
            durationSec = project.totalDurationSec,
            projectJson = json.encodeToString(project),
            lastRenderedMp4Path = renderedMp4Path ?: existing?.lastRenderedMp4Path,
            lastThumbnailPath = thumbnailPath ?: existing?.lastThumbnailPath,
            updatedAtMs = System.currentTimeMillis()
        )
        dao.upsertProject(entity)
    }

    suspend fun duplicateProject(sourceId: String): TimelineProject? {
        val source = dao.getById(sourceId) ?: return null
        val decoded = decodeProject(source.projectJson)
        val newId = "proj_${System.currentTimeMillis()}"
        val copy = decoded.copy(
            id = newId,
            title = "${decoded.title} (ច្បាប់ចម្លង)",
            slug = "${decoded.slug}-copy"
        )
        saveProject(copy)
        return copy
    }

    suspend fun deleteProject(id: String) {
        dao.deleteById(id)
    }

    fun decodeProject(projectJson: String): TimelineProject {
        return runCatching {
            json.decodeFromString<TimelineProject>(projectJson)
        }.getOrElse { TimelineProject() }
    }
}

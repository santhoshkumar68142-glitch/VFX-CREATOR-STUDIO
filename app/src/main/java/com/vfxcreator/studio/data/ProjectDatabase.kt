package com.vfxcreator.studio.data

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

data class StudioProject(
    val id: Long,
    val name: String,
    val createdAt: Long,
    val updatedAt: Long,
    val mediaUri: String?,
    val trimStartMs: Long,
    val trimEndMs: Long
)

class ProjectDatabase(context: Context) : SQLiteOpenHelper(
    context.applicationContext,
    DATABASE_NAME,
    null,
    DATABASE_VERSION
) {
    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE $TABLE_PROJECTS (
                $COLUMN_ID INTEGER PRIMARY KEY AUTOINCREMENT,
                $COLUMN_NAME TEXT NOT NULL,
                $COLUMN_CREATED_AT INTEGER NOT NULL,
                $COLUMN_UPDATED_AT INTEGER NOT NULL,
                $COLUMN_MEDIA_URI TEXT,
                $COLUMN_TRIM_START_MS INTEGER NOT NULL DEFAULT 0,
                $COLUMN_TRIM_END_MS INTEGER NOT NULL DEFAULT 0
            )
            """.trimIndent()
        )
        createClipsTable(db)
        createCreativeTables(db)
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        if (oldVersion < 2) {
            db.execSQL("ALTER TABLE $TABLE_PROJECTS ADD COLUMN $COLUMN_MEDIA_URI TEXT")
        }
        if (oldVersion < 3) {
            db.execSQL("ALTER TABLE $TABLE_PROJECTS ADD COLUMN $COLUMN_TRIM_START_MS INTEGER NOT NULL DEFAULT 0")
            db.execSQL("ALTER TABLE $TABLE_PROJECTS ADD COLUMN $COLUMN_TRIM_END_MS INTEGER NOT NULL DEFAULT 0")
        }
        if (oldVersion < 4) {
            createClipsTable(db)
            db.execSQL(
                """
                INSERT INTO $TABLE_CLIPS (
                    $CLIP_PROJECT_ID, $CLIP_MEDIA_URI, $CLIP_SOURCE_IN, $CLIP_SOURCE_OUT,
                    $CLIP_TIMELINE_START, $CLIP_SPEED, $CLIP_VOLUME, $CLIP_TRACK_INDEX, $CLIP_CREATED_AT
                )
                SELECT $COLUMN_ID, $COLUMN_MEDIA_URI, 0, 0, 0, 1.0, 1.0, 0, $COLUMN_UPDATED_AT
                FROM $TABLE_PROJECTS
                WHERE $COLUMN_MEDIA_URI IS NOT NULL
                  AND NOT EXISTS (
                      SELECT 1 FROM $TABLE_CLIPS
                      WHERE $CLIP_PROJECT_ID = $TABLE_PROJECTS.$COLUMN_ID
                  )
                """.trimIndent()
            )
        }
        if (oldVersion < 5) createCreativeTables(db)
    }

    private fun createClipsTable(db: SQLiteDatabase) {
        db.execSQL("""
            CREATE TABLE IF NOT EXISTS $TABLE_CLIPS (
                $CLIP_ID INTEGER PRIMARY KEY AUTOINCREMENT,
                $CLIP_PROJECT_ID INTEGER NOT NULL,
                $CLIP_MEDIA_URI TEXT NOT NULL,
                $CLIP_SOURCE_IN INTEGER NOT NULL DEFAULT 0,
                $CLIP_SOURCE_OUT INTEGER NOT NULL DEFAULT 0,
                $CLIP_TIMELINE_START INTEGER NOT NULL DEFAULT 0,
                $CLIP_SPEED REAL NOT NULL DEFAULT 1.0,
                $CLIP_VOLUME REAL NOT NULL DEFAULT 1.0,
                $CLIP_TRACK_INDEX INTEGER NOT NULL DEFAULT 0,
                $CLIP_CREATED_AT INTEGER NOT NULL,
                FOREIGN KEY($CLIP_PROJECT_ID) REFERENCES $TABLE_PROJECTS($COLUMN_ID) ON DELETE CASCADE
            )
        """.trimIndent())
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_clips_project ON $TABLE_CLIPS($CLIP_PROJECT_ID, $CLIP_TIMELINE_START)")
    }

    private fun createCreativeTables(db: SQLiteDatabase) {
        db.execSQL("""
            CREATE TABLE IF NOT EXISTS studio_tracks (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                project_id INTEGER NOT NULL,
                name TEXT NOT NULL,
                track_type TEXT NOT NULL,
                track_index INTEGER NOT NULL,
                is_muted INTEGER NOT NULL DEFAULT 0,
                is_hidden INTEGER NOT NULL DEFAULT 0,
                is_locked INTEGER NOT NULL DEFAULT 0,
                FOREIGN KEY(project_id) REFERENCES projects(id) ON DELETE CASCADE
            )
        """.trimIndent())
        db.execSQL("""
            CREATE TABLE IF NOT EXISTS studio_layers (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                project_id INTEGER NOT NULL,
                track_id INTEGER NOT NULL,
                layer_type TEXT NOT NULL,
                name TEXT NOT NULL,
                payload_json TEXT NOT NULL DEFAULT '{}',
                start_ms INTEGER NOT NULL DEFAULT 0,
                duration_ms INTEGER NOT NULL DEFAULT 0,
                FOREIGN KEY(project_id) REFERENCES projects(id) ON DELETE CASCADE,
                FOREIGN KEY(track_id) REFERENCES studio_tracks(id) ON DELETE CASCADE
            )
        """.trimIndent())
        db.execSQL("""
            CREATE TABLE IF NOT EXISTS studio_keyframes (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                project_id INTEGER NOT NULL,
                layer_id INTEGER NOT NULL,
                property TEXT NOT NULL,
                time_ms INTEGER NOT NULL,
                value REAL NOT NULL,
                interpolation TEXT NOT NULL DEFAULT 'LINEAR',
                FOREIGN KEY(project_id) REFERENCES projects(id) ON DELETE CASCADE,
                FOREIGN KEY(layer_id) REFERENCES studio_layers(id) ON DELETE CASCADE
            )
        """.trimIndent())
        db.execSQL("""
            CREATE TABLE IF NOT EXISTS studio_effects (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                project_id INTEGER NOT NULL,
                layer_id INTEGER,
                effect_type TEXT NOT NULL,
                parameters_json TEXT NOT NULL DEFAULT '{}',
                is_enabled INTEGER NOT NULL DEFAULT 1,
                order_index INTEGER NOT NULL DEFAULT 0,
                FOREIGN KEY(project_id) REFERENCES projects(id) ON DELETE CASCADE,
                FOREIGN KEY(layer_id) REFERENCES studio_layers(id) ON DELETE CASCADE
            )
        """.trimIndent())
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_studio_tracks_project ON studio_tracks(project_id, track_index)")
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_studio_layers_track ON studio_layers(track_id, start_ms)")
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_studio_keyframes_layer ON studio_keyframes(layer_id, property, time_ms)")
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_studio_effects_project ON studio_effects(project_id, order_index)")
    }

        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS $TABLE_CLIPS (
                $CLIP_ID INTEGER PRIMARY KEY AUTOINCREMENT,
                $CLIP_PROJECT_ID INTEGER NOT NULL,
                $CLIP_MEDIA_URI TEXT NOT NULL,
                $CLIP_SOURCE_IN INTEGER NOT NULL DEFAULT 0,
                $CLIP_SOURCE_OUT INTEGER NOT NULL DEFAULT 0,
                $CLIP_TIMELINE_START INTEGER NOT NULL DEFAULT 0,
                $CLIP_SPEED REAL NOT NULL DEFAULT 1.0,
                $CLIP_VOLUME REAL NOT NULL DEFAULT 1.0,
                $CLIP_TRACK_INDEX INTEGER NOT NULL DEFAULT 0,
                $CLIP_CREATED_AT INTEGER NOT NULL,
                FOREIGN KEY($CLIP_PROJECT_ID) REFERENCES $TABLE_PROJECTS($COLUMN_ID) ON DELETE CASCADE
            )
            """.trimIndent()
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_clips_project ON $TABLE_CLIPS($CLIP_PROJECT_ID, $CLIP_TIMELINE_START)")
    }

    fun getProjects(): List<StudioProject> {
        val projects = mutableListOf<StudioProject>()
        readableDatabase.query(
            TABLE_PROJECTS,
            arrayOf(COLUMN_ID, COLUMN_NAME, COLUMN_CREATED_AT, COLUMN_UPDATED_AT, COLUMN_MEDIA_URI, COLUMN_TRIM_START_MS, COLUMN_TRIM_END_MS),
            null, null, null, null, "$COLUMN_UPDATED_AT DESC"
        ).use { cursor ->
            while (cursor.moveToNext()) {
                projects += StudioProject(
                    id = cursor.getLong(0),
                    name = cursor.getString(1),
                    createdAt = cursor.getLong(2),
                    updatedAt = cursor.getLong(3),
                    mediaUri = if (cursor.isNull(4)) null else cursor.getString(4),
                    trimStartMs = cursor.getLong(5),
                    trimEndMs = cursor.getLong(6)
                )
            }
        }
        return projects
    }

    fun getClips(projectId: Long): List<ProjectClip> {
        val clips = mutableListOf<ProjectClip>()
        readableDatabase.query(
            TABLE_CLIPS,
            arrayOf(CLIP_ID, CLIP_PROJECT_ID, CLIP_MEDIA_URI, CLIP_SOURCE_IN, CLIP_SOURCE_OUT,
                CLIP_TIMELINE_START, CLIP_SPEED, CLIP_VOLUME, CLIP_TRACK_INDEX, CLIP_CREATED_AT),
            "$CLIP_PROJECT_ID = ?", arrayOf(projectId.toString()), null, null,
            "$CLIP_TIMELINE_START ASC, $CLIP_ID ASC"
        ).use { cursor ->
            while (cursor.moveToNext()) {
                clips += ProjectClip(
                    id = cursor.getLong(0),
                    projectId = cursor.getLong(1),
                    mediaUri = cursor.getString(2),
                    sourceInMs = cursor.getLong(3),
                    sourceOutMs = cursor.getLong(4),
                    timelineStartMs = cursor.getLong(5),
                    speed = cursor.getFloat(6),
                    volume = cursor.getFloat(7),
                    trackIndex = cursor.getInt(8),
                    createdAt = cursor.getLong(9)
                )
            }
        }
        return clips
    }

    fun createProject(name: String): Long {
        val now = System.currentTimeMillis()
        val values = ContentValues().apply {
            put(COLUMN_NAME, name.trim())
            put(COLUMN_CREATED_AT, now)
            put(COLUMN_UPDATED_AT, now)
        }
        return writableDatabase.insertOrThrow(TABLE_PROJECTS, null, values)
    }

    fun updateProjectMedia(projectId: Long, mediaUri: String, durationMs: Long = 0L) {
        val db = writableDatabase
        db.beginTransaction()
        try {
            val values = ContentValues().apply {
                put(COLUMN_MEDIA_URI, mediaUri)
                put(COLUMN_UPDATED_AT, System.currentTimeMillis())
            }
            db.update(TABLE_PROJECTS, values, "$COLUMN_ID = ?", arrayOf(projectId.toString()))
            db.delete(TABLE_CLIPS, "$CLIP_PROJECT_ID = ?", arrayOf(projectId.toString()))
            val clip = ContentValues().apply {
                put(CLIP_PROJECT_ID, projectId)
                put(CLIP_MEDIA_URI, mediaUri)
                put(CLIP_SOURCE_IN, 0L)
                put(CLIP_SOURCE_OUT, durationMs.coerceAtLeast(0L))
                put(CLIP_TIMELINE_START, 0L)
                put(CLIP_SPEED, 1f)
                put(CLIP_VOLUME, 1f)
                put(CLIP_TRACK_INDEX, 0)
                put(CLIP_CREATED_AT, System.currentTimeMillis())
            }
            db.insertOrThrow(TABLE_CLIPS, null, clip)
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    fun appendClip(projectId: Long, mediaUri: String, durationMs: Long): Long {
        val db = writableDatabase
        db.beginTransaction()
        try {
            val existing = getClips(projectId)
            val timelineEnd = existing.maxOfOrNull { clip ->
                val duration = if (clip.sourceOutMs > clip.sourceInMs) {
                    ((clip.sourceOutMs - clip.sourceInMs) / clip.speed.coerceAtLeast(0.01f)).toLong()
                } else {
                    0L
                }
                clip.timelineStartMs + duration
            } ?: 0L
            val values = ContentValues().apply {
                put(CLIP_PROJECT_ID, projectId)
                put(CLIP_MEDIA_URI, mediaUri)
                put(CLIP_SOURCE_IN, 0L)
                put(CLIP_SOURCE_OUT, durationMs.coerceAtLeast(0L))
                put(CLIP_TIMELINE_START, timelineEnd)
                put(CLIP_SPEED, 1f)
                put(CLIP_VOLUME, 1f)
                put(CLIP_TRACK_INDEX, 0)
                put(CLIP_CREATED_AT, System.currentTimeMillis())
            }
            val id = db.insertOrThrow(TABLE_CLIPS, null, values)
            db.setTransactionSuccessful()
            return id
        } finally {
            db.endTransaction()
        }
    }

    fun splitClip(projectId: Long, clipId: Long, splitAtMs: Long, sourceDurationMs: Long): Boolean {
        val db = writableDatabase
        db.beginTransaction()
        try {
            val clip = getClips(projectId).firstOrNull { it.id == clipId } ?: return false
            val effectiveOut = if (clip.sourceOutMs > clip.sourceInMs) clip.sourceOutMs else sourceDurationMs
            if (splitAtMs <= clip.sourceInMs || splitAtMs >= effectiveOut) return false

            val rightTimelineStart = clip.timelineStartMs +
                ((splitAtMs - clip.sourceInMs) / clip.speed.coerceAtLeast(0.01f)).toLong()

            val leftValues = ContentValues().apply {
                put(CLIP_SOURCE_OUT, splitAtMs)
            }
            db.update(TABLE_CLIPS, leftValues, "$CLIP_ID = ?", arrayOf(clipId.toString()))

            val rightValues = ContentValues().apply {
                put(CLIP_PROJECT_ID, projectId)
                put(CLIP_MEDIA_URI, clip.mediaUri)
                put(CLIP_SOURCE_IN, splitAtMs)
                put(CLIP_SOURCE_OUT, effectiveOut)
                put(CLIP_TIMELINE_START, rightTimelineStart)
                put(CLIP_SPEED, clip.speed)
                put(CLIP_VOLUME, clip.volume)
                put(CLIP_TRACK_INDEX, clip.trackIndex)
                put(CLIP_CREATED_AT, System.currentTimeMillis())
            }
            db.insertOrThrow(TABLE_CLIPS, null, rightValues)
            db.setTransactionSuccessful()
            return true
        } finally {
            db.endTransaction()
        }
    }

    fun deleteClip(projectId: Long, clipId: Long): Boolean {
        return writableDatabase.delete(
            TABLE_CLIPS,
            "$CLIP_ID = ? AND $CLIP_PROJECT_ID = ?",
            arrayOf(clipId.toString(), projectId.toString())
        ) > 0
    }

    fun reorderClip(projectId: Long, clipId: Long, direction: Int, sourceDurationMs: Long): Boolean {
        if (direction != -1 && direction != 1) return false
        val db = writableDatabase
        db.beginTransaction()
        try {
            val clips = getClips(projectId).toMutableList()
            val index = clips.indexOfFirst { it.id == clipId }
            val targetIndex = index + direction
            if (index < 0 || targetIndex !in clips.indices) return false

            val selected = clips.removeAt(index)
            clips.add(targetIndex, selected)
            var timelinePosition = 0L
            clips.forEach { clip ->
                val values = ContentValues().apply {
                    put(CLIP_TIMELINE_START, timelinePosition)
                }
                db.update(TABLE_CLIPS, values, "$CLIP_ID = ?", arrayOf(clip.id.toString()))
                val clipOut = if (clip.sourceOutMs > clip.sourceInMs) clip.sourceOutMs else sourceDurationMs
                val sourceLength = (clipOut - clip.sourceInMs).coerceAtLeast(0L)
                timelinePosition += (sourceLength / clip.speed.coerceAtLeast(0.01f)).toLong()
            }
            db.setTransactionSuccessful()
            return true
        } finally {
            db.endTransaction()
        }
    }

    fun updateClipSettings(projectId: Long, clipId: Long, speed: Float, volume: Float): Boolean {
        val values = ContentValues().apply {
            put(CLIP_SPEED, speed.coerceIn(0.25f, 4f))
            put(CLIP_VOLUME, volume.coerceIn(0f, 1f))
        }
        return writableDatabase.update(
            TABLE_CLIPS,
            values,
            "$CLIP_ID = ? AND $CLIP_PROJECT_ID = ?",
            arrayOf(clipId.toString(), projectId.toString())
        ) > 0
    }

    fun updateProjectTrim(projectId: Long, startMs: Long, endMs: Long) {
        val values = ContentValues().apply {
            put(COLUMN_TRIM_START_MS, startMs.coerceAtLeast(0L))
            put(COLUMN_TRIM_END_MS, endMs.coerceAtLeast(0L))
            put(COLUMN_UPDATED_AT, System.currentTimeMillis())
        }
        writableDatabase.update(TABLE_PROJECTS, values, "$COLUMN_ID = ?", arrayOf(projectId.toString()))
    }

    fun deleteProject(projectId: Long): Boolean {
        val db = writableDatabase
        db.beginTransaction()
        return try {
            db.delete(TABLE_CLIPS, "$CLIP_PROJECT_ID = ?", arrayOf(projectId.toString()))
            val deleted = db.delete(TABLE_PROJECTS, "$COLUMN_ID = ?", arrayOf(projectId.toString())) > 0
            db.setTransactionSuccessful()
            deleted
        } finally {
            db.endTransaction()
        }
    }

    companion object {
        private const val DATABASE_NAME = "vfx_creator_studio.db"
        private const val DATABASE_VERSION = 5
        private const val TABLE_PROJECTS = "projects"
        private const val TABLE_CLIPS = "project_clips"
        private const val COLUMN_ID = "id"
        private const val COLUMN_NAME = "name"
        private const val COLUMN_CREATED_AT = "created_at"
        private const val COLUMN_UPDATED_AT = "updated_at"
        private const val COLUMN_MEDIA_URI = "media_uri"
        private const val COLUMN_TRIM_START_MS = "trim_start_ms"
        private const val COLUMN_TRIM_END_MS = "trim_end_ms"
        private const val CLIP_ID = "id"
        private const val CLIP_PROJECT_ID = "project_id"
        private const val CLIP_MEDIA_URI = "media_uri"
        private const val CLIP_SOURCE_IN = "source_in_ms"
        private const val CLIP_SOURCE_OUT = "source_out_ms"
        private const val CLIP_TIMELINE_START = "timeline_start_ms"
        private const val CLIP_SPEED = "speed"
        private const val CLIP_VOLUME = "volume"
        private const val CLIP_TRACK_INDEX = "track_index"
        private const val CLIP_CREATED_AT = "created_at"
    }
}

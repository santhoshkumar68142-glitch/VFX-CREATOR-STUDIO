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
    override fun onConfigure(db: SQLiteDatabase) {
        super.onConfigure(db)
        db.setForeignKeyConstraintsEnabled(true)
    }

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
        createAudioClipsTable(db)
        createThreeDSceneTable(db)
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
        if (oldVersion < 6) createAudioClipsTable(db)
        if (oldVersion < 7) {
            db.execSQL("ALTER TABLE project_audio_clips ADD COLUMN fade_in_ms INTEGER NOT NULL DEFAULT 0")
            db.execSQL("ALTER TABLE project_audio_clips ADD COLUMN fade_out_ms INTEGER NOT NULL DEFAULT 0")
        }
        if (oldVersion < 8) createThreeDSceneTable(db)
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

    private fun createAudioClipsTable(db: SQLiteDatabase) {
        db.execSQL("""
            CREATE TABLE IF NOT EXISTS project_audio_clips (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                project_id INTEGER NOT NULL,
                track_id INTEGER NOT NULL,
                media_uri TEXT NOT NULL,
                display_name TEXT NOT NULL,
                source_in_ms INTEGER NOT NULL DEFAULT 0,
                source_out_ms INTEGER NOT NULL DEFAULT 0,
                timeline_start_ms INTEGER NOT NULL DEFAULT 0,
                volume REAL NOT NULL DEFAULT 1.0,
                is_muted INTEGER NOT NULL DEFAULT 0,
                fade_in_ms INTEGER NOT NULL DEFAULT 0,
                fade_out_ms INTEGER NOT NULL DEFAULT 0,
                created_at INTEGER NOT NULL,
                FOREIGN KEY(project_id) REFERENCES projects(id) ON DELETE CASCADE,
                FOREIGN KEY(track_id) REFERENCES studio_tracks(id) ON DELETE CASCADE
            )
        """.trimIndent())
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_audio_clips_project ON project_audio_clips(project_id, timeline_start_ms)")
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_audio_clips_track ON project_audio_clips(track_id, timeline_start_ms)")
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


    private fun createThreeDSceneTable(db: SQLiteDatabase) {
        db.execSQL("""
            CREATE TABLE IF NOT EXISTS project_3d_scenes (
                project_id INTEGER PRIMARY KEY,
                scene_json TEXT NOT NULL DEFAULT '{}',
                updated_at INTEGER NOT NULL,
                FOREIGN KEY(project_id) REFERENCES projects(id) ON DELETE CASCADE
            )
        """.trimIndent())
    }

    fun saveThreeDScene(projectId: Long, sceneJson: String): Boolean {
        require(sceneJson.isNotBlank())
        val values = ContentValues().apply {
            put("project_id", projectId)
            put("scene_json", sceneJson)
            put("updated_at", System.currentTimeMillis())
        }
        return writableDatabase.insertWithOnConflict(
            "project_3d_scenes", null, values, SQLiteDatabase.CONFLICT_REPLACE
        ) != -1L
    }

    fun getThreeDScene(projectId: Long): String? {
        readableDatabase.query(
            "project_3d_scenes",
            arrayOf("scene_json"),
            "project_id = ?",
            arrayOf(projectId.toString()),
            null, null, null
        ).use { cursor ->
            return if (cursor.moveToFirst()) cursor.getString(0) else null
        }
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

    fun getAudioClips(projectId: Long): List<ProjectAudioClip> {
        val result = mutableListOf<ProjectAudioClip>()
        readableDatabase.query(
            "project_audio_clips",
            arrayOf("id", "project_id", "track_id", "media_uri", "display_name",
                "source_in_ms", "source_out_ms", "timeline_start_ms", "volume", "is_muted", "fade_in_ms", "fade_out_ms", "created_at"),
            "project_id = ?", arrayOf(projectId.toString()), null, null,
            "timeline_start_ms ASC, id ASC"
        ).use { cursor ->
            while (cursor.moveToNext()) {
                result += ProjectAudioClip(
                    id = cursor.getLong(0),
                    projectId = cursor.getLong(1),
                    trackId = cursor.getLong(2),
                    mediaUri = cursor.getString(3),
                    displayName = cursor.getString(4),
                    sourceInMs = cursor.getLong(5),
                    sourceOutMs = cursor.getLong(6),
                    timelineStartMs = cursor.getLong(7),
                    volume = cursor.getFloat(8),
                    muted = cursor.getInt(9) != 0,
                    fadeInMs = cursor.getLong(10),
                    fadeOutMs = cursor.getLong(11),
                    createdAt = cursor.getLong(12)
                )
            }
        }
        return result
    }

    fun appendAudioClip(
        projectId: Long,
        trackId: Long,
        mediaUri: String,
        displayName: String,
        durationMs: Long,
        timelineStartMs: Long = 0L
    ): Long {
        require(durationMs >= 0L && timelineStartMs >= 0L)
        val values = ContentValues().apply {
            put("project_id", projectId)
            put("track_id", trackId)
            put("media_uri", mediaUri)
            put("display_name", displayName.trim().ifBlank { "Audio clip" })
            put("source_in_ms", 0L)
            put("source_out_ms", durationMs)
            put("timeline_start_ms", timelineStartMs)
            put("volume", 1f)
            put("is_muted", 0)
            put("fade_in_ms", 0L)
            put("fade_out_ms", 0L)
            put("created_at", System.currentTimeMillis())
        }
        return writableDatabase.insertOrThrow("project_audio_clips", null, values)
    }

    fun updateAudioClip(
        projectId: Long,
        clipId: Long,
        timelineStartMs: Long,
        sourceInMs: Long,
        sourceOutMs: Long,
        volume: Float,
        muted: Boolean,
        fadeInMs: Long? = null,
        fadeOutMs: Long? = null
    ): Boolean {
        require(timelineStartMs >= 0L && sourceInMs >= 0L && sourceOutMs >= sourceInMs)
        val values = ContentValues().apply {
            put("timeline_start_ms", timelineStartMs)
            put("source_in_ms", sourceInMs)
            put("source_out_ms", sourceOutMs)
            put("volume", volume.coerceIn(0f, 1f))
            put("is_muted", if (muted) 1 else 0)
            fadeInMs?.let { put("fade_in_ms", it.coerceAtLeast(0L)) }
            fadeOutMs?.let { put("fade_out_ms", it.coerceAtLeast(0L)) }
        }
        return writableDatabase.update(
            "project_audio_clips", values, "id = ? AND project_id = ?",
            arrayOf(clipId.toString(), projectId.toString())
        ) > 0
    }

    fun moveAudioClipToTrack(projectId: Long, clipId: Long, trackId: Long): Boolean {
        val isAudioTrack = readableDatabase.rawQuery(
            "SELECT COUNT(*) FROM studio_tracks WHERE id = ? AND project_id = ? AND track_type = 'AUDIO'",
            arrayOf(trackId.toString(), projectId.toString())
        ).use { cursor -> cursor.moveToFirst() && cursor.getInt(0) > 0 }
        if (!isAudioTrack) return false
        val values = ContentValues().apply { put("track_id", trackId) }
        return writableDatabase.update(
            "project_audio_clips", values, "id = ? AND project_id = ?",
            arrayOf(clipId.toString(), projectId.toString())
        ) > 0
    }

    fun deleteAudioClip(projectId: Long, clipId: Long): Boolean =
        writableDatabase.delete(
            "project_audio_clips", "id = ? AND project_id = ?",
            arrayOf(clipId.toString(), projectId.toString())
        ) > 0

    fun ensureDefaultTracks(projectId: Long) {
        val db = writableDatabase
        db.beginTransaction()
        try {
            var nextIndex = db.rawQuery(
                "SELECT COALESCE(MAX(track_index), -1) + 1 FROM studio_tracks WHERE project_id = ?",
                arrayOf(projectId.toString())
            ).use { cursor -> if (cursor.moveToFirst()) cursor.getInt(0) else 0 }

            listOf(TrackType.VIDEO, TrackType.AUDIO).forEach { type ->
                val exists = db.rawQuery(
                    "SELECT COUNT(*) FROM studio_tracks WHERE project_id = ? AND track_type = ?",
                    arrayOf(projectId.toString(), type.name)
                ).use { cursor -> cursor.moveToFirst() && cursor.getInt(0) > 0 }
                if (!exists) {
                    val values = ContentValues().apply {
                        put("project_id", projectId)
                        put("name", if (type == TrackType.VIDEO) "Video 1" else "Audio 1")
                        put("track_type", type.name)
                        put("track_index", nextIndex++)
                    }
                    db.insertOrThrow("studio_tracks", null, values)
                }
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    fun moveClipToTrack(projectId: Long, clipId: Long, trackIndex: Int): Boolean {
        if (trackIndex < 0) return false
        val values = ContentValues().apply { put(CLIP_TRACK_INDEX, trackIndex) }
        return writableDatabase.update(
            TABLE_CLIPS, values, "$CLIP_ID = ? AND $CLIP_PROJECT_ID = ?",
            arrayOf(clipId.toString(), projectId.toString())
        ) > 0
    }

    fun createTrack(projectId: Long, name: String, type: TrackType): Long {
        val index = readableDatabase.rawQuery(
            "SELECT COALESCE(MAX(track_index), -1) + 1 FROM studio_tracks WHERE project_id = ?",
            arrayOf(projectId.toString())
        ).use { cursor -> if (cursor.moveToFirst()) cursor.getInt(0) else 0 }
        val values = ContentValues().apply {
            put("project_id", projectId)
            put("name", name.trim().ifBlank { type.name })
            put("track_type", type.name)
            put("track_index", index)
        }
        return writableDatabase.insertOrThrow("studio_tracks", null, values)
    }

    fun getTracks(projectId: Long): List<StudioTrack> {
        val result = mutableListOf<StudioTrack>()
        readableDatabase.query(
            "studio_tracks",
            arrayOf("id", "project_id", "name", "track_type", "track_index", "is_muted", "is_hidden", "is_locked"),
            "project_id = ?", arrayOf(projectId.toString()), null, null, "track_index ASC"
        ).use { cursor ->
            while (cursor.moveToNext()) {
                val type = runCatching { TrackType.valueOf(cursor.getString(3)) }.getOrDefault(TrackType.VIDEO)
                result += StudioTrack(cursor.getLong(0), cursor.getLong(1), cursor.getString(2), type,
                    cursor.getInt(4), cursor.getInt(5) != 0, cursor.getInt(6) != 0, cursor.getInt(7) != 0)
            }
        }
        return result
    }

    fun updateTrackState(trackId: Long, muted: Boolean, hidden: Boolean, locked: Boolean): Boolean {
        val values = ContentValues().apply {
            put("is_muted", if (muted) 1 else 0)
            put("is_hidden", if (hidden) 1 else 0)
            put("is_locked", if (locked) 1 else 0)
        }
        return writableDatabase.update("studio_tracks", values, "id = ?", arrayOf(trackId.toString())) > 0
    }

    fun createLayer(projectId: Long, trackId: Long, type: LayerType, name: String,
                    payloadJson: String = "{}", startMs: Long = 0L, durationMs: Long = 0L): Long {
        require(startMs >= 0L && durationMs >= 0L)
        val values = ContentValues().apply {
            put("project_id", projectId)
            put("track_id", trackId)
            put("layer_type", type.name)
            put("name", name.trim().ifBlank { type.name })
            put("payload_json", payloadJson)
            put("start_ms", startMs)
            put("duration_ms", durationMs)
        }
        return writableDatabase.insertOrThrow("studio_layers", null, values)
    }

    fun getLayers(projectId: Long): List<StudioLayer> {
        val result = mutableListOf<StudioLayer>()
        readableDatabase.query(
            "studio_layers",
            arrayOf("id", "project_id", "track_id", "layer_type", "name", "payload_json", "start_ms", "duration_ms"),
            "project_id = ?", arrayOf(projectId.toString()), null, null, "start_ms ASC, id ASC"
        ).use { cursor ->
            while (cursor.moveToNext()) {
                val type = runCatching { LayerType.valueOf(cursor.getString(3)) }.getOrDefault(LayerType.VIDEO)
                result += StudioLayer(cursor.getLong(0), cursor.getLong(1), cursor.getLong(2), type,
                    cursor.getString(4), cursor.getString(5), cursor.getLong(6), cursor.getLong(7))
            }
        }
        return result
    }

    fun updateLayer(layerId: Long, name: String, payloadJson: String, startMs: Long, durationMs: Long): Boolean {
        require(startMs >= 0L && durationMs >= 0L)
        val values = ContentValues().apply {
            put("name", name.trim())
            put("payload_json", payloadJson)
            put("start_ms", startMs)
            put("duration_ms", durationMs)
        }
        return writableDatabase.update("studio_layers", values, "id = ?", arrayOf(layerId.toString())) > 0
    }

    fun deleteLayer(projectId: Long, layerId: Long): Boolean =
        writableDatabase.delete("studio_layers", "id = ? AND project_id = ?", arrayOf(layerId.toString(), projectId.toString())) > 0

    fun saveKeyframe(projectId: Long, layerId: Long, property: String, timeMs: Long,
                     value: Float, interpolation: InterpolationType = InterpolationType.LINEAR): Long {
        require(property.isNotBlank() && timeMs >= 0L && value.isFinite())
        val db = writableDatabase
        val values = ContentValues().apply {
            put("project_id", projectId)
            put("layer_id", layerId)
            put("property", property)
            put("time_ms", timeMs)
            put("value", value)
            put("interpolation", interpolation.name)
        }
        val existingId = db.rawQuery(
            "SELECT id FROM studio_keyframes WHERE layer_id = ? AND property = ? AND time_ms = ? LIMIT 1",
            arrayOf(layerId.toString(), property, timeMs.toString())
        ).use { cursor -> if (cursor.moveToFirst()) cursor.getLong(0) else null }
        return if (existingId != null) {
            db.update("studio_keyframes", values, "id = ?", arrayOf(existingId.toString()))
            existingId
        } else db.insertOrThrow("studio_keyframes", null, values)
    }

    fun deleteKeyframe(projectId: Long, layerId: Long, keyframeId: Long): Boolean =
        writableDatabase.delete(
            "studio_keyframes",
            "id = ? AND project_id = ? AND layer_id = ?",
            arrayOf(keyframeId.toString(), projectId.toString(), layerId.toString())
        ) > 0

    fun getKeyframes(layerId: Long, property: String): List<StudioKeyframe> {
        val result = mutableListOf<StudioKeyframe>()
        readableDatabase.query(
            "studio_keyframes",
            arrayOf("id", "project_id", "layer_id", "property", "time_ms", "value", "interpolation"),
            "layer_id = ? AND property = ?", arrayOf(layerId.toString(), property), null, null, "time_ms ASC"
        ).use { cursor ->
            while (cursor.moveToNext()) {
                val interpolation = runCatching { InterpolationType.valueOf(cursor.getString(6)) }
                    .getOrDefault(InterpolationType.LINEAR)
                result += StudioKeyframe(cursor.getLong(0), cursor.getLong(1), cursor.getLong(2),
                    cursor.getString(3), cursor.getLong(4), cursor.getFloat(5), interpolation)
            }
        }
        return result
    }

    fun createEffect(projectId: Long, layerId: Long?, type: String, parametersJson: String = "{}",
                     order: Int = 0): Long {
        require(type.isNotBlank())
        val values = ContentValues().apply {
            put("project_id", projectId)
            if (layerId == null) putNull("layer_id") else put("layer_id", layerId)
            put("effect_type", type)
            put("parameters_json", parametersJson)
            put("is_enabled", 1)
            put("order_index", order.coerceAtLeast(0))
        }
        return writableDatabase.insertOrThrow("studio_effects", null, values)
    }

    fun getEffects(projectId: Long): List<StudioEffect> {
        val result = mutableListOf<StudioEffect>()
        readableDatabase.query(
            "studio_effects",
            arrayOf("id", "project_id", "layer_id", "effect_type", "parameters_json", "is_enabled", "order_index"),
            "project_id = ?", arrayOf(projectId.toString()), null, null, "order_index ASC, id ASC"
        ).use { cursor ->
            while (cursor.moveToNext()) {
                result += StudioEffect(cursor.getLong(0), cursor.getLong(1),
                    if (cursor.isNull(2)) null else cursor.getLong(2), cursor.getString(3),
                    cursor.getString(4), cursor.getInt(5) != 0, cursor.getInt(6))
            }
        }
        return result
    }

    fun upsertProjectEffect(projectId: Long, effectType: String, parametersJson: String, order: Int = 0): Long {
        require(effectType.isNotBlank())
        val db = writableDatabase
        val existingId = db.rawQuery(
            "SELECT id FROM studio_effects WHERE project_id = ? AND effect_type = ? AND layer_id IS NULL LIMIT 1",
            arrayOf(projectId.toString(), effectType)
        ).use { cursor -> if (cursor.moveToFirst()) cursor.getLong(0) else null }
        val values = ContentValues().apply {
            put("project_id", projectId)
            putNull("layer_id")
            put("effect_type", effectType)
            put("parameters_json", parametersJson)
            put("is_enabled", 1)
            put("order_index", order.coerceAtLeast(0))
        }
        return if (existingId != null) {
            db.update("studio_effects", values, "id = ?", arrayOf(existingId.toString()))
            existingId
        } else {
            db.insertOrThrow("studio_effects", null, values)
        }
    }

    fun deleteProjectEffect(projectId: Long, effectId: Long): Boolean =
        writableDatabase.delete(
            "studio_effects",
            "id = ? AND project_id = ?",
            arrayOf(effectId.toString(), projectId.toString())
        ) > 0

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
        private const val DATABASE_VERSION = 8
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

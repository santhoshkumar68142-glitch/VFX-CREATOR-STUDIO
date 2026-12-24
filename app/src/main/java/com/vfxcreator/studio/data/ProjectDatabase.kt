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
                $COLUMN_MEDIA_URI TEXT
            )
            """.trimIndent()
        )
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        if (oldVersion < 2) {
            db.execSQL("ALTER TABLE $TABLE_PROJECTS ADD COLUMN $COLUMN_MEDIA_URI TEXT")
        }
        if (oldVersion < 3) {
            db.execSQL("ALTER TABLE $TABLE_PROJECTS ADD COLUMN $COLUMN_TRIM_START_MS INTEGER NOT NULL DEFAULT 0")
            db.execSQL("ALTER TABLE $TABLE_PROJECTS ADD COLUMN $COLUMN_TRIM_END_MS INTEGER NOT NULL DEFAULT 0")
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

    fun createProject(name: String): Long {
        val now = System.currentTimeMillis()
        val values = ContentValues().apply {
            put(COLUMN_NAME, name.trim())
            put(COLUMN_CREATED_AT, now)
            put(COLUMN_UPDATED_AT, now)
        }
        return writableDatabase.insertOrThrow(TABLE_PROJECTS, null, values)
    }

    fun updateProjectMedia(projectId: Long, mediaUri: String) {
        val values = ContentValues().apply {
            put(COLUMN_MEDIA_URI, mediaUri)
            put(COLUMN_UPDATED_AT, System.currentTimeMillis())
        }
        writableDatabase.update(TABLE_PROJECTS, values, "$COLUMN_ID = ?", arrayOf(projectId.toString()))
    }

    fun updateProjectTrim(projectId: Long, startMs: Long, endMs: Long) {
        val values = ContentValues().apply {
            put(COLUMN_TRIM_START_MS, startMs.coerceAtLeast(0L))
            put(COLUMN_TRIM_END_MS, endMs.coerceAtLeast(0L))
            put(COLUMN_UPDATED_AT, System.currentTimeMillis())
        }
        writableDatabase.update(TABLE_PROJECTS, values, "$COLUMN_ID = ?", arrayOf(projectId.toString()))
    }

    fun deleteProject(projectId: Long): Boolean =
        writableDatabase.delete(TABLE_PROJECTS, "$COLUMN_ID = ?", arrayOf(projectId.toString())) > 0

    companion object {
        private const val DATABASE_NAME = "vfx_creator_studio.db"
        private const val DATABASE_VERSION = 3
        private const val TABLE_PROJECTS = "projects"
        private const val COLUMN_ID = "id"
        private const val COLUMN_NAME = "name"
        private const val COLUMN_CREATED_AT = "created_at"
        private const val COLUMN_UPDATED_AT = "updated_at"
        private const val COLUMN_MEDIA_URI = "media_uri"
        private const val COLUMN_TRIM_START_MS = "trim_start_ms"
        private const val COLUMN_TRIM_END_MS = "trim_end_ms"
    }
}

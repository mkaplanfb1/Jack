package com.jack.agent.memory

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

/**
 * Provenance-aware local memory store. This is persistent memory, not model training.
 * Never store API keys, passwords, access tokens, or other secrets here.
 */
class JackMemoryDb(context: Context) :
    SQLiteOpenHelper(context.applicationContext, DB_NAME, null, DB_VERSION) {

    override fun onConfigure(db: SQLiteDatabase) {
        super.onConfigure(db)
        db.setForeignKeyConstraintsEnabled(true)
    }

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """CREATE TABLE memories (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                category TEXT NOT NULL,
                title TEXT NOT NULL,
                body TEXT NOT NULL,
                source TEXT,
                scope TEXT,
                confidence REAL NOT NULL DEFAULT 0.0 CHECK(confidence BETWEEN 0.0 AND 1.0),
                verification_status TEXT NOT NULL DEFAULT 'unverified',
                tags TEXT,
                created_at INTEGER NOT NULL,
                updated_at INTEGER NOT NULL,
                review_after INTEGER,
                is_deleted INTEGER NOT NULL DEFAULT 0 CHECK(is_deleted IN (0,1))
            )""".trimIndent()
        )
        db.execSQL(
            """CREATE TABLE experiences (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                task_type TEXT NOT NULL,
                summary TEXT NOT NULL,
                actions TEXT,
                outcome TEXT NOT NULL,
                evidence TEXT,
                environment TEXT,
                success INTEGER NOT NULL CHECK(success IN (0,1)),
                created_at INTEGER NOT NULL
            )""".trimIndent()
        )
        db.execSQL(
            """CREATE TABLE skills (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                skill_id TEXT NOT NULL UNIQUE,
                version TEXT NOT NULL,
                description TEXT NOT NULL,
                input_schema TEXT NOT NULL,
                output_schema TEXT NOT NULL,
                permission_class TEXT NOT NULL,
                enabled INTEGER NOT NULL DEFAULT 0 CHECK(enabled IN (0,1)),
                verified INTEGER NOT NULL DEFAULT 0 CHECK(verified IN (0,1)),
                created_at INTEGER NOT NULL,
                updated_at INTEGER NOT NULL
            )""".trimIndent()
        )
        db.execSQL(
            """CREATE TABLE tasks (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                task_id TEXT NOT NULL UNIQUE,
                goal TEXT NOT NULL,
                plan TEXT,
                status TEXT NOT NULL,
                success_criteria TEXT,
                result TEXT,
                created_at INTEGER NOT NULL,
                updated_at INTEGER NOT NULL
            )""".trimIndent()
        )
        db.execSQL(
            """CREATE TABLE decisions (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                task_id TEXT,
                decision TEXT NOT NULL,
                rationale TEXT,
                alternatives TEXT,
                risk TEXT,
                approved_by_user INTEGER NOT NULL DEFAULT 0 CHECK(approved_by_user IN (0,1)),
                created_at INTEGER NOT NULL
            )""".trimIndent()
        )
        db.execSQL("CREATE INDEX idx_memories_category ON memories(category, is_deleted)")
        db.execSQL("CREATE INDEX idx_memories_updated ON memories(updated_at DESC)")
        db.execSQL("CREATE INDEX idx_experiences_type ON experiences(task_type, created_at DESC)")
        db.execSQL("CREATE INDEX idx_tasks_status ON tasks(status, updated_at DESC)")
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        // Preserve existing knowledge. Add explicit sequential migrations here when needed.
    }

    fun addMemory(
        category: String,
        title: String,
        body: String,
        source: String? = null,
        scope: String? = null,
        confidence: Double = 0.0,
        verificationStatus: String = "unverified",
        tags: String? = null,
        reviewAfter: Long? = null
    ): Long {
        require(category in ALLOWED_CATEGORIES) { "Unsupported category" }
        require(title.isNotBlank() && body.isNotBlank()) { "Title/body cannot be blank" }
        require(confidence in 0.0..1.0) { "Confidence must be between 0 and 1" }
        require(verificationStatus in ALLOWED_STATUSES) { "Unsupported verification status" }

        val now = System.currentTimeMillis()
        val values = ContentValues().apply {
            put("category", category)
            put("title", title)
            put("body", body)
            put("source", source)
            put("scope", scope)
            put("confidence", confidence)
            put("verification_status", verificationStatus)
            put("tags", tags)
            put("created_at", now)
            put("updated_at", now)
            if (reviewAfter != null) put("review_after", reviewAfter)
        }
        return writableDatabase.insertOrThrow("memories", null, values)
    }

    fun searchMemories(category: String? = null, limit: Int = 50): List<MemoryRecord> {
        require(limit in 1..500)
        val where = if (category == null) {
            "is_deleted = 0"
        } else {
            require(category in ALLOWED_CATEGORIES)
            "is_deleted = 0 AND category = ?"
        }
        val args = if (category == null) emptyArray() else arrayOf(category)
        val records = mutableListOf<MemoryRecord>()

        readableDatabase.query(
            "memories",
            arrayOf("id", "category", "title", "body", "source", "scope",
                "confidence", "verification_status", "tags", "updated_at"),
            where, args, null, null, "updated_at DESC", limit.toString()
        ).use { cursor ->
            while (cursor.moveToNext()) {
                records += MemoryRecord(
                    id = cursor.getLong(0),
                    category = cursor.getString(1),
                    title = cursor.getString(2),
                    body = cursor.getString(3),
                    source = cursor.getString(4),
                    scope = cursor.getString(5),
                    confidence = cursor.getDouble(6),
                    verificationStatus = cursor.getString(7),
                    tags = cursor.getString(8),
                    updatedAt = cursor.getLong(9)
                )
            }
        }
        return records
    }

    fun softDeleteMemory(id: Long): Int {
        val values = ContentValues().apply {
            put("is_deleted", 1)
            put("updated_at", System.currentTimeMillis())
        }
        return writableDatabase.update("memories", values, "id = ?", arrayOf(id.toString()))
    }

    companion object {
        private const val DB_NAME = "jack_memory.db"
        private const val DB_VERSION = 1
        val ALLOWED_CATEGORIES = setOf(
            "profile", "project", "fact", "procedure", "skill",
            "experience", "failure", "hypothesis", "decision", "pending_question"
        )
        private val ALLOWED_STATUSES = setOf(
            "unverified", "tested", "corroborated", "trusted", "needs_review"
        )
    }
}

data class MemoryRecord(
    val id: Long,
    val category: String,
    val title: String,
    val body: String,
    val source: String?,
    val scope: String?,
    val confidence: Double,
    val verificationStatus: String,
    val tags: String?,
    val updatedAt: Long
)

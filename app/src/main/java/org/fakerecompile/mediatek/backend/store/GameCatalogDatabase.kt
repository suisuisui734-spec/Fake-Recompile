package org.fakerecompile.mediatek.backend.store

import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import org.fakerecompile.mediatek.backend.model.GameRecord

/**
 * Small, migration-ready local catalog. Game binaries remain in user-selected storage;
 * this database stores references and launch metadata only.
 */
class GameCatalogDatabase(context: Context) :
    SQLiteOpenHelper(context.applicationContext, DATABASE_NAME, null, DATABASE_VERSION) {

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE $TABLE_GAMES (
                $COLUMN_ID INTEGER PRIMARY KEY AUTOINCREMENT,
                $COLUMN_TITLE TEXT NOT NULL,
                $COLUMN_EXECUTABLE_URI TEXT NOT NULL UNIQUE,
                $COLUMN_INSTALL_URI TEXT,
                $COLUMN_LAUNCH_ARGUMENTS TEXT NOT NULL DEFAULT '',
                $COLUMN_RUNTIME_ID TEXT NOT NULL DEFAULT 'default',
                $COLUMN_CREATED_AT INTEGER NOT NULL,
                $COLUMN_UPDATED_AT INTEGER NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL("CREATE INDEX idx_games_title ON $TABLE_GAMES($COLUMN_TITLE COLLATE NOCASE)")
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        // Never destroy a user's library silently. Future schema versions must add explicit migrations.
        throw IllegalStateException("Unsupported game catalog migration: $oldVersion -> $newVersion")
    }

    @Synchronized
    fun save(record: GameRecord): GameRecord {
        val valid = record.validate()
        val db = writableDatabase
        val values = valid.toContentValues()
        db.beginTransaction()
        try {
            val id = if (valid.id == 0L) {
                db.insertOrThrow(TABLE_GAMES, null, values)
            } else {
                val updated = db.update(
                    TABLE_GAMES,
                    values,
                    "$COLUMN_ID = ?",
                    arrayOf(valid.id.toString())
                )
                check(updated == 1) { "Game record not found: ${valid.id}" }
                valid.id
            }
            db.setTransactionSuccessful()
            return valid.copy(id = id)
        } finally {
            db.endTransaction()
        }
    }

    @Synchronized
    fun findById(id: Long): GameRecord? {
        require(id > 0) { "Game id must be positive" }
        return readableDatabase.query(
            TABLE_GAMES,
            null,
            "$COLUMN_ID = ?",
            arrayOf(id.toString()),
            null,
            null,
            null,
            "1"
        ).use { cursor -> if (cursor.moveToFirst()) cursor.toGameRecord() else null }
    }

    @Synchronized
    fun findAll(): List<GameRecord> {
        val records = ArrayList<GameRecord>()
        readableDatabase.query(
            TABLE_GAMES,
            null,
            null,
            null,
            null,
            null,
            "$COLUMN_TITLE COLLATE NOCASE ASC"
        ).use { cursor ->
            while (cursor.moveToNext()) records.add(cursor.toGameRecord())
        }
        return records
    }

    @Synchronized
    fun delete(id: Long): Boolean {
        require(id > 0) { "Game id must be positive" }
        return writableDatabase.delete(
            TABLE_GAMES,
            "$COLUMN_ID = ?",
            arrayOf(id.toString())
        ) == 1
    }

    private fun GameRecord.toContentValues() = ContentValues().apply {
        put(COLUMN_TITLE, title)
        put(COLUMN_EXECUTABLE_URI, executableUri)
        put(COLUMN_INSTALL_URI, installLocationUri)
        put(COLUMN_LAUNCH_ARGUMENTS, launchArguments)
        put(COLUMN_RUNTIME_ID, runtimeId)
        put(COLUMN_CREATED_AT, createdAtEpochMs)
        put(COLUMN_UPDATED_AT, updatedAtEpochMs)
    }

    private fun Cursor.toGameRecord(): GameRecord {
        fun text(column: String): String = getString(getColumnIndexOrThrow(column))
        fun nullableText(column: String): String? {
            val index = getColumnIndexOrThrow(column)
            return if (isNull(index)) null else getString(index)
        }
        return GameRecord(
            id = getLong(getColumnIndexOrThrow(COLUMN_ID)),
            title = text(COLUMN_TITLE),
            executableUri = text(COLUMN_EXECUTABLE_URI),
            installLocationUri = nullableText(COLUMN_INSTALL_URI),
            launchArguments = text(COLUMN_LAUNCH_ARGUMENTS),
            runtimeId = text(COLUMN_RUNTIME_ID),
            createdAtEpochMs = getLong(getColumnIndexOrThrow(COLUMN_CREATED_AT)),
            updatedAtEpochMs = getLong(getColumnIndexOrThrow(COLUMN_UPDATED_AT))
        ).validate()
    }

    companion object {
        private const val DATABASE_NAME = "fake_recompile_catalog.db"
        private const val DATABASE_VERSION = 1
        private const val TABLE_GAMES = "games"
        private const val COLUMN_ID = "id"
        private const val COLUMN_TITLE = "title"
        private const val COLUMN_EXECUTABLE_URI = "executable_uri"
        private const val COLUMN_INSTALL_URI = "install_uri"
        private const val COLUMN_LAUNCH_ARGUMENTS = "launch_arguments"
        private const val COLUMN_RUNTIME_ID = "runtime_id"
        private const val COLUMN_CREATED_AT = "created_at"
        private const val COLUMN_UPDATED_AT = "updated_at"
    }
}

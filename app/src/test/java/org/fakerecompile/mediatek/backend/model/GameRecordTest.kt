package org.fakerecompile.mediatek.backend.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class GameRecordTest {
    @Test
    fun acceptsValidSavedGameRecord() {
        val record = GameRecord(
            id = 12,
            title = "Example Game",
            executableUri = "content://provider/document/42",
            createdAtEpochMs = 100,
            updatedAtEpochMs = 100
        )
        assertEquals(record, record.validate())
    }

    @Test
    fun rejectsInvalidRuntimeIdentifier() {
        val record = GameRecord(
            title = "Example Game",
            executableUri = "content://provider/document/42",
            runtimeId = "../outside"
        )
        assertThrows(IllegalArgumentException::class.java) { record.validate() }
    }

    @Test
    fun rejectsTimestampRegression() {
        val record = GameRecord(
            title = "Example Game",
            executableUri = "content://provider/document/42",
            createdAtEpochMs = 200,
            updatedAtEpochMs = 100
        )
        assertThrows(IllegalArgumentException::class.java) { record.validate() }
    }
}

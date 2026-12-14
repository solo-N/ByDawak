package com.bydawak.app

import com.bydawak.app.data.FailReason
import com.bydawak.app.data.OpenDecision
import com.bydawak.app.data.SchemaPolicy
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The "never lose the records" rule, tested without a device. */
class SchemaPolicyTest {

    @Test
    fun genuineFirstRunCreatesTheDatabase() {
        assertEquals(OpenDecision.Fresh, SchemaPolicy.decide(false, false, 0, 1))
    }

    @Test
    fun missingFileWithAWitnessStops() {
        val d = SchemaPolicy.decide(dbExists = false, witnessExists = true, dbVersion = 0, appVersion = 1)
        assertTrue(d is OpenDecision.Fail)
        assertEquals(FailReason.MISSING_WITH_WITNESS, (d as OpenDecision.Fail).reason)
    }

    @Test
    fun emptyDatabaseWithAWitnessStops() {
        val d = SchemaPolicy.decide(dbExists = true, witnessExists = true, dbVersion = 0, appVersion = 1)
        assertTrue(d is OpenDecision.Fail)
        assertEquals(FailReason.EMPTY_WITH_WITNESS, (d as OpenDecision.Fail).reason)
    }

    @Test
    fun newerDatabaseIsNeverOpened() {
        val d = SchemaPolicy.decide(dbExists = true, witnessExists = true, dbVersion = 5, appVersion = 1)
        assertTrue(d is OpenDecision.Fail)
        assertEquals(FailReason.FUTURE_VERSION, (d as OpenDecision.Fail).reason)
    }

    @Test
    fun olderDatabaseIsMigrated() {
        assertEquals(OpenDecision.Migrate(1), SchemaPolicy.decide(true, true, 1, 2))
    }

    @Test
    fun currentDatabaseIsOpenedAsIs() {
        assertEquals(OpenDecision.Current, SchemaPolicy.decide(true, true, 1, 1))
    }
}

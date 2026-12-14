package com.bydawak.app.data

/** Why the app refuses to open instead of quietly starting on an empty database. */
enum class FailReason {
    /** A witness exists but the database file is gone. Never create a blank one. */
    MISSING_WITH_WITNESS,

    /** The file exists but reports version 0 while we have a witness: it was replaced. */
    EMPTY_WITH_WITNESS,

    /** The database was written by a newer build. Opening it could damage it. */
    FUTURE_VERSION
}

sealed class OpenDecision {
    /** No database and no witness: a genuine first run. */
    object Fresh : OpenDecision()

    /** Existing database below the app's version: migrate inside one transaction. */
    data class Migrate(val from: Int) : OpenDecision()

    object Current : OpenDecision()

    data class Fail(val reason: FailReason, val version: Int) : OpenDecision()
}

/**
 * The whole "never lose the records" rule in one pure function, so it can be
 * tested without a device. See SchemaPolicyTest.
 */
object SchemaPolicy {
    fun decide(dbExists: Boolean, witnessExists: Boolean, dbVersion: Int, appVersion: Int): OpenDecision {
        if (!dbExists && witnessExists) return OpenDecision.Fail(FailReason.MISSING_WITH_WITNESS, dbVersion)
        if (dbExists && dbVersion == 0 && witnessExists) return OpenDecision.Fail(FailReason.EMPTY_WITH_WITNESS, dbVersion)
        if (dbVersion > appVersion) return OpenDecision.Fail(FailReason.FUTURE_VERSION, dbVersion)
        if (!dbExists) return OpenDecision.Fresh
        if (dbVersion == appVersion) return OpenDecision.Current
        return OpenDecision.Migrate(dbVersion)
    }
}

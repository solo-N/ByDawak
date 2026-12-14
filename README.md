# ByDawak

Native Kotlin pharmacy till for Android 7 and up, built for the small 2016-era phones
that have to stay fast. No Flutter, no Compose, no third-party runtime libraries beyond
AndroidX RecyclerView. Everything else is the Android framework.

This first build is a **floor test**, not the app. One screen opens the real database,
shows a real 5,000-row list and measures itself on the phone it runs on:

- cold start from process start to first drawn frame
- database open time, query + row mapping time
- frame times while scrolling (average, worst, frames over 16.7 ms and over 33 ms)
- heap use against the heap limit
- backup time and the name of the backup it verified

Press **Scroll test** to run the scroll measurement, **Back up now** to force a backup.
Screenshot the panel at the top and the numbers are the answer to "is it fast enough
on this phone".

## How the records are protected

1. **A database handler that never deletes.** Android's default handler deletes a
   database it believes is corrupt and retries the open, which hands the app a blank
   database. `NonDeletingErrorHandler` copies the database and its sidecar files aside
   and then throws, so the app stops and a human decides.
2. **A schema that only moves forward.** Version comes from SQLite's own `user_version`.
   Migrations run in one transaction and the version is bumped inside it, so a crash
   mid-migration leaves the old version intact. A database written by a newer build is
   never opened.
3. **A witness.** After every healthy open the app records the schema version and the
   row counts in `files/db_witness.txt`. If the database later comes back missing or
   empty, the app refuses to start on a blank one and says so. That is the exact failure
   that made the old app look wiped.
4. **Verified automatic backups.** A backup is written after any open older than six
   hours, when the app goes to the background (at most every ten minutes), and on
   demand. The write-ahead log is folded in first, and the copy is only kept if it opens
   and passes `PRAGMA quick_check` with matching row counts. The last 14 are kept.
5. **Money as integers.** All amounts are stored in piastres, never floating point.
6. **Cloud backup rules** are declared for the database and the backups folder.

## Build

    ./gradlew assembleRelease     # signed release
    ./gradlew test                # JVM tests: migration SQL and the open policy

`signing.properties` (not committed) supplies storeFile, storePassword, keyAlias and
keyPassword.

## Layout

    app/src/main/java/com/bydawak/app/data/   Schema, migrations, open policy, backup, witness
    app/src/main/java/com/bydawak/app/ui/     the floor-test screen
    app/src/test/java/com/bydawak/app/        JVM tests over the real SQL

## Building a signed release

The release APK is built and signed by GitHub Actions, not by hand:
`.github/workflows/build-apk.yml` runs on a manual dispatch or a `v*` tag, assembles
`:app:assembleRelease`, checks the signature with apksigner, and uploads
`ByDawak-<version>-universal.apk` as a run artifact (and to the release when a tag
started the run).

Signing needs four secrets on the repository: `BYDAWAK_KEYSTORE_PIECE_01` through
`BYDAWAK_KEYSTORE_PIECE_29` (the keystore, base64, split into 128-character pieces
because that is the largest single value the vault hands out), plus
`BYDAWAK_KEYSTORE_PASSWORD`, `BYDAWAK_KEY_PASSWORD` and `BYDAWAK_KEY_ALIAS`.
`signing.properties` and every keystore are gitignored and must never be committed:
the release key is the only thing that can update an installed copy of this app.

Locally, `./gradlew :app:assembleRelease` signs only when `signing.properties` exists,
and builds an unsigned release without it.

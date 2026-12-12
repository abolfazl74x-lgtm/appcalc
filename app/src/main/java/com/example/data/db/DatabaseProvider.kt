package com.example.data.db

import android.content.Context
import androidx.room.Room
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

object DatabaseProvider {
    @Volatile
    private var INSTANCE: AppDatabase? = null

    val MIGRATION_19_20 = object : Migration(19, 20) {
        override fun migrate(db: SupportSQLiteDatabase) {
            try {
                db.execSQL("ALTER TABLE papers ADD COLUMN doi TEXT NOT NULL DEFAULT ''")
            } catch (_: Exception) {}
            try {
                db.execSQL("ALTER TABLE papers ADD COLUMN fileSize TEXT NOT NULL DEFAULT ''")
            } catch (_: Exception) {}
        }
    }

    val MIGRATION_20_21 = object : Migration(20, 21) {
        override fun migrate(db: SupportSQLiteDatabase) {
            try { db.execSQL("ALTER TABLE papers ADD COLUMN abstractText TEXT NOT NULL DEFAULT ''") } catch (_: Exception) {}
            try { db.execSQL("ALTER TABLE papers ADD COLUMN keywords TEXT NOT NULL DEFAULT ''") } catch (_: Exception) {}
            try { db.execSQL("ALTER TABLE papers ADD COLUMN volume TEXT NOT NULL DEFAULT ''") } catch (_: Exception) {}
            try { db.execSQL("ALTER TABLE papers ADD COLUMN issue TEXT NOT NULL DEFAULT ''") } catch (_: Exception) {}
            try { db.execSQL("ALTER TABLE papers ADD COLUMN pagesRange TEXT NOT NULL DEFAULT ''") } catch (_: Exception) {}
            try { db.execSQL("ALTER TABLE papers ADD COLUMN publisher TEXT NOT NULL DEFAULT ''") } catch (_: Exception) {}
        }
    }

    val MIGRATION_21_22 = object : Migration(21, 22) {
        override fun migrate(db: SupportSQLiteDatabase) {
            try {
                db.execSQL("ALTER TABLE lab_notes ADD COLUMN imageUris TEXT NOT NULL DEFAULT '[]'")
            } catch (_: Exception) {}
        }
    }

    val MIGRATION_23_24 = object : Migration(23, 24) {
        override fun migrate(db: SupportSQLiteDatabase) {
            try {
                db.execSQL("ALTER TABLE chemical_materials ADD COLUMN quantity TEXT NOT NULL DEFAULT ''")
            } catch (_: Exception) {}
            try {
                db.execSQL("ALTER TABLE chemical_materials ADD COLUMN unit TEXT NOT NULL DEFAULT 'g'")
            } catch (_: Exception) {}
        }
    }

    val MIGRATION_24_25 = object : Migration(24, 25) {
        override fun migrate(db: SupportSQLiteDatabase) {
            try {
                db.execSQL("ALTER TABLE lab_timers ADD COLUMN displayUnit TEXT NOT NULL DEFAULT 'SECONDS'")
            } catch (_: Exception) {}
        }
    }

    val MIGRATION_25_26 = object : Migration(25, 26) {
        override fun migrate(db: SupportSQLiteDatabase) {
            try {
                db.execSQL("ALTER TABLE lab_timers ADD COLUMN isRinging INTEGER NOT NULL DEFAULT 0")
            } catch (_: Exception) {}
        }
    }

    val MIGRATION_26_27 = object : Migration(26, 27) {
        override fun migrate(db: SupportSQLiteDatabase) {
            try {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `tlc_reaction_profiles` (
                        `id` TEXT NOT NULL,
                        `reactionName` TEXT NOT NULL,
                        `solventSystem` TEXT NOT NULL,
                        `stationaryPhase` TEXT NOT NULL,
                        `notes` TEXT NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        `updatedAt` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
            } catch (_: Exception) {}
            try {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `tlc_plate_entries` (
                        `id` TEXT NOT NULL,
                        `profileId` TEXT NOT NULL,
                        `timestamp` INTEGER NOT NULL,
                        `timeLabel` TEXT NOT NULL,
                        `imagePath` TEXT NOT NULL,
                        `baselineY` REAL NOT NULL,
                        `solventFrontY` REAL NOT NULL,
                        `notes` TEXT NOT NULL,
                        `estimatedProgressPercent` INTEGER,
                        `progressStatus` TEXT NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_tlc_plate_entries_profileId` ON `tlc_plate_entries` (`profileId`)")
            } catch (_: Exception) {}
            try {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `tlc_spots` (
                        `id` TEXT NOT NULL,
                        `plateId` TEXT NOT NULL,
                        `x` REAL NOT NULL,
                        `y` REAL NOT NULL,
                        `radius` REAL NOT NULL,
                        `name` TEXT NOT NULL,
                        `role` TEXT NOT NULL,
                        `lane` TEXT NOT NULL,
                        `rfValue` REAL NOT NULL,
                        `relativeIntensity` REAL NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_tlc_spots_plateId` ON `tlc_spots` (`plateId`)")
            } catch (_: Exception) {}
        }
    }

    fun getDatabase(context: Context): AppDatabase {
        return INSTANCE ?: synchronized(this) {
            val instance = Room.databaseBuilder(
                context.applicationContext,
                AppDatabase::class.java,
                "lab_calc_database"
            )
            .addMigrations(
                MIGRATION_19_20,
                MIGRATION_20_21,
                MIGRATION_21_22,
                MIGRATION_23_24,
                MIGRATION_24_25,
                MIGRATION_25_26,
                MIGRATION_26_27
            )
            .fallbackToDestructiveMigration()
            .build()
            INSTANCE = instance
            instance
        }
    }
}

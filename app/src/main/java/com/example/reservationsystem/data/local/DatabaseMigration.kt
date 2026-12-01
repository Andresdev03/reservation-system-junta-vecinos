package com.example.reservationsystem.data.local

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

object DatabaseMigrations {

    val MIGRATION_3_4 = object : Migration(3, 4) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(
                "ALTER TABLE reservas ADD COLUMN solicitanteId TEXT"
            )
        }
    }

    val MIGRATION_4_5 = object : Migration(4, 5) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE reservas ADD COLUMN dependenciaId INTEGER")
            db.execSQL("ALTER TABLE reservas ADD COLUMN dependenciaNombre TEXT")
            db.execSQL("ALTER TABLE reservas ADD COLUMN motivo TEXT")
            db.execSQL("ALTER TABLE reservas ADD COLUMN observacion TEXT")
            db.execSQL("ALTER TABLE reservas ADD COLUMN instruccionesPago TEXT")
        }
    }
}
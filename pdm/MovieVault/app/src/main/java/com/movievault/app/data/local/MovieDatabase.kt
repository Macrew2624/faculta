package com.movievault.app.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [MovieEntity::class, PendingMovieOperation::class, CinemaVisitEntity::class],
    version = 3,
    exportSchema = true,
)
abstract class MovieDatabase : RoomDatabase() {
    abstract fun movieDao(): MovieDao
    abstract fun cinemaVisitDao(): CinemaVisitDao

    companion object {
        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE TABLE IF NOT EXISTS pending_movie_operations (userId INTEGER NOT NULL, movieId INTEGER NOT NULL, operationType TEXT NOT NULL, status TEXT NOT NULL, createdAt INTEGER NOT NULL, updatedAt INTEGER NOT NULL, attempts INTEGER NOT NULL, lastError TEXT, PRIMARY KEY(userId, movieId))")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_pending_movie_operations_userId_status_createdAt ON pending_movie_operations(userId, status, createdAt)")
            }
        }

        private val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE TABLE IF NOT EXISTS cinema_visits (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, movieId INTEGER NOT NULL, cinemaName TEXT NOT NULL, latitude REAL NOT NULL, longitude REAL NOT NULL, description TEXT, visitedAt INTEGER NOT NULL, userId INTEGER NOT NULL)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_cinema_visits_userId_movieId_visitedAt ON cinema_visits(userId, movieId, visitedAt)")
            }
        }

        @Volatile
        private var instance: MovieDatabase? = null

        fun getInstance(context: Context): MovieDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    MovieDatabase::class.java,
                    "movievault.db",
                ).addMigrations(MIGRATION_1_2, MIGRATION_2_3).build().also { instance = it }
            }
    }
}

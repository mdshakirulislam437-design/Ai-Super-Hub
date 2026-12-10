package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        ConversationEntity::class,
        MessageEntity::class,
        ImageHistoryEntity::class,
        VideoProjectEntity::class,
        VideoGenerationEntity::class,
        StoryboardSceneEntity::class
    ],
    version = 7,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun chatDao(): ChatDao
    abstract fun imageHistoryDao(): ImageHistoryDao
    abstract fun videoProjectDao(): VideoProjectDao
    abstract fun videoGenerationDao(): VideoGenerationDao
    abstract fun storyboardSceneDao(): StoryboardSceneDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        val MIGRATION_1_2: Migration = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE conversations ADD COLUMN cloudId TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE conversations ADD COLUMN userId TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE conversations ADD COLUMN messageCount INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE conversations ADD COLUMN selectedProvider TEXT NOT NULL DEFAULT 'auto'")
                db.execSQL("ALTER TABLE conversations ADD COLUMN language TEXT NOT NULL DEFAULT 'auto'")
                db.execSQL("ALTER TABLE conversations ADD COLUMN isPinned INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE conversations ADD COLUMN isArchived INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE conversations ADD COLUMN syncPending INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE messages ADD COLUMN cloudId TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE messages ADD COLUMN status TEXT NOT NULL DEFAULT 'sent'")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_messages_cloudId ON messages(cloudId)")
            }
        }

        val MIGRATION_2_3: Migration = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS image_history (
                        id TEXT NOT NULL PRIMARY KEY,
                        userId TEXT NOT NULL,
                        prompt TEXT NOT NULL,
                        provider TEXT NOT NULL,
                        model TEXT NOT NULL,
                        storageRef TEXT NOT NULL,
                        localFilePath TEXT,
                        createdAtMillis INTEGER NOT NULL,
                        imageType TEXT NOT NULL,
                        isFavorite INTEGER NOT NULL,
                        style TEXT NOT NULL,
                        aspectRatio TEXT NOT NULL,
                        mimeType TEXT NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS index_image_history_userId ON image_history(userId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_image_history_createdAtMillis ON image_history(createdAtMillis)")
            }
        }

        val MIGRATION_3_4: Migration = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS video_projects (
                        projectId TEXT NOT NULL PRIMARY KEY,
                        ownerId TEXT NOT NULL,
                        title TEXT NOT NULL,
                        projectType TEXT NOT NULL,
                        createdAt INTEGER NOT NULL,
                        updatedAt INTEGER NOT NULL,
                        thumbnailUri TEXT NOT NULL,
                        aspectRatio TEXT NOT NULL,
                        projectStatus TEXT NOT NULL,
                        timelineJson TEXT NOT NULL,
                        duration INTEGER NOT NULL,
                        hasUnsavedChanges INTEGER NOT NULL,
                        syncPending INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS index_video_projects_ownerId ON video_projects(ownerId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_video_projects_updatedAt ON video_projects(updatedAt)")
            }
        }

        val MIGRATION_4_5: Migration = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS video_generations (
                        generationId TEXT NOT NULL PRIMARY KEY,
                        userId TEXT NOT NULL,
                        projectId TEXT NOT NULL,
                        storyboardId TEXT,
                        sceneOrder INTEGER,
                        provider TEXT NOT NULL,
                        model TEXT NOT NULL,
                        generationType TEXT NOT NULL,
                        prompt TEXT NOT NULL,
                        sourceImage TEXT NOT NULL,
                        generatedVideoUri TEXT NOT NULL,
                        localVideoPath TEXT,
                        thumbnailUri TEXT NOT NULL,
                        aspectRatio TEXT NOT NULL,
                        quality TEXT NOT NULL,
                        style TEXT NOT NULL,
                        durationSec INTEGER NOT NULL,
                        resolution TEXT,
                        progressPercent INTEGER,
                        status TEXT NOT NULL,
                        supportsCancel INTEGER NOT NULL,
                        isDemo INTEGER NOT NULL,
                        errorMessage TEXT,
                        createdAtMillis INTEGER NOT NULL,
                        updatedAtMillis INTEGER NOT NULL,
                        syncPending INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS index_video_generations_userId ON video_generations(userId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_video_generations_projectId ON video_generations(projectId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_video_generations_createdAtMillis ON video_generations(createdAtMillis)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS storyboard_scenes (
                        sceneId TEXT NOT NULL PRIMARY KEY,
                        storyboardId TEXT NOT NULL,
                        userId TEXT NOT NULL,
                        sceneOrder INTEGER NOT NULL,
                        prompt TEXT NOT NULL,
                        motionInstructions TEXT NOT NULL,
                        referenceImageUri TEXT NOT NULL,
                        durationSec INTEGER,
                        linkedGenerationId TEXT,
                        status TEXT NOT NULL,
                        generatedVideoUri TEXT NOT NULL,
                        localVideoPath TEXT,
                        isDemo INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS index_storyboard_scenes_storyboardId ON storyboard_scenes(storyboardId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_storyboard_scenes_sceneOrder ON storyboard_scenes(sceneOrder)")
            }
        }

        val MIGRATION_5_6: Migration = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE video_projects ADD COLUMN timelineEditorJson TEXT NOT NULL DEFAULT ''")
            }
        }

        val MIGRATION_6_7: Migration = object : Migration(6, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE INDEX IF NOT EXISTS index_conversations_userId_pinned_updated ON conversations(userId, isPinned, updatedAtMillis)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_conversations_syncPending ON conversations(syncPending)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_messages_conv_ts_id ON messages(conversationId, timestampMillis, id)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_messages_status ON messages(status)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_image_history_user_created ON image_history(userId, createdAtMillis)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_video_projects_owner_updated ON video_projects(ownerId, updatedAt)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_video_generations_user_created ON video_generations(userId, createdAtMillis)")
            }
        }

        fun getInstance(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "ai_super_hub.db"
                )
                    .addMigrations(
                        MIGRATION_1_2,
                        MIGRATION_2_3,
                        MIGRATION_3_4,
                        MIGRATION_4_5,
                        MIGRATION_5_6,
                        MIGRATION_6_7
                    )
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}

package com.symmetry.ordereat.data.local

import androidx.room.ConstructedBy
import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.RoomDatabaseConstructor
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.execSQL

@Database(
    entities = [
        RestaurantEntity::class,
        MenuItemEntity::class,
        OptionGroupEntity::class,
        MemberEntity::class,
        SessionEntity::class,
        OrderLineEntity::class,
        PendingPhotoEntity::class,
    ],
    version = 4,
    exportSchema = false,
)
@TypeConverters(Converters::class)
@ConstructedBy(OrderEatDatabaseConstructor::class)
abstract class OrderEatDatabase : RoomDatabase() {
    abstract fun masterDataDao(): MasterDataDao
    abstract fun memberDao(): MemberDao
    abstract fun sessionDao(): SessionDao
    abstract fun pendingPhotoDao(): PendingPhotoDao

    companion object {
        /** 改了會讀不到手機上的現有資料 */
        const val FILE_NAME = "order_eat.db"

        val MIGRATIONS get() = arrayOf(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4)

        /** v2：餐廳加 Google 地圖連結 */
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(connection: SQLiteConnection) {
                connection.execSQL("ALTER TABLE restaurants ADD COLUMN mapUrl TEXT NOT NULL DEFAULT ''")
            }
        }

        /** v3：餐廳加線上菜單連結 */
        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(connection: SQLiteConnection) {
                connection.execSQL("ALTER TABLE restaurants ADD COLUMN menuUrl TEXT NOT NULL DEFAULT ''")
            }
        }

        /** v4：開單跟單 */
        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(connection: SQLiteConnection) {
                connection.execSQL("ALTER TABLE sessions ADD COLUMN joinOpen INTEGER NOT NULL DEFAULT 0")
                connection.execSQL("ALTER TABLE sessions ADD COLUMN openedBy TEXT NOT NULL DEFAULT ''")
                connection.execSQL("ALTER TABLE order_lines ADD COLUMN fromExtension INTEGER NOT NULL DEFAULT 0")
            }
        }
    }
}

/** 實作由 Room 在各平台產生 */
@Suppress("KotlinNoActualForExpect")
expect object OrderEatDatabaseConstructor : RoomDatabaseConstructor<OrderEatDatabase> {
    override fun initialize(): OrderEatDatabase
}

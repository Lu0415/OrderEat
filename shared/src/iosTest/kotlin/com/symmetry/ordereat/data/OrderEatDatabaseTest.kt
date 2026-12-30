package com.symmetry.ordereat.data

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.room.Room
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.sqlite.execSQL
import com.symmetry.ordereat.data.local.AppPreferences
import com.symmetry.ordereat.data.local.OrderEatDatabase
import com.symmetry.ordereat.data.photo.MenuPhotoStore
import com.symmetry.ordereat.data.remote.ApiConfig
import com.symmetry.ordereat.data.sync.UploadScheduler
import com.symmetry.ordereat.data.time.SystemClock
import com.symmetry.ordereat.domain.model.Restaurant
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.MockRequestHandleScope
import io.ktor.client.engine.mock.respond
import io.ktor.client.request.HttpResponseData
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate
import okio.Path.Companion.toPath
import platform.Foundation.NSTemporaryDirectory
import platform.Foundation.NSUUID
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** 需要真的 SQLite，所以只在 iOS 模擬器跑 */
class OrderEatDatabaseTest {

    private val base = NSTemporaryDirectory() + NSUUID().UUIDString
    private val driver = BundledSQLiteDriver()

    private fun open() = Room.databaseBuilder<OrderEatDatabase>("$base.db")
        .addMigrations(*OrderEatDatabase.MIGRATIONS)
        .setDriver(driver)
        .build()

    private var scheduled = 0

    private fun dataLayer(db: OrderEatDatabase, handler: suspend MockRequestHandleScope.() -> HttpResponseData) = DataLayer(
        database = db,
        preferences = AppPreferences(PreferenceDataStoreFactory.createWithPath { "$base.preferences_pb".toPath() }),
        httpClient = HttpClient(MockEngine { handler() }),
        apiConfig = ApiConfig("https://script.example/exec", "t"),
        clock = SystemClock(),
        scheduler = object : UploadScheduler { override fun schedule() { scheduled++ } },
        photoStore = object : MenuPhotoStore {
            override suspend fun save(imageUri: String, fileName: String) = fileName
            override suspend fun readBase64(path: String) = "AA=="
            override suspend fun delete(path: String) = Unit
        },
    )

    /** 執行 [upload]，等請求送出後取消，模擬上傳途中離開畫面或背景工作被換掉 */
    private suspend fun TestScope.cancelDuringRequest(db: OrderEatDatabase, upload: suspend (DataLayer) -> Unit): DataLayer {
        val sending = CompletableDeferred<Unit>()
        val data = dataLayer(db) { sending.complete(Unit); awaitCancellation() }
        val job = launch { upload(data) }
        sending.await()
        job.cancelAndJoin()
        return data
    }

    @Test
    fun leavingWhileSubmittingSchedulesUpload() = runTest {
        val db = open()
        val data = cancelDuringRequest(db) { data ->
            data.sessions.submit(data.sessions.createSession(LocalDate(2026, 12, 30), "午餐", RESTAURANT))
        }
        assertEquals(1, scheduled)
        assertEquals(1, data.sync.observePendingCount().first())
        db.close()
    }

    @Test
    fun leavingWhileUploadingPhotoSchedulesUpload() = runTest {
        val db = open()
        val data = cancelDuringRequest(db) { it.menu.uploadMenuPhoto("r1", "content://photo") }
        assertEquals(1, scheduled)
        assertEquals(1, data.sync.observePendingCount().first())
        db.close()
    }

    @Test
    fun cancelledMemberUploadStaysPending() = runTest {
        val db = open()
        val data = cancelDuringRequest(db) {
            it.members.addMember("Ann")
            it.uploadPending()
        }
        assertEquals(1, data.sync.observePendingCount().first())
        db.close()
    }

    @Test
    fun memberChangedDuringUploadIsUploadedAgain() = runTest {
        val db = open()
        var requests = 0
        lateinit var data: DataLayer
        data = dataLayer(db) {
            if (requests++ == 0) data.members.addMember("Bob")
            respond("""{"ok":true,"data":{"count":1}}""")
        }
        data.members.addMember("Ann")
        assertTrue(data.uploadPending())
        assertEquals(1, data.sync.observePendingCount().first())
        assertTrue(data.uploadPending())
        assertEquals(0, data.sync.observePendingCount().first())
        assertEquals(2, requests)
        db.close()
    }

    @Test
    fun migratesFromFirstVersionWithoutLosingData() = runTest {
        driver.open("$base.db").apply {
            VERSION_1.forEach { execSQL(it) }
            execSQL("INSERT INTO restaurants VALUES('r1','店一','[\"飯\"]','02','台北','','',0)")
            execSQL("INSERT INTO members VALUES('u1','Ann',1,5,0)")
            execSQL("INSERT INTO sessions VALUES('s1','2026-10-07','午餐','r1','店一','備註','SUBMITTED',9,0,0,9)")
            execSQL("INSERT INTO order_lines VALUES('l1','s1','u1','Ann',NULL,'燒腩飯','[]',2,120,'不要蔥',7)")
            execSQL("PRAGMA user_version = 1")
            close()
        }

        val db = open()
        val restaurant = db.masterDataDao().observeRestaurants().first().single()
        assertEquals(listOf("飯"), restaurant.categories)
        assertEquals("" to "", restaurant.mapUrl to restaurant.menuUrl)
        assertEquals("Ann", db.memberDao().getAll().single().name)
        val session = db.sessionDao().getWithLines("s1")!!
        assertFalse(session.session.joinOpen)
        assertEquals("備註", session.session.note)
        assertEquals("不要蔥", session.lines.single().note)
        assertFalse(session.lines.single().fromExtension)
        db.close()
    }

    @Test
    fun syncSavesMenuMembersAndRecentSessions() = runTest {
        val db = open()
        val data = dataLayer(db) { respond(BOOTSTRAP) }

        repeat(2) { assertTrue(data.sync.syncMasterData().isSuccess) } // 重複同步不會重複新增

        assertEquals(listOf("店一", "店二"), data.menu.observeRestaurants().first().map { it.name })
        val menu = data.menu.observeMenu("r1").first()
        assertEquals("飯量", menu.groupsOf(menu.items.single()).single().name)
        assertEquals("Ann", data.members.observeMembers().first().single().name)
        val session = data.sessions.observeSessions().first().single()
        assertEquals("r1" to 300, session.restaurantId to session.total)
        assertTrue(data.settings.settings.first().lastSyncAt != null)
        db.close()
    }

    private companion object {
        val RESTAURANT = Restaurant(id = "r1", name = "店一", categories = emptyList(), phone = "", address = "", note = "", menuPhotoUrl = null)

        const val BOOTSTRAP = """{"ok":true,"data":{
            "restaurants":[{"id":"r1","name":"店一","categories":["飯"]},{"id":"r2","name":"店二"}],
            "menuItems":[{"id":"m1","restaurantId":"r1","name":"燒腩飯","price":120,"optionGroupIds":["g1"]}],
            "optionGroups":[{"id":"g1","name":"飯量","type":"single","choices":[{"name":"少飯","price":0}]}],
            "members":[{"id":"u1","name":"Ann"}],
            "recentSessions":[{"sessionId":"s1","date":"2026-10-07","restaurantId":"r1","restaurantName":"店一","total":300}],
            "sessionIds":["s1"]}}"""

        val VERSION_1 = listOf(
            "CREATE TABLE restaurants (id TEXT NOT NULL, name TEXT NOT NULL, categories TEXT NOT NULL, phone TEXT NOT NULL, address TEXT NOT NULL, note TEXT NOT NULL, menuPhotoUrl TEXT NOT NULL, sortOrder INTEGER NOT NULL, PRIMARY KEY(id))",
            "CREATE TABLE menu_items (id TEXT NOT NULL, restaurantId TEXT NOT NULL, name TEXT NOT NULL, price INTEGER NOT NULL, optionGroupIds TEXT NOT NULL, sortOrder INTEGER NOT NULL, PRIMARY KEY(id))",
            "CREATE INDEX index_menu_items_restaurantId ON menu_items (restaurantId)",
            "CREATE TABLE option_groups (id TEXT NOT NULL, restaurantId TEXT NOT NULL, name TEXT NOT NULL, type TEXT NOT NULL, required INTEGER NOT NULL, maxSelect INTEGER NOT NULL, choices TEXT NOT NULL, sortOrder INTEGER NOT NULL, PRIMARY KEY(id))",
            "CREATE TABLE members (id TEXT NOT NULL, name TEXT NOT NULL, active INTEGER NOT NULL, updatedAt INTEGER NOT NULL, sortOrder INTEGER NOT NULL, PRIMARY KEY(id))",
            "CREATE TABLE sessions (id TEXT NOT NULL, date TEXT NOT NULL, mealType TEXT NOT NULL, restaurantId TEXT, restaurantName TEXT NOT NULL, note TEXT NOT NULL, status TEXT NOT NULL, submittedAt INTEGER, isRemoteOnly INTEGER NOT NULL, remoteTotal INTEGER NOT NULL, updatedAt INTEGER NOT NULL, PRIMARY KEY(id))",
            "CREATE TABLE order_lines (id TEXT NOT NULL, sessionId TEXT NOT NULL, memberId TEXT, memberName TEXT NOT NULL, menuItemId TEXT, itemName TEXT NOT NULL, selections TEXT NOT NULL, quantity INTEGER NOT NULL, unitPrice INTEGER NOT NULL, note TEXT NOT NULL, createdAt INTEGER NOT NULL, PRIMARY KEY(id), FOREIGN KEY(sessionId) REFERENCES sessions(id) ON UPDATE NO ACTION ON DELETE CASCADE)",
            "CREATE INDEX index_order_lines_sessionId ON order_lines (sessionId)",
            "CREATE TABLE pending_photos (restaurantId TEXT NOT NULL, filePath TEXT NOT NULL, createdAt INTEGER NOT NULL, PRIMARY KEY(restaurantId))",
        )
    }
}

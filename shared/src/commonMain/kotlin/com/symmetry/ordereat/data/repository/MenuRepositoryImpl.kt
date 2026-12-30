package com.symmetry.ordereat.data.repository

import com.symmetry.ordereat.data.local.MasterDataDao
import com.symmetry.ordereat.data.local.PendingPhotoDao
import com.symmetry.ordereat.data.local.PendingPhotoEntity
import com.symmetry.ordereat.data.mapper.toDomain
import com.symmetry.ordereat.data.photo.MenuPhotoStore
import com.symmetry.ordereat.data.remote.ApiException
import com.symmetry.ordereat.data.remote.OrderEatApi
import com.symmetry.ordereat.data.remote.TransientApiException
import com.symmetry.ordereat.data.remote.UploadPhotoPayload
import com.symmetry.ordereat.data.sync.UploadScheduler
import com.symmetry.ordereat.domain.model.Restaurant
import com.symmetry.ordereat.domain.model.RestaurantMenu
import com.symmetry.ordereat.domain.repository.AppClock
import com.symmetry.ordereat.domain.repository.MenuRepository
import com.symmetry.ordereat.domain.repository.UploadOutcome
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine

class MenuRepositoryImpl(
    private val masterDao: MasterDataDao,
    private val photoDao: PendingPhotoDao,
    private val api: OrderEatApi,
    private val photoStore: MenuPhotoStore,
    private val clock: AppClock,
    private val scheduler: UploadScheduler,
) : MenuRepository {

    override fun observeRestaurants(): Flow<List<Restaurant>> =
        combine(masterDao.observeRestaurants(), photoDao.observeAll()) { restaurants, photos ->
            val pending = photos.associate { it.restaurantId to it.filePath }
            restaurants.map { it.toDomain(pending[it.id]) }
        }

    override fun observeRestaurant(id: String): Flow<Restaurant?> =
        combine(masterDao.observeRestaurant(id), photoDao.observeAll()) { restaurant, photos ->
            restaurant?.toDomain(photos.firstOrNull { it.restaurantId == id }?.filePath)
        }

    override fun observeMenu(restaurantId: String): Flow<RestaurantMenu> =
        combine(masterDao.observeMenuItems(restaurantId), masterDao.observeOptionGroups(restaurantId)) { items, groups ->
            RestaurantMenu(
                items = items.map { it.toDomain() },
                optionGroups = groups.map { it.toDomain() }.associateBy { it.id },
            )
        }

    override suspend fun uploadMenuPhoto(restaurantId: String, imageUri: String): UploadOutcome {
        val path = try {
            photoStore.save(imageUri, "${restaurantId}_${clock.nowMillis()}.jpg")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            return UploadOutcome.Failed("照片處理失敗：${e.message.orEmpty()}")
        }

        // 一店一張：取代尚未上傳的舊照片
        photoDao.getAll().firstOrNull { it.restaurantId == restaurantId }?.let { photoStore.delete(it.filePath) }
        val pending = PendingPhotoEntity(restaurantId, path, clock.nowMillis())
        photoDao.upsert(pending)

        return try {
            upload(pending)
            UploadOutcome.Uploaded
        } catch (e: TransientApiException) {
            scheduler.schedule()
            UploadOutcome.Queued(e.message.orEmpty())
        } catch (e: ApiException) {
            // 後端明確拒絕（權限、找不到餐廳…），重試也不會好：不留在手機假裝會補送
            photoDao.deleteIfSame(pending.restaurantId, pending.filePath)
            photoStore.delete(path)
            UploadOutcome.Failed("上傳失敗：${e.message.orEmpty()}")
        } catch (e: CancellationException) {
            // 上傳途中離開畫面會中斷請求，改由背景補送
            scheduler.schedule()
            throw e
        }
    }

    /** 背景 Worker 用：回傳是否全部成功 */
    suspend fun uploadPendingPhotos(): Boolean {
        var allOk = true
        photoDao.getAll().forEach { pending ->
            try {
                upload(pending)
            } catch (e: ApiException) {
                allOk = false
            }
        }
        return allOk
    }

    private suspend fun upload(pending: PendingPhotoEntity) {
        val base64 = photoStore.readBase64(pending.filePath)
        if (base64 == null) {
            photoDao.deleteIfSame(pending.restaurantId, pending.filePath)
            return
        }
        val result = api.uploadPhoto(UploadPhotoPayload(pending.restaurantId, base64))
        masterDao.updatePhotoUrl(pending.restaurantId, result.url)
        photoDao.deleteIfSame(pending.restaurantId, pending.filePath)
        photoStore.delete(pending.filePath)
    }
}

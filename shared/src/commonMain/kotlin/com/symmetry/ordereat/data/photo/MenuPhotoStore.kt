package com.symmetry.ordereat.data.photo

/** 待上傳菜單照片的檔案處理，由各平台實作 */
interface MenuPhotoStore {
    /** 把 [imageUri] 縮小後存進 App 目錄，回傳檔案路徑；失敗時丟例外，不留下檔案 */
    suspend fun save(imageUri: String, fileName: String): String

    /** 檔案不存在時回傳 null */
    suspend fun readBase64(path: String): String?

    suspend fun delete(path: String)
}

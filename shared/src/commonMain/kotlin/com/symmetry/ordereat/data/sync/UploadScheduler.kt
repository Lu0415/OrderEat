package com.symmetry.ordereat.data.sync

/** 安排在有網路時補送資料；怎麼排由各平台決定（Android 用 WorkManager） */
interface UploadScheduler {
    fun schedule()
}

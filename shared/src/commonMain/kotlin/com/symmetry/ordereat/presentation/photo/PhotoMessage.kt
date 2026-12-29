package com.symmetry.ordereat.presentation.photo

import com.symmetry.ordereat.domain.repository.UploadOutcome

/** 上傳結果轉成提示文字 */
fun UploadOutcome.photoMessage(): String = when (this) {
    UploadOutcome.Uploaded -> "菜單照片已更新"
    is UploadOutcome.Queued -> "已存在手機，有網路會自動上傳（$reason）"
    is UploadOutcome.Failed -> reason
}

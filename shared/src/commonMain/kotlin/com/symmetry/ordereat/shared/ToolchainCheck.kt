package com.symmetry.ordereat.shared

import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

/** 各平台自己實作的部分（expect/actual） */
expect fun platformName(): String

/** 階段 A 用來確認 Kotlin、SKIE、Xcode 能一起運作；階段 B 有真的功能後刪除 */
class ToolchainCheck {
    val summary: String = "Kotlin ${KotlinVersion.CURRENT} on ${platformName()}"

    /** 確認 Flow 能在 Swift 用 for await 接收 */
    fun countTo(max: Int): Flow<Int> = flow {
        for (i in 1..max) {
            emit(i)
            delay(200)
        }
    }
}

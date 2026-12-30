package com.symmetry.ordereat

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelStore

/** iOS 沒有 Activity 管理 ViewModel 的生命週期，由 SwiftUI 在畫面結束時呼叫 [clear] 停止背景工作 */
class ViewModelHost<VM : ViewModel>(val viewModel: VM) {
    private val store = ViewModelStore().apply { put("viewModel", viewModel) }

    fun clear() = store.clear()
}

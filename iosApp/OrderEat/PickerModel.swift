import Observation
import Shared

/// 把共用 PickerViewModel 的狀態轉給 SwiftUI；邏輯都在 Kotlin
@MainActor
@Observable
final class PickerModel {
    private(set) var state: PickerState
    private(set) var syncing = false
    var message: String?
    var urlToOpen: String?

    @ObservationIgnored private let host: ViewModelHost<PickerViewModel>

    init(mealType: String) {
        host = IosDependencies.shared.pickerViewModel(mealType: mealType)
        state = host.viewModel.pickerState.value
    }

    isolated deinit {
        host.clear()
    }

    func send(_ intent: PickerIntent) {
        host.viewModel.onIntent(intent: intent)
    }

    func sync() async {
        syncing = true
        defer { syncing = false }
        do {
            let error = try await IosDependencies.shared.sync()
            message = error.map { "同步失敗：\($0)" } ?? "菜單已更新"
        } catch {
            message = "同步已取消"
        }
    }

    func observeState() async {
        for await newState in host.viewModel.pickerState {
            state = newState
        }
    }

    func observeEffects() async {
        for await effect in host.viewModel.pickerEffect {
            switch onEnum(of: effect) {
            case .openUrl(let effect): urlToOpen = effect.url
            case .showMessage(let effect): message = effect.message
            case .navigateToOrder: break // iOS 試做版不開單
            }
        }
    }
}

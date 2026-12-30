import Observation
import Shared

/// 把共用 ViewModel 的狀態轉給 SwiftUI，每個畫面都用這一個；邏輯都在 Kotlin
///
/// 畫面要在 `.task` 呼叫 `observe()` 才會收到更新，畫面結束時會停止 Kotlin 的背景工作
@MainActor
@Observable
final class ScreenModel<VM: Lifecycle_viewmodelViewModel, State: AnyObject> {
    private(set) var state: State
    var viewModel: VM { host.viewModel }

    @ObservationIgnored private let host: ViewModelHost<VM>
    @ObservationIgnored private let flow: SkieSwiftStateFlow<State>

    init(_ host: ViewModelHost<VM>, state: (VM) -> SkieSwiftStateFlow<State>) {
        self.host = host
        flow = state(host.viewModel)
        self.state = flow.value
    }

    isolated deinit {
        host.clear()
    }

    func observe() async {
        for await newState in flow {
            state = newState
        }
    }
}

import Shared
import SwiftUI

typealias HomeModel = ScreenModel<HomeViewModel, HomeState>

@main
struct OrderEatApp: App {
    var body: some Scene {
        WindowGroup {
            RootView()
        }
    }
}

struct RootView: View {
    /// 同步狀態兩個分頁共用，所以放在最外層
    @State private var home = HomeModel(IosDependencies.shared.homeViewModel()) { $0.homeState }
    @State private var message: String?

    var body: some View {
        TabView {
            Tab("選餐廳", systemImage: "dice") { PickerView() }
            Tab("餐廳", systemImage: "fork.knife") { RestaurantsView() }
        }
        .environment(home)
        .task { await home.observe() }
        .task {
            for await effect in home.viewModel.homeEffect {
                if case .showMessage(let effect) = onEnum(of: effect) { message = effect.message }
            }
        }
        .messageAlert($message)
    }
}

struct SyncButton: View {
    @Environment(HomeModel.self) private var home

    var body: some View {
        Button { home.viewModel.onIntent(intent: HomeIntentSync.shared) } label: {
            if home.state.syncing {
                ProgressView()
            } else {
                Label("同步", systemImage: "arrow.clockwise")
            }
        }
        .disabled(home.state.syncing)
    }
}

extension View {
    func messageAlert(_ message: Binding<String?>) -> some View {
        alert(
            message.wrappedValue ?? "",
            isPresented: Binding(get: { message.wrappedValue != nil }, set: { if !$0 { message.wrappedValue = nil } })
        ) {}
    }
}

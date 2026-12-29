import Shared
import SwiftUI

/// 可以前往的畫面，對應 Android 的 Routes.kt
enum Route: Hashable {
    case picker
    case restaurants
    case restaurant(id: String)
    case menuPhoto(name: String, url: String)
}

struct HomeView: View {
    @State private var model = ScreenModel(IosDependencies.shared.homeViewModel()) { $0.homeState }
    @State private var message: String?
    @State private var path: [Route] = []

    private var state: HomeState { model.state }

    var body: some View {
        NavigationStack(path: $path) {
            List {
                syncBar
                if state.restaurantCount > 0 && !state.todaySessions.isEmpty {
                    Section("今天的團（\(state.today.description())）") {
                        ForEach(state.todaySessions, id: \.id) { SessionRow(session: $0) }
                    }
                }
            }
            .overlay { emptyState }
            .navigationTitle("今天吃什麼")
            .toolbar {
                NavigationLink(value: Route.restaurants) { Label("餐廳詳細", systemImage: "fork.knife") }
            }
            .safeAreaInset(edge: .bottom, alignment: .trailing) {
                if state.restaurantCount > 0 {
                    // Android 是「開新團」；iOS 試做版只選店，不建立訂單
                    NavigationLink(value: Route.picker) { Label("選餐廳", systemImage: "dice") }
                        .buttonStyle(.glassProminent)
                        .controlSize(.extraLarge)
                        .padding()
                }
            }
            .navigationDestination(for: Route.self) { route in
                switch route {
                case .picker: PickerView(open: open)
                case .restaurants: RestaurantsView()
                case .restaurant(let id): RestaurantDetailView(restaurantId: id, open: open)
                case .menuPhoto(let name, let url): MenuPhotoView(name: name, url: url)
                }
            }
        }
        .task { await model.observe() }
        .task {
            for await effect in model.viewModel.homeEffect {
                if case .showMessage(let effect) = onEnum(of: effect) { message = effect.message }
            }
        }
        .messageAlert($message)
    }

    private func open(_ route: Route) { path.append(route) }

    private var syncBar: some View {
        HStack {
            Text(state.lastSyncAt.map { "菜單更新於 \(formatTime(millis: $0.int64Value))" } ?? "尚未同步過菜單")
                .font(.footnote)
                .foregroundStyle(.secondary)
            Spacer()
            Button { model.viewModel.onIntent(intent: HomeIntentSync.shared) } label: {
                HStack(spacing: 6) {
                    if state.syncing { ProgressView() } else { Image(systemName: "arrow.clockwise") }
                    Text(state.syncing ? "同步中" : "同步")
                }
            }
            .buttonStyle(.bordered)
            .buttonBorderShape(.capsule)
            .disabled(state.syncing)
        }
        .listRowBackground(Color.clear)
        .listRowInsets(EdgeInsets())
    }

    @ViewBuilder
    private var emptyState: some View {
        if state.restaurantCount == 0 {
            ContentUnavailableView(
                state.syncing ? "同步中…" : "還沒有餐廳資料",
                systemImage: "fork.knife",
                description: Text(state.syncError.map { "同步失敗：\($0)" } ?? "按上方「同步」下載菜單")
            )
            .allowsHitTesting(false)
        } else if state.todaySessions.isEmpty {
            ContentUnavailableView(
                "\(state.today.description()) 還沒開團",
                systemImage: "calendar",
                description: Text("按右下「選餐廳」抽一間")
            )
            .allowsHitTesting(false)
        }
    }
}

/// iOS 不建立訂單，所以今天的團都是從 Sheet 同步來的，只有總計
private struct SessionRow: View {
    let session: OrderSession

    var body: some View {
        VStack(alignment: .leading, spacing: 4) {
            HStack {
                Text(session.mealType).font(.subheadline).foregroundStyle(.tint)
                Spacer()
                Text("雲端記錄").font(.footnote).foregroundStyle(.secondary)
            }
            Text(session.restaurantName).font(.title2.bold())
            Text("總計 \(formatPrice(amount: session.total))").font(.subheadline)
        }
        .padding(.vertical, 4)
    }
}

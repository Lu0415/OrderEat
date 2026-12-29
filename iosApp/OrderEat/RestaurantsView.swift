import Shared
import SwiftUI

struct RestaurantsView: View {
    @State private var model = ScreenModel(IosDependencies.shared.restaurantsViewModel()) { $0.restaurantsState }
    @Environment(HomeModel.self) private var home

    private var restaurants: [Restaurant] { model.state.restaurants }

    var body: some View {
        NavigationStack {
            List {
                Section {
                    ForEach(restaurants, id: \.id) { restaurant in
                        NavigationLink(value: restaurant.id) { RestaurantRow(restaurant: restaurant) }
                    }
                } footer: {
                    if let lastSyncAt = home.state.lastSyncAt {
                        Text("菜單更新於 \(formatTime(millis: lastSyncAt.int64Value))")
                    }
                }
            }
            .overlay {
                if restaurants.isEmpty {
                    ContentUnavailableView("還沒有餐廳資料", systemImage: "fork.knife", description: Text("按右上角的同步下載菜單"))
                }
            }
            .navigationTitle("餐廳（\(restaurants.count) 間）")
            .navigationDestination(for: String.self) { RestaurantDetailView(restaurantId: $0) }
            .toolbar { SyncButton() }
        }
        .task { await model.observe() }
    }
}

private struct RestaurantRow: View {
    let restaurant: Restaurant

    var body: some View {
        HStack(spacing: 12) {
            MenuPhoto(url: restaurant.menuPhotoUrl, contentMode: .fill)
                .frame(width: 56, height: 56)
                .clipShape(.rect(cornerRadius: 8))
            VStack(alignment: .leading) {
                Text(restaurant.name)
                Text(info).font(.footnote).foregroundStyle(.secondary)
            }
        }
    }

    private var info: String {
        let photo = restaurant.menuPhotoUrl == nil ? "尚無菜單照片" : ""
        return [restaurant.categories.joined(separator: "・"), photo].filter { !$0.isEmpty }.joined(separator: "　")
    }
}

/// 菜單照片需要網路；載不到或沒有照片時顯示圖示
struct MenuPhoto: View {
    let url: String?
    let contentMode: ContentMode

    var body: some View {
        AsyncImage(url: url.flatMap(URL.init(string:))) { phase in
            if let image = phase.image {
                image.resizable().aspectRatio(contentMode: contentMode)
            } else {
                ZStack {
                    Rectangle().fill(.quaternary)
                    if url != nil && phase.error == nil {
                        ProgressView()
                    } else {
                        Image(systemName: "photo.badge.exclamationmark").foregroundStyle(.secondary)
                    }
                }
            }
        }
    }
}

import Shared
import SwiftUI

struct RestaurantsView: View {
    @State private var model = ScreenModel(IosDependencies.shared.restaurantsViewModel()) { $0.restaurantsState }

    private var restaurants: [Restaurant] { model.state.restaurants }

    var body: some View {
        List {
            Section {
                ForEach(restaurants, id: \.id) { restaurant in
                    NavigationLink(value: Route.restaurant(id: restaurant.id)) { RestaurantRow(restaurant: restaurant) }
                }
            } header: {
                if !restaurants.isEmpty {
                    Text("點餐廳看詳細。店名、品項等資料請到 Google Sheet 修改，再回首頁同步。")
                        .font(.footnote)
                        .textCase(nil)
                }
            }
        }
        .overlay {
            if restaurants.isEmpty {
                ContentUnavailableView("還沒有餐廳", systemImage: "fork.knife", description: Text("回首頁按「同步」下載菜單"))
            }
        }
        .navigationTitle("餐廳詳細（\(restaurants.count) 間）")
        .navigationBarTitleDisplayMode(.inline)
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

import Shared
import SwiftUI

/// 餐廳資料只讀，以 Google Sheet 為準
struct RestaurantDetailView: View {
    @State private var model: ScreenModel<RestaurantDetailViewModel, RestaurantDetailState>
    private let open: (Route) -> Void

    init(restaurantId: String, open: @escaping (Route) -> Void) {
        self.open = open
        _model = State(initialValue: ScreenModel(
            IosDependencies.shared.restaurantDetailViewModel(restaurantId: restaurantId)
        ) { $0.detailState })
    }

    private var menu: RestaurantMenu { model.state.menu }

    var body: some View {
        List {
            if let restaurant = model.state.restaurant {
                Section {
                    MenuPhotoPreview(
                        name: restaurant.name,
                        url: restaurant.menuPhotoUrl,
                        emptyText: "目前沒有菜單照片",
                        height: 220,
                        onOpen: open
                    )
                    .listRowInsets(EdgeInsets())
                    .listRowBackground(Color.clear)
                }
                infoSection(restaurant)
                menuSection
            }
        }
        .navigationTitle(model.state.restaurant?.name ?? "餐廳")
        .navigationBarTitleDisplayMode(.inline)
        .task { await model.observe() }
    }

    private func infoSection(_ restaurant: Restaurant) -> some View {
        Section {
            infoRow("分類", restaurant.categories.joined(separator: "・"))
            infoRow("電話", restaurant.phone)
            infoRow("地址", restaurant.address)
            infoRow("備註", restaurant.note)
            HStack {
                if let url = URL(string: restaurant.mapLink) {
                    Link(destination: url) { Label("Google 地圖", systemImage: "map") }
                }
                if let link = restaurant.menuLink, let url = URL(string: link) {
                    Link(destination: url) { Label("線上菜單", systemImage: "arrow.up.right.square") }
                }
            }
            .buttonStyle(.bordered)
            .buttonBorderShape(.capsule)
        }
    }

    private func infoRow(_ label: String, _ value: String) -> some View {
        HStack(alignment: .firstTextBaseline) {
            Text(label).foregroundStyle(.secondary).frame(width: 56, alignment: .leading)
            Text(value.isEmpty ? "—" : value)
        }
        .listRowSeparator(.hidden)
    }

    private var menuSection: some View {
        Section {
            ForEach(menu.items, id: \.id) { item in
                LabeledContent {
                    Text(formatPrice(amount: item.price))
                } label: {
                    Text(item.name)
                    let groups = menu.groupsOf(item: item).map(\.name)
                    if !groups.isEmpty { Text(groups.joined(separator: "、")) }
                }
            }
        } header: {
            Text("品項（\(menu.items.count)）")
        } footer: {
            Text(menu.items.isEmpty ? "Sheet 還沒有這間店的品項" : "店家資料與品項請到 Google Sheet 修改，回首頁按「同步」後更新")
        }
    }
}

import Shared
import SwiftUI

struct PickerView: View {
    @State private var model = ScreenModel(IosDependencies.shared.pickerViewModel(mealType: "午餐")) { $0.pickerState }
    @State private var message: String?
    @Environment(\.openURL) private var openURL

    private var state: PickerState { model.state }

    var body: some View {
        NavigationStack {
            Form {
                if !state.categories.isEmpty { categorySection }
                if !state.restaurants.isEmpty {
                    excludeSection
                    resultSection
                }
            }
            .navigationTitle("選餐廳")
            .toolbar { SyncButton() }
            .overlay {
                if state.restaurants.isEmpty {
                    ContentUnavailableView("還沒有餐廳資料", systemImage: "fork.knife", description: Text("按右上角的同步下載菜單"))
                }
            }
            .safeAreaInset(edge: .bottom) { actionButtons }
        }
        .task { await model.observe() }
        .task {
            for await effect in model.viewModel.pickerEffect {
                switch onEnum(of: effect) {
                case .openUrl(let effect): if let url = URL(string: effect.url) { openURL(url) }
                case .showMessage(let effect): message = effect.message
                case .navigateToOrder: break // iOS 試做版不開單
                }
            }
        }
        .alert("沒有店可以抽", isPresented: allExcludedShown) {
            Button("忽略並抽") { send(PickerIntentRollIgnoringExclude.shared) }
            Button("取消", role: .cancel) {}
        } message: {
            Text("符合分類的店，今天與前 \(state.excludeDays) 天內都吃過了。要忽略「排除最近吃過」再抽一次嗎？")
        }
        .messageAlert($message)
        .sheet(isPresented: manualPickerShown) {
            ManualPickerView(state: state) { send(PickerIntentPickManually(restaurant: $0)) }
        }
    }

    // MARK: - 區塊

    private var categorySection: some View {
        Section("分類（不選 = 全部）") {
            ScrollView(.horizontal) {
                HStack {
                    ForEach(state.categories, id: \.self) { category in
                        Toggle(category, isOn: Binding(
                            get: { state.selectedCategories.contains(category) },
                            set: { _ in send(PickerIntentToggleCategory(category: category)) }
                        ))
                        .toggleStyle(.button)
                        .buttonStyle(.bordered)
                        .buttonBorderShape(.capsule)
                    }
                }
            }
            .scrollIndicators(.hidden)
        }
    }

    private var excludeSection: some View {
        Section {
            Toggle("排除最近吃過的店", isOn: Binding(
                get: { state.excludeEnabled },
                set: { send(PickerIntentSetExcludeEnabled(enabled: $0)) }
            ))
            Stepper(
                "排除天數：\(state.excludeDays) 天",
                onIncrement: state.excludeDays < AppSettings.companion.MAX_EXCLUDE_DAYS ? { changeDays(1) } : nil,
                onDecrement: state.excludeDays > AppSettings.companion.MIN_EXCLUDE_DAYS ? { changeDays(-1) } : nil
            )
        } footer: {
            if state.excludeEnabled && !state.excludedNames.isEmpty {
                Text("目前排除：\(state.excludedNames.joined(separator: "、"))")
            }
        }
    }

    private var resultSection: some View {
        Section {
            VStack(spacing: 8) {
                if state.rolling {
                    Text(state.rollingName ?? "")
                        .font(.title)
                        .foregroundStyle(.secondary)
                } else if let picked = state.picked {
                    PickedRestaurantView(restaurant: picked) { send(PickerIntentConfirm.shared) }
                } else {
                    Text("按下方「抽一間」\n不喜歡可以重抽")
                        .foregroundStyle(.secondary)
                }
            }
            .multilineTextAlignment(.center)
            .frame(maxWidth: .infinity, minHeight: 180)
        }
    }

    private var actionButtons: some View {
        GlassEffectContainer {
            HStack(spacing: 12) {
                Button { send(PickerIntentShowManualPicker.shared) } label: {
                    Label("自己選", systemImage: "hand.tap").frame(maxWidth: .infinity)
                }
                .buttonStyle(.glass)

                Button { send(PickerIntentRoll.shared) } label: {
                    Label(rollTitle, systemImage: "dice").frame(maxWidth: .infinity)
                }
                .buttonStyle(.glassProminent)
            }
            .controlSize(.large)
            .disabled(state.rolling || state.restaurants.isEmpty)
        }
        .padding()
    }

    private var rollTitle: String {
        if state.rolling { return "抽籤中…" }
        return state.picked == nil ? "抽一間" : "重抽"
    }

    private func send(_ intent: PickerIntent) {
        model.viewModel.onIntent(intent: intent)
    }

    private func changeDays(_ delta: Int32) {
        send(PickerIntentChangeExcludeDays(delta: delta))
    }

    // MARK: - 彈窗狀態（由 Kotlin 決定開關，SwiftUI 關閉時通知回去）

    private var allExcludedShown: Binding<Bool> {
        Binding(
            get: { state.showAllExcludedDialog },
            set: { if !$0 { send(PickerIntentDismissAllExcludedDialog.shared) } }
        )
    }

    private var manualPickerShown: Binding<Bool> {
        Binding(
            get: { state.showManualPicker },
            set: { if !$0 { send(PickerIntentDismissManualPicker.shared) } }
        )
    }
}

private struct PickedRestaurantView: View {
    let restaurant: Restaurant
    let onOpenMenu: () -> Void

    var body: some View {
        Text("就吃這間！").font(.subheadline).foregroundStyle(.tint)
        Text(restaurant.name).font(.largeTitle.bold())
        if !restaurant.categories.isEmpty { Text(restaurant.categories.joined(separator: "・")) }
        if !restaurant.phone.isEmpty { Text("☎ \(restaurant.phone)") }
        if !restaurant.note.isEmpty { Text(restaurant.note).font(.footnote).foregroundStyle(.red) }
        if restaurant.menuLink != nil {
            Button("開啟點餐連結", action: onOpenMenu)
                .buttonStyle(.borderedProminent)
        }
        if let url = URL(string: restaurant.mapLink) {
            Link(destination: url) { Label("Google 地圖", systemImage: "map") }
                .buttonStyle(.bordered)
        }
    }
}

private struct ManualPickerView: View {
    let state: PickerState
    let onPick: (Restaurant) -> Void
    @Environment(\.dismiss) private var dismiss

    var body: some View {
        NavigationStack {
            List(state.restaurants, id: \.id) { restaurant in
                Button { onPick(restaurant) } label: {
                    VStack(alignment: .leading) {
                        Text(restaurant.name).foregroundStyle(.primary)
                        Text(info(restaurant)).font(.footnote).foregroundStyle(.secondary)
                    }
                }
                .tint(.primary)
            }
            .navigationTitle("自己選餐廳")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar { ToolbarItem(placement: .cancellationAction) { Button("取消") { dismiss() } } }
        }
    }

    private func info(_ restaurant: Restaurant) -> String {
        let recent = state.excludedNames.contains(restaurant.name) ? ["最近吃過"] : []
        return ([restaurant.categories.joined(separator: "・")] + recent).joined(separator: "　")
    }
}

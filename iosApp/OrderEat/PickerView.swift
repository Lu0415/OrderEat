import Shared
import SwiftUI

struct PickerView: View {
    let open: (Route) -> Void

    @State private var model = ScreenModel(IosDependencies.shared.pickerViewModel(mealType: "午餐")) { $0.pickerState }
    @State private var message: String?
    @Environment(\.openURL) private var openURL

    private var state: PickerState { model.state }

    var body: some View {
        Form {
            if !state.categories.isEmpty { categorySection }
            excludeSection
            resultSection
            actionButtons
        }
        .listSectionSpacing(12)
        .contentMargins(.top, 0, for: .scrollContent)
        .navigationTitle("選餐廳")
        .navigationBarTitleDisplayMode(.inline)
        .toolbar {
            Button("自己選") { send(PickerIntentShowManualPicker.shared) }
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
            Toggle(isOn: Binding(
                get: { state.excludeEnabled },
                set: { send(PickerIntentSetExcludeEnabled(enabled: $0)) }
            )) {
                Text("排除最近吃過的店")
                Text(excludeDescription)
            }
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
            VStack(spacing: 6) {
                if state.rolling {
                    Text(state.rollingName ?? "")
                        .font(.title)
                        .foregroundStyle(.secondary)
                } else if let picked = state.picked {
                    PickedRestaurantView(restaurant: picked, open: open)
                } else {
                    Text("按下方「抽一間」\n不喜歡可以重抽")
                        .foregroundStyle(.secondary)
                }
            }
            .multilineTextAlignment(.center)
            .frame(maxWidth: .infinity, minHeight: 180)
        }
    }

    private var hasMenuLink: Bool { state.picked?.menuLink != nil }

    private var actionButtons: some View {
        GlassEffectContainer {
            HStack(spacing: 12) {
                if state.picked != nil && !state.rolling {
                    // iOS 試做版不開單，所以沒有 Android 的「確定，開始點餐」
                    if hasMenuLink {
                        rollButton.buttonStyle(.glass)
                        Button { send(PickerIntentConfirm.shared) } label: {
                            actionLabel("開啟點餐連結", systemImage: "arrow.up.right.square")
                        }
                        .buttonStyle(.glassProminent)
                    } else {
                        rollButton.buttonStyle(.glassProminent)
                    }
                } else {
                    Button { send(PickerIntentShowManualPicker.shared) } label: {
                        actionLabel("自己選", systemImage: "hand.tap")
                    }
                    .buttonStyle(.glass)
                    rollButton.buttonStyle(.glassProminent)
                }
            }
            .controlSize(.large)
            .disabled(state.rolling || state.restaurants.isEmpty)
        }
        .listRowBackground(Color.clear)
        .listRowInsets(EdgeInsets())
    }

    private var rollButton: some View {
        Button { send(PickerIntentRoll.shared) } label: {
            actionLabel(rollTitle, systemImage: "dice")
        }
    }

    /// 不用 Label：在 Form 裡圖示會被染成強調色，放在藍色按鈕上會看不見
    private func actionLabel(_ title: String, systemImage: String) -> some View {
        HStack(spacing: 8) {
            Image(systemName: systemImage)
            Text(title)
        }
        .frame(maxWidth: .infinity)
    }

    private var rollTitle: String {
        if state.rolling { return "抽籤中…" }
        return state.picked == nil ? "抽一間" : "重抽"
    }

    private var excludeDescription: String {
        state.excludeEnabled
            ? "開啟中：今天與前 \(state.excludeDays) 天內吃過的店不會被抽到。"
            : "關閉中：所有店都可能被抽到。開啟後會排除今天與前 \(state.excludeDays) 天內吃過的店。"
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
    let open: (Route) -> Void

    var body: some View {
        Text("就吃這間！").font(.subheadline).foregroundStyle(.tint)
        Text(restaurant.name).font(.largeTitle.bold())
        MenuPhotoPreview(
            name: restaurant.name,
            url: restaurant.menuPhotoUrl,
            emptyText: "目前沒有菜單照片",
            height: 180,
            onOpen: open
        )
        if !restaurant.categories.isEmpty { Text(restaurant.categories.joined(separator: "・")) }
        if !restaurant.phone.isEmpty { Text("☎ \(restaurant.phone)") }
        if !restaurant.note.isEmpty { Text(restaurant.note).font(.footnote).foregroundStyle(.red) }
        if restaurant.menuLink != nil {
            Text("這間用連結點餐，按下方「開啟點餐連結」各自下單").font(.footnote).foregroundStyle(.tint)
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

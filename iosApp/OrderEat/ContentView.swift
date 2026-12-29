import Shared
import SwiftUI

/// 階段 A：確認 SwiftUI 能呼叫共用的 Kotlin，並接收 Flow
struct ContentView: View {
    private let check = ToolchainCheck()
    @State private var count = 0

    var body: some View {
        NavigationStack {
            VStack(spacing: 24) {
                Text(check.summary)
                Text("Flow：\(count) / 5")
                    .font(.title2.monospacedDigit())
                    .padding()
                    .glassEffect()
            }
            .navigationTitle("OrderEat 試做")
            .task {
                for await value in check.countTo(max: 5) {
                    count = Int(truncating: value)
                }
            }
        }
    }
}

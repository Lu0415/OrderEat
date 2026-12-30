import Shared
import SwiftUI

@main
struct OrderEatApp: App {
    var body: some Scene {
        WindowGroup {
            HomeView()
        }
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

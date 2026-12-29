import SwiftUI

/// 菜單照片全螢幕：雙指縮放、拖曳
struct MenuPhotoView: View {
    let name: String
    let url: String

    @State private var scale = 1.0
    @State private var offset = CGSize.zero
    @GestureState private var pinch = 1.0
    @GestureState private var drag = CGSize.zero

    var body: some View {
        MenuPhoto(url: url, contentMode: .fit)
            .scaleEffect(clamped(scale * pinch))
            .offset(x: offset.width + drag.width, y: offset.height + drag.height)
            .frame(maxWidth: .infinity, maxHeight: .infinity)
            .contentShape(.rect)
            .gesture(magnify.simultaneously(with: pan))
            .onTapGesture(count: 2) { withAnimation { scale = scale > 1 ? 1 : 2.5; offset = .zero } }
            .clipped()
            .background(.quaternary)
            .navigationTitle("\(name)・菜單")
            .navigationBarTitleDisplayMode(.inline)
            .accessibilityLabel("菜單照片")
    }

    private var magnify: some Gesture {
        MagnifyGesture()
            .updating($pinch) { value, pinch, _ in pinch = value.magnification }
            .onEnded { value in
                scale = clamped(scale * value.magnification)
                if scale == 1 { withAnimation { offset = .zero } }
            }
    }

    private var pan: some Gesture {
        DragGesture()
            .updating($drag) { value, drag, _ in if scale > 1 { drag = value.translation } }
            .onEnded { value in
                guard scale > 1 else { return }
                offset.width += value.translation.width
                offset.height += value.translation.height
            }
    }

    private func clamped(_ value: Double) -> Double { min(max(value, 1), 5) }
}

/// 照片預覽：有照片點擊放大，沒照片顯示 emptyText
struct MenuPhotoPreview: View {
    let name: String
    let url: String?
    let emptyText: String
    let height: CGFloat

    let onOpen: (Route) -> Void

    var body: some View {
        if let url {
            Button { onOpen(.menuPhoto(name: name, url: url)) } label: {
                Color.clear
                    .frame(maxWidth: .infinity)
                    .frame(height: height)
                    .overlay { MenuPhoto(url: url, contentMode: .fill) }
                    .clipShape(.rect(cornerRadius: 12))
                    .contentShape(.rect)
            }
            .buttonStyle(.plain)
            .accessibilityLabel("菜單照片（點擊放大）")
        } else {
            VStack(spacing: 4) {
                Image(systemName: "photo.badge.exclamationmark")
                Text(emptyText).font(.footnote)
            }
            .foregroundStyle(.secondary)
            .frame(maxWidth: .infinity)
            .frame(height: height)
            .background(.quaternary, in: .rect(cornerRadius: 12))
        }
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

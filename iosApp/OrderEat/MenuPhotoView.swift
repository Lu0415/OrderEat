import SwiftUI

/// 菜單照片全螢幕：雙指縮放、拖曳
struct MenuPhotoView: View {
    let name: String
    let url: String

    @State private var scale = 1.0
    @State private var offset = CGSize.zero
    @GestureState private var pinch = 1.0
    @GestureState private var drag = CGSize.zero
    @State private var photoSize = CGSize.zero
    @State private var screenSize = CGSize.zero

    var body: some View {
        let currentScale = clamped(scale * pinch)
        MenuPhoto(url: url, contentMode: .fit)
            .onGeometryChange(for: CGSize.self) { $0.size } action: { photoSize = $0 }
            .scaleEffect(currentScale)
            .offset(limited(offset + drag, scale: currentScale))
            .frame(maxWidth: .infinity, maxHeight: .infinity)
            .onGeometryChange(for: CGSize.self) { $0.size } action: { screenSize = $0 }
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
                offset = limited(offset, scale: scale)
            }
    }

    private var pan: some Gesture {
        DragGesture()
            .updating($drag) { value, drag, _ in if scale > 1 { drag = value.translation } }
            .onEnded { value in
                guard scale > 1 else { return }
                offset = limited(offset + value.translation, scale: scale)
            }
    }

    private func clamped(_ value: Double) -> Double { min(max(value, 1), 5) }

    /// 只能拖到照片邊緣，避免整張照片離開畫面
    private func limited(_ offset: CGSize, scale: Double) -> CGSize {
        let maxX = max(0, (photoSize.width * scale - screenSize.width) / 2)
        let maxY = max(0, (photoSize.height * scale - screenSize.height) / 2)
        return CGSize(width: min(max(offset.width, -maxX), maxX), height: min(max(offset.height, -maxY), maxY))
    }
}

private func + (lhs: CGSize, rhs: CGSize) -> CGSize {
    CGSize(width: lhs.width + rhs.width, height: lhs.height + rhs.height)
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

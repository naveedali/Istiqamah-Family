import SwiftUI
import UIKit
import Shared

struct ComposeView: UIViewControllerRepresentable {
    /// One for the whole app, so payments that finish late are always noticed.
    private static let storeKit = StoreKitTips()

    func makeUIViewController(context: Context) -> UIViewController {
        MainViewControllerKt.MainViewController(storeKit: Self.storeKit)
    }

    func updateUIViewController(_ uiViewController: UIViewController, context: Context) {}
}

struct ContentView: View {
    var body: some View {
        ComposeView()
            .ignoresSafeArea()
    }
}

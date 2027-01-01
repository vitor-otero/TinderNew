import Shared
import SwiftUI

@main
struct PertinhoApp: App {
    var body: some Scene {
        WindowGroup {
            ComposeView().ignoresSafeArea()
        }
    }
}

private struct ComposeView: UIViewControllerRepresentable {
    func makeUIViewController(context: Context) -> UIViewController {
        let url = Bundle.main.object(forInfoDictionaryKey: "ServerURL") as? String ?? "http://localhost:8080"
        return MainViewControllerKt.MainViewController(serverUrl: url)
    }

    func updateUIViewController(_ controller: UIViewController, context: Context) {}
}

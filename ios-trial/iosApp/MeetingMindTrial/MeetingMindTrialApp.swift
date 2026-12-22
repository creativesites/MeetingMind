import Shared
import SwiftUI

@main
struct MeetingMindTrialApp: App {
    private let host = TrialHost(recorder: PhoneRecorder())

    var body: some Scene {
        WindowGroup {
            SharedScreens(host: host).ignoresSafeArea()
        }
    }
}

/// Everything on screen is drawn by the shared Kotlin code.
private struct SharedScreens: UIViewControllerRepresentable {
    let host: TrialHost

    func makeUIViewController(context: Context) -> UIViewController {
        var sample = false
        var recordSeconds: Int32 = 0
        #if DEBUG
        // Set by the automatic check on GitHub, never on a phone.
        let settings = ProcessInfo.processInfo.environment
        sample = settings["TRIAL_SAMPLE"] == "1"
        recordSeconds = Int32(settings["TRIAL_RECORD_SECONDS"] ?? "") ?? 0
        #endif
        return host.screen(sample: sample, recordSeconds: recordSeconds)
    }

    func updateUIViewController(_ controller: UIViewController, context: Context) {}
}

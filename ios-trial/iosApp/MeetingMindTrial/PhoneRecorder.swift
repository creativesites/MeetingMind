import AVFoundation
import Shared
import UIKit

/// Records the microphone to one AAC file, and keeps going with the screen locked or another app open.
///
/// The file is raw AAC (ADTS): every small frame stands on its own, so if the app is killed or the
/// battery dies, everything up to the last frame written still plays. An `.m4a` would be lost.
final class PhoneRecorder: NSObject, Recorder, AVAudioRecorderDelegate {
    private var recorder: AVAudioRecorder?
    private var interrupted = false
    private var problem: String?
    private var lastMs: Int64 = 0

    override init() {
        super.init()
        let center = NotificationCenter.default
        center.addObserver(self, selector: #selector(interruptionChanged), name: AVAudioSession.interruptionNotification, object: nil)
        center.addObserver(self, selector: #selector(audioSystemRestarted), name: AVAudioSession.mediaServicesWereResetNotification, object: nil)
        center.addObserver(self, selector: #selector(cameBack), name: UIApplication.didBecomeActiveNotification, object: nil)
    }

    func start(path: String, onResult: @escaping (String?) -> Void) {
        AVAudioSession.sharedInstance().requestRecordPermission { allowed in
            DispatchQueue.main.async {
                guard allowed else {
                    onResult("MeetingMind can't use the microphone. Turn it on in Settings, Apps, MeetingMind Trial.")
                    return
                }
                onResult(self.begin(path: path))
            }
        }
    }

    private func begin(path: String) -> String? {
        interrupted = false
        problem = nil
        lastMs = 0
        do {
            let session = AVAudioSession.sharedInstance()
            try session.setCategory(.record, mode: .default)
            try session.setActive(true)
            let recorder = try AVAudioRecorder(url: URL(fileURLWithPath: path), settings: [
                AVFormatIDKey: kAudioFormatMPEG4AAC,
                AVAudioFileTypeKey: kAudioFileAAC_ADTSType,
                AVSampleRateKey: 44_100,
                AVNumberOfChannelsKey: 1,
                AVEncoderBitRateKey: 64_000,
            ])
            recorder.delegate = self
            recorder.isMeteringEnabled = true
            guard recorder.record() else { return "The recording couldn't start. Close other apps that use the microphone and try again." }
            self.recorder = recorder
            return nil
        } catch {
            return "The recording couldn't start: \(error.localizedDescription)"
        }
    }

    func stop() {
        // Cleared first, so the delegate knows this ending was asked for.
        let finished = recorder
        recorder = nil
        finished?.stop()
        interrupted = false
        try? AVAudioSession.sharedInstance().setActive(false, options: .notifyOthersOnDeactivation)
    }

    func recordedMs() -> Int64 {
        if let recorder, recorder.isRecording { lastMs = Int64(recorder.currentTime * 1000) }
        return lastMs
    }

    func level() -> Float {
        guard let recorder, recorder.isRecording else { return 0 }
        recorder.updateMeters()
        // Speech sits between about -50 dB (quiet room) and 0 dB (as loud as it goes).
        return max(0, min(1, (recorder.averagePower(forChannel: 0) + 50) / 50))
    }

    func isInterrupted() -> Bool { interrupted }

    func failure() -> String? { problem }

    // MARK: Phone calls, Siri and other apps

    @objc private func interruptionChanged(_ note: Notification) {
        guard let raw = note.userInfo?[AVAudioSessionInterruptionTypeKey] as? UInt,
              let type = AVAudioSession.InterruptionType(rawValue: raw) else { return }
        DispatchQueue.main.async {
            guard self.recorder != nil else { return }
            switch type {
            case .began: self.interrupted = true
            case .ended: self.carryOn()
            @unknown default: break
            }
        }
    }

    /// Some calls end without telling the app. Opening it again picks the recording up.
    @objc private func cameBack() {
        if interrupted { carryOn() }
    }

    /// Continues in the same file, after what was already recorded.
    private func carryOn() {
        guard let recorder, problem == nil else { return }
        try? AVAudioSession.sharedInstance().setActive(true)
        if recorder.record() { interrupted = false }
    }

    // MARK: Endings nobody asked for

    @objc private func audioSystemRestarted() {
        DispatchQueue.main.async { self.endedByItself("The iPhone's audio restarted, so recording ended here. Everything until then is safe.") }
    }

    func audioRecorderDidFinishRecording(_ recorder: AVAudioRecorder, successfully flag: Bool) {
        DispatchQueue.main.async {
            guard recorder === self.recorder else { return }
            self.endedByItself("Recording ended by itself, perhaps because the iPhone is full. Everything until then is safe.")
        }
    }

    func audioRecorderEncodeErrorDidOccur(_ recorder: AVAudioRecorder, error: Error?) {
        DispatchQueue.main.async {
            guard recorder === self.recorder else { return }
            self.endedByItself("Recording ended because of an audio problem. Everything until then is safe.")
        }
    }

    private func endedByItself(_ why: String) {
        guard recorder != nil, problem == nil else { return }
        problem = why
        interrupted = false
    }
}

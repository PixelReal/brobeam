import AVFoundation
import Foundation
import UIKit

/// Synthesizes hilarious procedural meme audio effects (Vine Boom, Bass Fart, Clown Honk, Klaxon, Modem)
/// directly in memory as 16-bit PCM WAV data — zero external audio files required!
@MainActor
final class BroSoundEngine {
    static let shared = BroSoundEngine()
    private var player: AVAudioPlayer?
    var soundEnabled: Bool = true

    private init() {}

    func triggerHapticAndSound(for moveId: String) {
        let generator = UINotificationFeedbackGenerator()
        generator.notificationOccurred(.warning)

        guard soundEnabled else { return }

        let soundType = BroMovePreset.all.first(where: { $0.id == moveId })?.soundType ?? "boom"
        let wavData = Self.generateWav(type: soundType)

        do {
            try AVAudioSession.sharedInstance().setCategory(.ambient, options: [.mixWithOthers])
            try AVAudioSession.sharedInstance().setActive(true)
            player = try AVAudioPlayer(data: wavData)
            player?.volume = 0.95
            player?.prepareToPlay()
            player?.play()
        } catch {
            // Ignore audio session interruption
        }
    }

    private static func generateWav(type: String) -> Data {
        let sampleRate = 22050
        let durationSeconds: Double
        switch type {
        case "fart": durationSeconds = 0.72
        case "dap": durationSeconds = 0.38
        case "whistle": durationSeconds = 0.55
        case "honk": durationSeconds = 0.48
        case "modem": durationSeconds = 0.65
        case "alarm": durationSeconds = 0.52
        default: durationSeconds = 0.62 // "boom" (Vine boom)
        }

        let numSamples = Int(Double(sampleRate) * durationSeconds)
        var pcm = [Int16](repeating: 0, count: numSamples)
        var phase = 0.0

        for i in 0..<numSamples {
            let t = Double(i) / Double(sampleRate)
            let progress = Double(i) / Double(numSamples)
            var sample = 0.0

            switch type {
            case "fart":
                // Sawtooth flutter + sub-bass rumble
                let wobble = 58.0 + 22.0 * sin(2.0 * .pi * 19.0 * t) - 18.0 * progress
                phase += wobble / Double(sampleRate)
                let saw = 2.0 * (phase - floor(phase + 0.5))
                let flap = sin(2.0 * .pi * 27.0 * t) > -0.2 ? 1.0 : 0.25
                let env = sin(.pi * min(1.0, progress * 1.15))
                sample = tanh(saw * 2.4) * flap * env

            case "dap":
                // Crisp supersonic slap + bass thump
                let noise = Double.random(in: -1.0...1.0) * exp(-t * 36.0)
                let freq = 140.0 * exp(-t * 6.0) + 38.0
                phase += freq / Double(sampleRate)
                let sub = sin(2.0 * .pi * phase) * exp(-t * 7.5)
                sample = tanh((noise * 1.6 + sub * 1.8))

            case "whistle":
                // Cheeky upward "oil up" slide whistle
                let freq = 380.0 + 920.0 * pow(progress, 1.5)
                phase += freq / Double(sampleRate)
                let env = sin(.pi * progress)
                sample = sin(2.0 * .pi * phase) * env * 0.85

            case "honk":
                // Double clown horn honk-honk!
                let active = (progress < 0.42 || progress > 0.54) ? 1.0 : 0.05
                let f1 = progress < 0.5 ? 310.0 : 262.0
                let raw = sin(2.0 * .pi * f1 * t) + 0.5 * sin(2.0 * .pi * f1 * 2.0 * t) + 0.35 * sin(2.0 * .pi * f1 * 3.0 * t)
                sample = tanh(raw * 1.4) * active * 0.85

            case "modem":
                // Unhinged 56k braincell dial-up bleeps
                let step = Int(t * 16.0)
                let freqs = [980.0, 1650.0, 2100.0, 1200.0, 2450.0, 840.0, 1850.0]
                let f = freqs[step % freqs.count]
                phase += f / Double(sampleRate)
                sample = (sin(2.0 * .pi * phase) > 0 ? 0.65 : -0.65) * (1.0 - 0.3 * progress)

            case "alarm":
                // Broke-boy nuclear klaxon
                let f = (Int(t * 9.0) % 2 == 0) ? 880.0 : 620.0
                phase += f / Double(sampleRate)
                sample = tanh(sin(2.0 * .pi * phase) * 2.2) * 0.8

            default:
                // Bass-boosted Vine Boom drop
                let freq = 96.0 * exp(-t * 3.4) + 33.0
                phase += freq / Double(sampleRate)
                let env = exp(-t * 3.2)
                sample = tanh(sin(2.0 * .pi * phase) * 3.2) * env
            }

            let clamped = max(-1.0, min(1.0, sample))
            pcm[i] = Int16(clamped * 31000.0)
        }

        return encodeWavHeader(pcm: pcm, sampleRate: sampleRate)
    }

    private static func encodeWavHeader(pcm: [Int16], sampleRate: Int) -> Data {
        let dataSize = pcm.count * 2
        let fileSize = 36 + dataSize
        var out = Data(capacity: 44 + dataSize)

        out.append(contentsOf: "RIFF".utf8)
        out.append(uint32LE(UInt32(fileSize)))
        out.append(contentsOf: "WAVEfmt ".utf8)
        out.append(uint32LE(16))
        out.append(uint16LE(1)) // PCM
        out.append(uint16LE(1)) // Mono
        out.append(uint32LE(UInt32(sampleRate)))
        out.append(uint32LE(UInt32(sampleRate * 2)))
        out.append(uint16LE(2))
        out.append(uint16LE(16))
        out.append(contentsOf: "data".utf8)
        out.append(uint32LE(UInt32(dataSize)))

        pcm.withUnsafeBytes { rawBuffer in
            out.append(contentsOf: rawBuffer)
        }
        return out
    }

    private static func uint16LE(_ v: UInt16) -> Data {
        var le = v.littleEndian
        return withUnsafeBytes(of: &le) { Data($0) }
    }

    private static func uint32LE(_ v: UInt32) -> Data {
        var le = v.littleEndian
        return withUnsafeBytes(of: &le) { Data($0) }
    }
}

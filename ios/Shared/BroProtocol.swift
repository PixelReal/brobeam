import Foundation
import SwiftUI

enum BroConfig {
    static let defaultRoomCode = "DAWG7749"

    static func sanitizeRoom(_ raw: String) -> String {
        let cleaned = raw.lowercased().filter { $0.isLetter || $0.isNumber || $0 == "_" || $0 == "-" }
        return cleaned.isEmpty ? defaultRoomCode.lowercased() : String(cleaned.prefix(24))
    }

    static func topicName(for room: String) -> String {
        "brobeam_v1_\(sanitizeRoom(room))"
    }
}

struct BroMovePreset: Identifiable, Equatable {
    let id: String
    let buttonLabel: String
    let emoji: String
    let headline: String
    let roast: String
    let theme: String
    let soundType: String

    static let roulettePool: [(emoji: String, headline: String, roast: String, theme: String)] = [
        ("🧎‍♂️🛒", "WALMART KNEES", "Just fell to my knees in an AutoZone parking lot thinking about bro.", "cyber"),
        ("🧠🫧", "47TB LOBOTOMY", "Beaming 47 terabytes of pure unfiltered brainrot straight to your cortex.", "magenta"),
        ("🧀🧱", "WALL GOBLIN", "I am currently inside your walls eating shredded Mexican-blend cheese.", "toxic"),
        ("📞👅", "FREAKY BOB CALLING", "Freaky Bob is on Line 2 asking why you haven't dapped bro today.", "magenta"),
        ("🦐📐", "SHRIMP POSTURE", "Satellite imagery detected catastrophic C-shaped gamer spine. Sit up lil bro.", "siren"),
        ("🦆💼", "GOOSE DIAGNOSIS", "Lab results came back: 0% locked-in genes, 100% certified silly goose.", "gold"),
        ("🐦👁️", "GOVERNMENT PIGEON", "Dispatched a tactical drone pigeon to stare through your bedroom window.", "cyber"),
        ("🌡️🥶", "IQ AUDIT FAILED", "Warning: Your active IQ temporarily dipped below room temperature (Celsius).", "siren"),
        ("🧙‍♂️✨", "TESTICULAR TORSION?", "Nah jk I cast Good Vibes & Unexpected Parking Spot Right Up Front.", "gold"),
        ("🚽⚡", "SKIBIDI EMERGENCY", "Code Brown DEFCON 1. Pray for the structural integrity of this porcelain.", "toxic")
    ]

    static let all: [BroMovePreset] = [
        BroMovePreset(
            id: "fart",
            buttonLabel: "💨 FART",
            emoji: "💨☢️",
            headline: "TACTICAL CROPDUST",
            roast: "Unleashed a weaponized Crunchwrap Supreme onto your home screen (Lethality: 99.4%).",
            theme: "toxic",
            soundType: "fart"
        ),
        BroMovePreset(
            id: "dap",
            buttonLabel: "🤝 DAP",
            emoji: "🫱💥🫲",
            headline: "MACH-7 DAP REQUEST",
            roast: "HAND EXTENDED AT SUPERSONIC SPEED — DO NOT LEAVE YOUR HOMEBOY HANGING.",
            theme: "gold",
            soundType: "dap"
        ),
        BroMovePreset(
            id: "oil",
            buttonLabel: "🧴 OIL UP",
            emoji: "🧴👀",
            headline: "GET OILED UP LIL BRO",
            roast: "Costco 55-gallon drum secured. Check your front porch in 4 minutes.",
            theme: "magenta",
            soundType: "whistle"
        ),
        BroMovePreset(
            id: "cooked",
            buttonLabel: "💀 COOKED",
            emoji: "💀📉",
            headline: "OFFICIALLY COOKED",
            roast: "NASA orbital sensors confirmed zero remaining aura at your GPS coordinates.",
            theme: "siren",
            soundType: "boom"
        ),
        BroMovePreset(
            id: "braincell",
            buttonLabel: "🧠 BRAINCELL",
            emoji: "🧠🪫",
            headline: "BRAINCELL REPOSSESSION",
            roast: "Mom said it's my turn with the 1 shared braincell. Hand it over RN.",
            theme: "cyber",
            soundType: "modem"
        ),
        BroMovePreset(
            id: "broke",
            buttonLabel: "🚨 BROKE",
            emoji: "🚨💳",
            headline: "BROKE BOY RADAR",
            roast: "Card just declined on a free water cup. Generational poverty alert.",
            theme: "siren",
            soundType: "alarm"
        ),
        BroMovePreset(
            id: "gorilla",
            buttonLabel: "🦍 MONKE",
            emoji: "🦍🍌",
            headline: "SILVERBACK PROTOCOL",
            roast: "Rejecting taxes and human society. Meet me in the woods beating chests.",
            theme: "fire",
            soundType: "boom"
        ),
        BroMovePreset(
            id: "clown",
            buttonLabel: "🤡 BOZO",
            emoji: "🤡🎪",
            headline: "CIRCUS HQ DISPATCH",
            roast: "Honk honk! Your promotion to Chief Executive Bozo was approved unanimously.",
            theme: "magenta",
            soundType: "honk"
        ),
        BroMovePreset(
            id: "hopon",
            buttonLabel: "🎮 HOP ON",
            emoji: "🎮⚡",
            headline: "HOP ON RIGHT NOW",
            roast: "Stop pretending to be productive and get in the lobby immediately.",
            theme: "cyber",
            soundType: "alarm"
        ),
        BroMovePreset(
            id: "food",
            buttonLabel: "🍕 FEED ME",
            emoji: "🍕🦖",
            headline: "STARVING VICTORIAN CHILD",
            roast: "Stomach making humpback whale noises. Tryna demolish 4,000 calories?",
            theme: "gold",
            soundType: "dap"
        ),
        BroMovePreset(
            id: "caught4k",
            buttonLabel: "📸 4K",
            emoji: "📸🤨",
            headline: "CAUGHT IN 8K IMAX",
            roast: "Screenshotted and uploaded straight to the Federal Hall of Shame.",
            theme: "siren",
            soundType: "boom"
        ),
        BroMovePreset(
            id: "roulette",
            buttonLabel: "🎰 RNG",
            emoji: "🎰🤪",
            headline: "BRAINROT ROULETTE",
            roast: "Spinning the wheel of unhinged delusion...",
            theme: "fire",
            soundType: "honk"
        )
    ]

    static func buildPayload(moveId: String, sender: String, streak: Int) -> BroPayload {
        let cleanSender = sender.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty ? "iPhone Bro" : sender
        if moveId == "roulette", let pick = roulettePool.randomElement() {
            return BroPayload(
                v: 1,
                cid: UUID().uuidString,
                sender: cleanSender,
                platform: "ios",
                moveId: "roulette",
                emoji: pick.emoji,
                headline: pick.headline,
                roast: pick.roast,
                theme: pick.theme,
                streak: streak,
                ts: Int64(Date().timeIntervalSince1970)
            )
        }

        let preset = all.first(where: { $0.id == moveId }) ?? all[0]
        return BroPayload(
            v: 1,
            cid: UUID().uuidString,
            sender: cleanSender,
            platform: "ios",
            moveId: preset.id,
            emoji: preset.emoji,
            headline: preset.headline,
            roast: preset.roast,
            theme: preset.theme,
            streak: streak,
            ts: Int64(Date().timeIntervalSince1970)
        )
    }
}

struct BroPayload: Codable, Identifiable, Equatable {
    let v: Int
    let cid: String
    let sender: String
    let platform: String
    let moveId: String
    let emoji: String
    let headline: String
    let roast: String
    let theme: String
    let streak: Int
    let ts: Int64

    var id: String { cid }

    static var placeholder: BroPayload {
        BroPayload(
            v: 1,
            cid: "init-0",
            sender: "SYSTEM",
            platform: "both",
            moveId: "dap",
            emoji: "🫱💥🫲",
            headline: "BROBEAM ARMED",
            roast: "Smash any button below to hijack your homeboy's Home Screen widget!",
            theme: "gold",
            streak: 1,
            ts: Int64(Date().timeIntervalSince1970)
        )
    }

    var relativeTimeText: String {
        let delta = max(0, Int(Int64(Date().timeIntervalSince1970) - ts))
        if delta < 10 { return "JUST NOW" }
        if delta < 60 { return "\(delta)s AGO" }
        if delta < 3600 { return "\(delta / 60)m AGO" }
        if delta < 86400 { return "\(delta / 3600)h AGO" }
        return "\(delta / 86400)d AGO"
    }
}

struct BroThemePalette {
    let bgStart: Color
    let bgEnd: Color
    let accent: Color

    static func forTheme(_ theme: String) -> BroThemePalette {
        switch theme {
        case "toxic":
            return BroThemePalette(
                bgStart: Color(red: 0.08, green: 0.24, blue: 0.06),
                bgEnd: Color(red: 0.04, green: 0.10, blue: 0.04),
                accent: Color(red: 0.48, green: 1.0, blue: 0.15)
            )
        case "gold":
            return BroThemePalette(
                bgStart: Color(red: 0.28, green: 0.17, blue: 0.03),
                bgEnd: Color(red: 0.10, green: 0.07, blue: 0.02),
                accent: Color(red: 1.0, green: 0.78, blue: 0.12)
            )
        case "magenta":
            return BroThemePalette(
                bgStart: Color(red: 0.29, green: 0.05, blue: 0.26),
                bgEnd: Color(red: 0.10, green: 0.03, blue: 0.12),
                accent: Color(red: 1.0, green: 0.28, blue: 0.82)
            )
        case "siren":
            return BroThemePalette(
                bgStart: Color(red: 0.32, green: 0.04, blue: 0.06),
                bgEnd: Color(red: 0.11, green: 0.03, blue: 0.08),
                accent: Color(red: 1.0, green: 0.25, blue: 0.28)
            )
        case "cyber":
            return BroThemePalette(
                bgStart: Color(red: 0.04, green: 0.18, blue: 0.30),
                bgEnd: Color(red: 0.03, green: 0.07, blue: 0.14),
                accent: Color(red: 0.15, green: 0.88, blue: 1.0)
            )
        default: // "fire"
            return BroThemePalette(
                bgStart: Color(red: 0.30, green: 0.11, blue: 0.03),
                bgEnd: Color(red: 0.10, green: 0.04, blue: 0.02),
                accent: Color(red: 1.0, green: 0.48, blue: 0.10)
            )
        }
    }
}

private struct NtfyEnvelope: Decodable {
    let id: String?
    let time: Int64?
    let event: String?
    let message: String?
}

enum BroNetwork {
    private static let session: URLSession = {
        let cfg = URLSessionConfiguration.ephemeral
        cfg.timeoutIntervalForRequest = 6.0
        cfg.timeoutIntervalForResource = 8.0
        cfg.requestCachePolicy = .reloadIgnoringLocalCacheData
        return URLSession(configuration: cfg)
    }()

    static func sendMove(roomCode: String, payload: BroPayload) async -> Bool {
        let topic = BroConfig.topicName(for: roomCode)
        guard let url = URL(string: "https://ntfy.sh/\(topic)"),
              let jsonData = try? JSONEncoder().encode(payload) else {
            return false
        }

        var req = URLRequest(url: url)
        req.httpMethod = "POST"
        req.setValue("text/plain; charset=utf-8", forHTTPHeaderField: "Content-Type")
        // Keep HTTP headers strictly ASCII so URLSession / proxies never reject UTF-8 bytes
        let safeSender = payload.sender.filter { $0.isASCII }
        let safeHeadline = payload.headline.filter { $0.isASCII }
        req.setValue("BroBeam: \(safeSender.isEmpty ? "Bro" : safeSender) -> \(safeHeadline)", forHTTPHeaderField: "Title")
        req.setValue("high", forHTTPHeaderField: "Priority")
        req.httpBody = jsonData

        do {
            let (_, resp) = try await session.data(for: req)
            let code = (resp as? HTTPURLResponse)?.statusCode ?? 0
            return (200...299).contains(code)
        } catch {
            return false
        }
    }

    static func fetchRecent(roomCode: String, since: String = "24h") async -> [BroPayload] {
        let topic = BroConfig.topicName(for: roomCode)
        guard let url = URL(string: "https://ntfy.sh/\(topic)/json?poll=1&since=\(since)") else {
            return []
        }

        do {
            let (data, resp) = try await session.data(from: url)
            guard let http = resp as? HTTPURLResponse, (200...299).contains(http.statusCode),
                  let text = String(data: data, encoding: .utf8) else {
                return []
            }

            let decoder = JSONDecoder()
            var seen = Set<String>()
            var items: [BroPayload] = []

            for line in text.split(whereSeparator: \.isNewline) {
                guard let lineData = String(line).data(using: .utf8),
                      let env = try? decoder.decode(NtfyEnvelope.self, from: lineData),
                      env.event == "message",
                      let msg = env.message,
                      let msgData = msg.data(using: .utf8),
                      let payload = try? decoder.decode(BroPayload.self, from: msgData) else {
                    continue
                }
                if !seen.contains(payload.cid) {
                    seen.insert(payload.cid)
                    items.append(payload)
                }
            }
            return items.sorted(by: { $0.ts < $1.ts })
        } catch {
            return []
        }
    }
}

enum BroLocalStore {
    private static let roomKey = "brobeam.roomCode"
    private static let senderKey = "brobeam.senderName"
    private static let latestKey = "brobeam.latestPayload"
    private static let streakKey = "brobeam.streak"

    static var roomCode: String {
        get { UserDefaults.standard.string(forKey: roomKey) ?? BroConfig.defaultRoomCode }
        set { UserDefaults.standard.set(newValue.uppercased(), forKey: roomKey) }
    }

    static var senderName: String {
        get { UserDefaults.standard.string(forKey: senderKey) ?? "iPhone Homeboy" }
        set { UserDefaults.standard.set(newValue, forKey: senderKey) }
    }

    static var streak: Int {
        get { max(1, UserDefaults.standard.integer(forKey: streakKey)) }
        set { UserDefaults.standard.set(newValue, forKey: streakKey) }
    }

    static var latestPayload: BroPayload {
        get {
            if let data = UserDefaults.standard.data(forKey: latestKey),
               let decoded = try? JSONDecoder().decode(BroPayload.self, from: data) {
                return decoded
            }
            return .placeholder
        }
        set {
            if let data = try? JSONEncoder().encode(newValue) {
                UserDefaults.standard.set(data, forKey: latestKey)
            }
            if newValue.streak > 0 {
                streak = newValue.streak
            }
        }
    }
}

import AppIntents
import SwiftUI
import WidgetKit

// MARK: - Configurable Widget Intent (Zero App-Group Required — Sideloadly Free Apple ID Safe!)
struct BroWidgetConfigIntent: WidgetConfigurationIntent {
    static var title: LocalizedStringResource = "BroBeam Squad Link"
    static var description = IntentDescription("Links your widget directly to your homeboy's phone.")

    @Parameter(title: "Squad Room Code", default: "DAWG7749")
    var roomCode: String

    @Parameter(title: "Your Nickname", default: "iPhone Bro")
    var senderName: String

    init() {}

    init(roomCode: String, senderName: String) {
        self.roomCode = roomCode
        self.senderName = senderName
    }
}

// MARK: - Interactive Home Screen Button Intent (Fires Attack Without Opening App!)
struct FireBroMoveIntent: AppIntent {
    static var title: LocalizedStringResource = "Send Bro Reaction"

    @Parameter(title: "Move ID")
    var moveId: String

    @Parameter(title: "Room Code")
    var roomCode: String

    @Parameter(title: "Sender Name")
    var senderName: String

    init() {}

    init(moveId: String, roomCode: String, senderName: String) {
        self.moveId = moveId
        self.roomCode = roomCode
        self.senderName = senderName
    }

    func perform() async throws -> some IntentResult {
        let nextStreak = BroLocalStore.streak + 1
        let payload = BroMovePreset.buildPayload(
            moveId: moveId,
            sender: senderName,
            streak: nextStreak
        )
        BroLocalStore.latestPayload = payload
        _ = await BroNetwork.sendMove(roomCode: roomCode, payload: payload)
        WidgetCenter.shared.reloadAllTimelines()
        return .result()
    }
}

struct RefreshBroWidgetIntent: AppIntent {
    static var title: LocalizedStringResource = "Sync Bro Widget"

    @Parameter(title: "Room Code")
    var roomCode: String

    init() {}

    init(roomCode: String) {
        self.roomCode = roomCode
    }

    func perform() async throws -> some IntentResult {
        let items = await BroNetwork.fetchRecent(roomCode: roomCode, since: "24h")
        if let newest = items.last {
            BroLocalStore.latestPayload = newest
        }
        WidgetCenter.shared.reloadAllTimelines()
        return .result()
    }
}

// MARK: - Timeline Provider
struct BroWidgetEntry: TimelineEntry {
    let date: Date
    let payload: BroPayload
    let roomCode: String
    let senderName: String
}

struct BroTimelineProvider: AppIntentTimelineProvider {
    func placeholder(in context: Context) -> BroWidgetEntry {
        BroWidgetEntry(
            date: Date(),
            payload: .placeholder,
            roomCode: BroConfig.defaultRoomCode,
            senderName: "iPhone Bro"
        )
    }

    func snapshot(for configuration: BroWidgetConfigIntent, in context: Context) async -> BroWidgetEntry {
        let items = await BroNetwork.fetchRecent(roomCode: configuration.roomCode, since: "24h")
        let latest = items.last ?? BroLocalStore.latestPayload
        return BroWidgetEntry(
            date: Date(),
            payload: latest,
            roomCode: configuration.roomCode,
            senderName: configuration.senderName
        )
    }

    func timeline(for configuration: BroWidgetConfigIntent, in context: Context) async -> Timeline<BroWidgetEntry> {
        let items = await BroNetwork.fetchRecent(roomCode: configuration.roomCode, since: "24h")
        let latest: BroPayload
        if let newest = items.last {
            BroLocalStore.latestPayload = newest
            latest = newest
        } else {
            latest = BroLocalStore.latestPayload
        }

        let entry = BroWidgetEntry(
            date: Date(),
            payload: latest,
            roomCode: configuration.roomCode,
            senderName: configuration.senderName
        )

        let nextSync = Calendar.current.date(byAdding: .minute, value: 5, to: Date()) ?? Date().addingTimeInterval(300)
        return Timeline(entries: [entry], policy: .after(nextSync))
    }
}

// MARK: - Interactive Widget UI
struct BroBeamWidgetView: View {
    let entry: BroWidgetEntry
    @Environment(\.widgetFamily) private var family

    var body: some View {
        let p = entry.payload
        let palette = BroThemePalette.forTheme(p.theme)

        VStack(alignment: .leading, spacing: family == .systemLarge ? 12 : 7) {
            // Top Status Row + 1-Tap Sync Button
            HStack(spacing: 6) {
                Text("\(p.platform == "android" ? "🤖" : "🍎") \(p.sender.uppercased())")
                    .font(.system(size: 10, weight: .black, design: .rounded))
                    .foregroundColor(palette.accent)
                    .lineLimit(1)

                Text("🔥x\(p.streak)")
                    .font(.system(size: 10, weight: .heavy, design: .monospaced))
                    .foregroundColor(.yellow)

                Spacer()

                Button(intent: RefreshBroWidgetIntent(roomCode: entry.roomCode)) {
                    Image(systemName: "arrow.clockwise.circle.fill")
                        .font(.system(size: 15, weight: .bold))
                        .foregroundColor(.white.opacity(0.75))
                }
                .buttonStyle(.plain)
            }

            // Main Reaction Display
            HStack(alignment: .center, spacing: 10) {
                Text(p.emoji)
                    .font(.system(size: family == .systemLarge ? 48 : 34))

                VStack(alignment: .leading, spacing: 2) {
                    Text(p.headline)
                        .font(.system(size: family == .systemLarge ? 18 : 14, weight: .black, design: .rounded))
                        .foregroundColor(palette.accent)
                        .lineLimit(1)

                    Text(p.roast)
                        .font(.system(size: family == .systemLarge ? 13 : 11, weight: .semibold))
                        .foregroundColor(.white.opacity(0.92))
                        .lineLimit(family == .systemLarge ? 4 : 2)
                }
            }

            if family == .systemLarge {
                Spacer(minLength: 4)
            }

            // 4 Interactive 1-Tap Home Screen Attack Buttons!
            HStack(spacing: 6) {
                widgetActionBtn(moveId: "fart", label: "💨 FART", accent: Color(red: 0.45, green: 1.0, blue: 0.2))
                widgetActionBtn(moveId: "dap", label: "🤝 DAP", accent: .yellow)
                widgetActionBtn(moveId: "oil", label: "🧴 OIL", accent: .pink)
                widgetActionBtn(moveId: "roulette", label: "🎰 RNG", accent: .orange)
            }
        }
        .containerBackground(for: .widget) {
            LinearGradient(
                colors: [palette.bgStart, palette.bgEnd],
                startPoint: .topLeading,
                endPoint: .bottomTrailing
            )
        }
    }

    private func widgetActionBtn(moveId: String, label: String, accent: Color) -> some View {
        Button(
            intent: FireBroMoveIntent(
                moveId: moveId,
                roomCode: entry.roomCode,
                senderName: entry.senderName
            )
        ) {
            Text(label)
                .font(.system(size: 10, weight: .black, design: .rounded))
                .foregroundColor(.white)
                .frame(maxWidth: .infinity)
                .padding(.vertical, 6)
                .background(
                    RoundedRectangle(cornerRadius: 9, style: .continuous)
                        .fill(Color.black.opacity(0.42))
                        .overlay(
                            RoundedRectangle(cornerRadius: 9, style: .continuous)
                                .stroke(accent.opacity(0.65), lineWidth: 1)
                        )
                )
        }
        .buttonStyle(.plain)
    }
}

@main
struct BroBeamWidgetBundle: WidgetBundle {
    var body: some Widget {
        BroBeamHomeWidget()
    }
}

struct BroBeamHomeWidget: Widget {
    let kind: String = "BroBeamWidget"

    var body: some WidgetConfiguration {
        AppIntentConfiguration(
            kind: kind,
            intent: BroWidgetConfigIntent.self,
            provider: BroTimelineProvider()
        ) { entry in
            BroBeamWidgetView(entry: entry)
        }
        .configurationDisplayName("BroBeam Live Chaos")
        .description("Smash buttons to hijack your homeboy's widget & see his live attacks.")
        .supportedFamilies([.systemMedium, .systemLarge])
    }
}

import SwiftUI
import WidgetKit

@main
struct BroBeamApp: App {
    @StateObject private var viewModel = BroAppViewModel()
    @Environment(\.scenePhase) private var scenePhase

    var body: some Scene {
        WindowGroup {
            BroCommandCenterView(viewModel: viewModel)
                .preferredColorScheme(.dark)
                .onChange(of: scenePhase) { _, newPhase in
                    if newPhase == .active {
                        viewModel.startLiveSync()
                    } else if newPhase == .background {
                        viewModel.stopLiveSync()
                    }
                }
        }
    }
}

@MainActor
final class BroAppViewModel: ObservableObject {
    @Published var roomCode: String {
        didSet {
            BroLocalStore.roomCode = roomCode
        }
    }
    @Published var senderName: String {
        didSet {
            BroLocalStore.senderName = senderName
        }
    }
    @Published var latest: BroPayload
    @Published var feed: [BroPayload] = []
    @Published var soundEnabled: Bool = true {
        didSet {
            BroSoundEngine.shared.soundEnabled = soundEnabled
        }
    }
    @Published var customEmoji: String = "🦍🔥"
    @Published var customHeadline: String = ""
    @Published var customRoast: String = ""
    @Published var isSending: Bool = false
    @Published var flashOverlay: Bool = false
    @Published var statusBanner: String?

    private var pollTask: Task<Void, Never>?
    private var lastAlertedCid: String?

    init() {
        self.roomCode = BroLocalStore.roomCode
        self.senderName = BroLocalStore.senderName
        let cached = BroLocalStore.latestPayload
        self.latest = cached
        self.lastAlertedCid = cached.cid
        startLiveSync()
    }

    func startLiveSync() {
        pollTask?.cancel()
        pollTask = Task { [weak self] in
            while !Task.isCancelled {
                await self?.refreshFeed(playAlertOnNew: true)
                try? await Task.sleep(nanoseconds: 2_500_000_000)
            }
        }
    }

    func stopLiveSync() {
        pollTask?.cancel()
        pollTask = nil
    }

    func refreshFeed(playAlertOnNew: Bool) async {
        let items = await BroNetwork.fetchRecent(roomCode: roomCode, since: "24h")
        guard !items.isEmpty, let newest = items.last else { return }

        let isBrandNew = (newest.cid != lastAlertedCid)
        lastAlertedCid = newest.cid
        latest = newest
        BroLocalStore.latestPayload = newest
        feed = Array(items.reversed().prefix(30))

        if isBrandNew {
            WidgetCenter.shared.reloadAllTimelines()
            if playAlertOnNew {
                triggerReactionFlash(moveId: newest.moveId)
            }
        }
    }

    func firePreset(_ preset: BroMovePreset) {
        Task {
            isSending = true
            let nextStreak = max(1, latest.streak + 1)
            let payload = BroMovePreset.buildPayload(
                moveId: preset.id,
                sender: senderName,
                streak: nextStreak
            )
            await transmit(payload)
            isSending = false
        }
    }

    func fireCustomCannon() {
        let head = customHeadline.trimmingCharacters(in: .whitespacesAndNewlines)
        let body = customRoast.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !head.isEmpty || !body.isEmpty else { return }

        Task {
            isSending = true
            let nextStreak = max(1, latest.streak + 1)
            let payload = BroPayload(
                v: 1,
                cid: UUID().uuidString,
                sender: senderName.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty ? "iPhone Bro" : senderName,
                platform: "ios",
                moveId: "cooked",
                emoji: customEmoji.isEmpty ? "☢️🗣️" : String(customEmoji.prefix(4)),
                headline: (head.isEmpty ? "EMERGENCY TRANSMISSION" : head).uppercased(),
                roast: body.isEmpty ? "Direct brainrot beam straight from bro's phone." : body,
                theme: "magenta",
                streak: nextStreak,
                ts: Int64(Date().timeIntervalSince1970)
            )
            await transmit(payload)
            customHeadline = ""
            customRoast = ""
            isSending = false
        }
    }

    private func transmit(_ payload: BroPayload) async {
        lastAlertedCid = payload.cid
        latest = payload
        BroLocalStore.latestPayload = payload
        feed.insert(payload, at: 0)
        triggerReactionFlash(moveId: payload.moveId)
        WidgetCenter.shared.reloadAllTimelines()

        let ok = await BroNetwork.sendMove(roomCode: roomCode, payload: payload)
        showBanner(ok ? "🚀 Beamed to Homeboy's Widget!" : "⚠️ Offline — check Wi-Fi/Cell")
    }

    private func triggerReactionFlash(moveId: String) {
        BroSoundEngine.shared.triggerHapticAndSound(for: moveId)
        withAnimation(.easeOut(duration: 0.12)) {
            flashOverlay = true
        }
        Task {
            try? await Task.sleep(nanoseconds: 180_000_000)
            withAnimation(.easeIn(duration: 0.22)) {
                flashOverlay = false
            }
        }
    }

    private func showBanner(_ text: String) {
        withAnimation { statusBanner = text }
        Task {
            try? await Task.sleep(nanoseconds: 2_200_000_000)
            if statusBanner == text {
                withAnimation { statusBanner = nil }
            }
        }
    }
}

struct BroCommandCenterView: View {
    @ObservedObject var viewModel: BroAppViewModel
    @State private var showRoomSheet = false

    private let gridCols = [
        GridItem(.flexible(), spacing: 10),
        GridItem(.flexible(), spacing: 10),
        GridItem(.flexible(), spacing: 10)
    ]

    var body: some View {
        let palette = BroThemePalette.forTheme(viewModel.latest.theme)

        ZStack {
            Color(red: 0.05, green: 0.05, blue: 0.07).ignoresSafeArea()

            ScrollView {
                VStack(spacing: 16) {
                    // Top Header Bar
                    HStack {
                        VStack(alignment: .leading, spacing: 2) {
                            Text("BROBEAM 9000")
                                .font(.system(size: 22, weight: .black, design: .rounded))
                                .foregroundColor(.white)
                            HStack(spacing: 6) {
                                Circle().fill(Color.green).frame(width: 8, height: 8)
                                Text("SQUAD CODE: \(viewModel.roomCode)")
                                    .font(.system(size: 11, weight: .heavy, design: .monospaced))
                                    .foregroundColor(.green)
                            }
                        }

                        Spacer()

                        Button {
                            viewModel.soundEnabled.toggle()
                        } label: {
                            Image(systemName: viewModel.soundEnabled ? "speaker.wave.3.fill" : "speaker.slash.fill")
                                .font(.system(size: 16, weight: .bold))
                                .foregroundColor(viewModel.soundEnabled ? .yellow : .gray)
                                .padding(10)
                                .background(Circle().fill(Color.white.opacity(0.09)))
                        }

                        Button {
                            showRoomSheet = true
                        } label: {
                            HStack(spacing: 4) {
                                Image(systemName: "gearshape.fill")
                                Text("Setup")
                            }
                            .font(.system(size: 12, weight: .bold))
                            .foregroundColor(.black)
                            .padding(.horizontal, 12)
                            .padding(.vertical, 8)
                            .background(Capsule().fill(Color.yellow))
                        }
                    }
                    .padding(.horizontal, 16)
                    .padding(.top, 8)

                    // LIVE WIDGET STAGE PREVIEW (Mirrors what's on both Home Screens!)
                    VStack(alignment: .leading, spacing: 10) {
                        HStack {
                            Text("\(viewModel.latest.platform == "android" ? "🤖" : "🍎") \(viewModel.latest.sender.uppercased())")
                                .font(.system(size: 11, weight: .black))
                                .padding(.horizontal, 8)
                                .padding(.vertical, 4)
                                .background(Capsule().fill(Color.black.opacity(0.45)))
                                .foregroundColor(palette.accent)

                            Spacer()

                            Text("🔥 x\(viewModel.latest.streak) STREAK • \(viewModel.latest.relativeTimeText)")
                                .font(.system(size: 10, weight: .heavy, design: .monospaced))
                                .foregroundColor(.white.opacity(0.75))
                        }

                        HStack(alignment: .center, spacing: 14) {
                            Text(viewModel.latest.emoji)
                                .font(.system(size: 52))

                            VStack(alignment: .leading, spacing: 4) {
                                Text(viewModel.latest.headline)
                                    .font(.system(size: 20, weight: .black, design: .rounded))
                                    .foregroundColor(palette.accent)
                                    .lineLimit(2)

                                Text(viewModel.latest.roast)
                                    .font(.system(size: 13, weight: .semibold))
                                    .foregroundColor(.white.opacity(0.92))
                                    .fixedSize(horizontal: false, vertical: true)
                            }
                        }

                        HStack {
                            Text("TAP CARD TO REPLAY MEME AUDIO 🔊")
                                .font(.system(size: 10, weight: .bold))
                                .foregroundColor(.white.opacity(0.45))
                            Spacer()
                        }
                    }
                    .padding(16)
                    .background(
                        RoundedRectangle(cornerRadius: 22, style: .continuous)
                            .fill(
                                LinearGradient(
                                    colors: [palette.bgStart, palette.bgEnd],
                                    startPoint: .topLeading,
                                    endPoint: .bottomTrailing
                                )
                            )
                            .overlay(
                                RoundedRectangle(cornerRadius: 22, style: .continuous)
                                    .stroke(palette.accent.opacity(0.8), lineWidth: 2)
                            )
                    )
                    .onTapGesture {
                        BroSoundEngine.shared.triggerHapticAndSound(for: viewModel.latest.moveId)
                    }
                    .padding(.horizontal, 16)

                    // 12-BUTTON CHAOS SOUND & WIDGET ATTACK DECK
                    VStack(alignment: .leading, spacing: 10) {
                        Text("⚡ 1-TAP WIDGET HIJACK DECK")
                            .font(.system(size: 12, weight: .black))
                            .tracking(1.0)
                            .foregroundColor(.white.opacity(0.6))
                            .padding(.horizontal, 18)

                        LazyVGrid(columns: gridCols, spacing: 10) {
                            ForEach(BroMovePreset.all) { move in
                                let mPal = BroThemePalette.forTheme(move.theme)
                                Button {
                                    viewModel.firePreset(move)
                                } label: {
                                    VStack(spacing: 6) {
                                        Text(move.emoji)
                                            .font(.system(size: 28))
                                        Text(move.buttonLabel.replacingOccurrences(of: "^[^ ]+ ", with: "", options: .regularExpression))
                                            .font(.system(size: 11, weight: .black, design: .rounded))
                                            .foregroundColor(.white)
                                            .lineLimit(1)
                                    }
                                    .frame(maxWidth: .infinity)
                                    .padding(.vertical, 13)
                                    .background(
                                        RoundedRectangle(cornerRadius: 16, style: .continuous)
                                            .fill(mPal.bgStart)
                                            .overlay(
                                                RoundedRectangle(cornerRadius: 16, style: .continuous)
                                                    .stroke(mPal.accent.opacity(0.55), lineWidth: 1.3)
                                            )
                                    )
                                }
                            }
                        }
                        .padding(.horizontal, 16)
                    }

                    // CUSTOM UNHINGED MESSAGE CANNON
                    VStack(alignment: .leading, spacing: 10) {
                        Text("🗣️ CUSTOM MESSAGE CANNON (BEAMS TO WIDGET)")
                            .font(.system(size: 12, weight: .black))
                            .foregroundColor(.pink)

                        HStack(spacing: 8) {
                            TextField("Emoji", text: $viewModel.customEmoji)
                                .frame(width: 58)
                                .multilineTextAlignment(.center)
                                .padding(10)
                                .background(RoundedRectangle(cornerRadius: 12).fill(Color.white.opacity(0.08)))
                                .foregroundColor(.white)

                            TextField("BIG HEADLINE (e.g. LOOK OUTSIDE)", text: $viewModel.customHeadline)
                                .padding(10)
                                .background(RoundedRectangle(cornerRadius: 12).fill(Color.white.opacity(0.08)))
                                .foregroundColor(.white)
                        }

                        TextField("Unhinged roast / message for bro's home screen...", text: $viewModel.customRoast)
                            .padding(10)
                            .background(RoundedRectangle(cornerRadius: 12).fill(Color.white.opacity(0.08)))
                            .foregroundColor(.white)

                        Button {
                            viewModel.fireCustomCannon()
                        } label: {
                            Text("☢️ BLAST CUSTOM MESSAGE TO BRO'S WIDGET")
                                .font(.system(size: 13, weight: .black, design: .rounded))
                                .foregroundColor(.black)
                                .frame(maxWidth: .infinity)
                                .padding(.vertical, 12)
                                .background(
                                    RoundedRectangle(cornerRadius: 14, style: .continuous)
                                        .fill(LinearGradient(colors: [.pink, .orange, .yellow], startPoint: .leading, endPoint: .trailing))
                                )
                        }
                    }
                    .padding(15)
                    .background(
                        RoundedRectangle(cornerRadius: 20, style: .continuous)
                            .fill(Color(red: 0.11, green: 0.09, blue: 0.15))
                            .overlay(RoundedRectangle(cornerRadius: 20).stroke(Color.pink.opacity(0.35), lineWidth: 1))
                    )
                    .padding(.horizontal, 16)

                    // WALL OF SHAME HISTORY FEED
                    VStack(alignment: .leading, spacing: 10) {
                        Text("📜 WALL OF SHAME (LIVE LOG)")
                            .font(.system(size: 12, weight: .black))
                            .foregroundColor(.white.opacity(0.6))

                        if viewModel.feed.isEmpty {
                            Text("No war crimes recorded yet. Hit a button above!")
                                .font(.caption)
                                .foregroundColor(.gray)
                        } else {
                            ForEach(viewModel.feed.prefix(12)) { item in
                                HStack(spacing: 10) {
                                    Text(item.emoji)
                                        .font(.system(size: 24))
                                    VStack(alignment: .leading, spacing: 2) {
                                        Text("\(item.sender): \(item.headline)")
                                            .font(.system(size: 12, weight: .bold))
                                            .foregroundColor(.white)
                                        Text(item.roast)
                                            .font(.system(size: 11))
                                            .foregroundColor(.white.opacity(0.65))
                                            .lineLimit(2)
                                    }
                                    Spacer()
                                    Text(item.relativeTimeText)
                                        .font(.system(size: 9, weight: .bold, design: .monospaced))
                                        .foregroundColor(.gray)
                                }
                                .padding(10)
                                .background(RoundedRectangle(cornerRadius: 12).fill(Color.white.opacity(0.05)))
                            }
                        }
                    }
                    .padding(.horizontal, 16)
                    .padding(.bottom, 30)
                }
            }

            if viewModel.flashOverlay {
                palette.accent.opacity(0.22).ignoresSafeArea().allowsHitTesting(false)
            }

            if let banner = viewModel.statusBanner {
                VStack {
                    Text(banner)
                        .font(.system(size: 13, weight: .heavy))
                        .foregroundColor(.black)
                        .padding(.horizontal, 16)
                        .padding(.vertical, 9)
                        .background(Capsule().fill(Color.yellow))
                        .padding(.top, 8)
                    Spacer()
                }
            }
        }
        .sheet(isPresented: $showRoomSheet) {
            NavigationStack {
                Form {
                    Section("Your Callsign") {
                        TextField("Nickname (e.g. iPhone Homeboy)", text: $viewModel.senderName)
                    }
                    Section("Shared Squad Room Code") {
                        TextField("Room Code", text: $viewModel.roomCode)
                            .textInputAutocapitalization(.characters)
                            .autocorrectionDisabled(true)
                        Text("Both phones use code DAWG7749 by default so you're already linked! If you change this code, long-press the iPhone Home Screen widget → Edit Widget to match.")
                            .font(.caption)
                            .foregroundColor(.secondary)
                    }
                    Section("How to Add the Interactive iPhone Widget") {
                        Text("1. Go to your iPhone Home Screen and long-press empty space until icons jiggle.\n2. Tap '+' (Edit → Add Widget) in the top-left.\n3. Search 'BroBeam' and add the Medium or Large widget!\n4. Smash 💨 FART, 🤝 DAP, 🧴 OIL, or 🎰 RNG right from your Home Screen!")
                            .font(.caption)
                    }
                }
                .navigationTitle("Squad Setup")
                .toolbar {
                    ToolbarItem(placement: .navigationBarTrailing) {
                        Button("Done") {
                            showRoomSheet = false
                            Task { await viewModel.refreshFeed(playAlertOnNew: false) }
                        }
                    }
                }
            }
            .preferredColorScheme(.dark)
        }
    }
}

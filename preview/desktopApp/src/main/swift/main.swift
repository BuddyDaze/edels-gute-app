import AppKit
import CoreGraphics
import AVKit
import Foundation
import WebKit

private struct Request: Decodable {
    let mode: String
    let url: URL?
    let title: String?
    let sender: String?
    let script: String?
    let autoplay: String?
    let frame: [Double]?
    let parent: Int32?
    /// Corner radius of the embedded area in points (FigCraft: 6 for the picture, 8 for the chat page).
    let radius: Double?
    /// Screen rectangle of the page's send button (like `frame`), where a native player shows the AirPlay button.
    let picker: [Double]?
}

/// Esc leaves fullscreen first and only then closes the player window.
private final class PlayerWindow: NSWindow {
    var onEscape: (() -> Void)?
    override var canBecomeKey: Bool { true }
    override func cancelOperation(_ sender: Any?) { onEscape?() }
}

@MainActor
private final class Host: NSObject, NSWindowDelegate {
    private let window: PlayerWindow
    private let request: Request
    private let rules: URL?
    private var browser: AppleWeb?
    private var player: AVPlayer?
    private var observers: [NSKeyValueObservation] = []
    private var watchdog: Task<Void, Never>?
    private var overlay: NSView?
    private var content = NSView()
    private var tracker: Timer?
    private var delta: [CGFloat]?
    private var tapTask: Task<Void, Never>?
    /// The system AirPlay button over the page's send button: a child window, so it moves with the picture's window.
    private var picker: NSWindow?
    private var routePicker: AVRoutePickerView?
    private var pickerFrame: [Double]?

    init(request: Request) {
        self.request = request
        pickerFrame = request.picker
        let candidate = Bundle.main.executableURL?.deletingLastPathComponent().appendingPathComponent("content-rules.json")
        rules = candidate.flatMap { FileManager.default.fileExists(atPath: $0.path) ? $0 : nil }
        let embedded = request.frame?.count == 4
        window = PlayerWindow(
            contentRect: NSRect(x: 0, y: 0, width: 1120, height: 630),
            styleMask: embedded ? [.borderless] : [.titled, .closable, .resizable, .miniaturizable],
            backing: .buffered,
            defer: false
        )
        super.init()
        window.delegate = self
        window.backgroundColor = .black
        window.title = request.title ?? request.sender ?? "Edels Gute App"
        if embedded, let frame = request.frame {
            // Cover the app's content area so the player looks embedded in it.
            if (request.radius ?? 0) > 0 {
                window.isOpaque = false
                window.backgroundColor = .clear
            }
            window.hasShadow = false
            place(frame)
        } else {
            window.minSize = NSSize(width: 640, height: 360)
            window.collectionBehavior = [.fullScreenPrimary]
            window.setFrameAutosaveName("EdelsPlayerWindow")
            if !window.setFrameUsingName("EdelsPlayerWindow") { window.center() }
        }
        window.onEscape = { [weak self] in self?.escape() }
        // The web and video views take Esc themselves; the monitor makes sure it always ends the player.
        NSEvent.addLocalMonitorForEvents(matching: .keyDown) { [weak self] event in
            if event.keyCode == 53, event.window === self?.window { self?.escape(); return nil }
            return event
        }
        window.contentView = content
        installMenu()
    }

    /// `frame` is x, y, width, height in screen points with the origin at the top left.
    func place(_ frame: [Double]) {
        guard frame.count == 4, let screen = NSScreen.screens.first else { return }
        // The area keeps its offset to the app window while that moves; a new frame (the layout changed) resets it.
        if let parent = parentWindow() {
            delta = [CGFloat(frame[0]) - parent.rect.minX, CGFloat(frame[1]) - parent.rect.minY,
                     CGFloat(frame[2]) - parent.rect.width, CGFloat(frame[3]) - parent.rect.height]
        }
        window.setFrame(
            NSRect(x: frame[0], y: screen.frame.height - frame[1] - frame[3], width: frame[2], height: frame[3]),
            display: true
        )
    }

    /// Puts the system AirPlay button over the page's send button, which the app draws as an empty plate; an empty
    /// `frame` takes it away. Only a native stream gets one: AirPlay sends the player's HLS address, and only the
    /// player's own process can route it. The stations' web players publish no stream address.
    func placePicker(_ frame: [Double]) {
        pickerFrame = frame
        guard request.mode == "native", frame.count == 4, let screen = NSScreen.screens.first else {
            if let picker {
                window.removeChildWindow(picker)
                picker.orderOut(nil)
            }
            return
        }
        let panel = picker ?? makePicker()
        panel.setFrame(
            NSRect(x: frame[0], y: screen.frame.height - frame[1] - frame[3], width: frame[2], height: frame[3]),
            display: true
        )
        if panel.parent == nil { window.addChildWindow(panel, ordered: .above) }
    }

    private func makePicker() -> NSWindow {
        let panel = NSWindow(contentRect: .zero, styleMask: [.borderless], backing: .buffered, defer: false)
        panel.isOpaque = false
        panel.backgroundColor = .clear
        panel.hasShadow = false
        panel.isReleasedWhenClosed = false
        let button = AVRoutePickerView()
        button.player = player
        // The app's plate is the button's frame; the symbol is light, blue while the picture plays on an Apple TV.
        button.isRoutePickerButtonBordered = false
        button.setRoutePickerButtonColor(NSColor(srgbRed: 0xE4 / 255, green: 0xE4 / 255, blue: 0xE8 / 255, alpha: 1), for: .normal)
        button.setRoutePickerButtonColor(NSColor(srgbRed: 0x1F / 255, green: 0x9D / 255, blue: 0xE4 / 255, alpha: 1), for: .active)
        button.setAccessibilityLabel("Per AirPlay an ein Apple TV senden")
        panel.contentView = button
        picker = panel
        routePicker = button
        return panel
    }

    /// The app's own main window, from the window server (front to back order is kept in `order`).
    private func parentWindow() -> (number: Int, rect: CGRect, order: [Int])? {
        guard let pid = request.parent else { return nil }
        let list = CGWindowListCopyWindowInfo([.optionOnScreenOnly, .excludeDesktopElements], kCGNullWindowID) as? [[String: Any]] ?? []
        let order = list.compactMap { $0[kCGWindowNumber as String] as? Int }
        var best: (Int, CGRect)?
        for window in list where (window[kCGWindowOwnerPID as String] as? Int32) == pid && (window[kCGWindowLayer as String] as? Int) == 0 {
            guard let number = window[kCGWindowNumber as String] as? Int,
                  let bounds = window[kCGWindowBounds as String] as? NSDictionary,
                  let rect = CGRect(dictionaryRepresentation: bounds) else { continue }
            if best == nil || rect.width * rect.height > best!.1.width * best!.1.height { best = (number, rect) }
        }
        return best.map { ($0.0, $0.1, order) }
    }

    /// Stays glued to the app window: same place, directly above it, hidden while it is hidden.
    private func startTracking() {
        guard request.parent != nil, request.frame != nil else { return }
        tracker = Timer.scheduledTimer(withTimeInterval: 1.0 / 30, repeats: true) { [weak self] _ in
            MainActor.assumeIsolated { self?.track() }
        }
    }

    private func track() {
        guard let delta, let screen = NSScreen.screens.first else { return }
        guard let parent = parentWindow() else {
            if window.isVisible { window.orderOut(nil) }
            return
        }
        let rect = CGRect(x: parent.rect.minX + delta[0], y: parent.rect.minY + delta[1],
                          width: parent.rect.width + delta[2], height: parent.rect.height + delta[3])
        let target = NSRect(x: rect.minX, y: screen.frame.height - rect.minY - rect.height, width: rect.width, height: rect.height)
        if window.frame != target { window.setFrame(target, display: true) }
        let mine = window.windowNumber
        let parentIndex = parent.order.firstIndex(of: parent.number) ?? 0
        let ownIndex = window.isVisible ? parent.order.firstIndex(of: mine) : nil
        if ownIndex == nil || ownIndex! > parentIndex { window.order(.above, relativeTo: parent.number) }
    }

    // MARK: Presentation

    func start() {
        teardown()
        content = NSView()
        content.wantsLayer = true
        if let radius = request.radius, radius > 0, request.frame != nil {
            content.layer?.cornerRadius = radius
            content.layer?.masksToBounds = true
            content.layer?.backgroundColor = NSColor.black.cgColor
        }
        window.contentView = content
        showStatus("\(window.title) wird geöffnet …", retry: false)
        switch request.mode {
        case "native":
            guard let url = request.url, isHTTPS(url) else { return showStatus("Die Quelle wird nicht unterstützt.", retry: false) }
            play(url)
        case "browser":
            guard let sender = request.sender, let script = request.script else { return showStatus("Der Player ist nicht verfügbar.", retry: false) }
            show(.player(sender, script, request.autoplay ?? ""))
        default:
            show(.chat)
        }
        if request.frame?.count == 4 {
            // Embedded in the app window: the app keeps the focus, so its back button and Esc work at once.
            window.orderFront(nil)
        } else {
            window.makeKeyAndOrderFront(nil)
            NSApp.activate(ignoringOtherApps: true)
        }
        if let pickerFrame { placePicker(pickerFrame) }
    }

    private func play(_ url: URL) {
        let item = AVPlayerItem(url: url)
        item.automaticallyPreservesTimeOffsetFromLive = true
        let player = AVPlayer(playerItem: item)
        // AirPlay hands the HLS address to the Apple TV, which loads the stream itself.
        player.allowsExternalPlayback = true
        self.player = player
        routePicker?.player = player
        let surface = AVPlayerView()
        surface.player = player
        surface.controlsStyle = .floating
        surface.allowsPictureInPicturePlayback = true
        attach(surface)
        observers.append(item.observe(\.status, options: [.new]) { [weak self] item, _ in
            if item.status == .failed { DispatchQueue.main.async { self?.fail("Die Wiedergabe konnte nicht gestartet werden.") } }
        })
        observers.append(player.observe(\.timeControlStatus, options: [.initial, .new]) { [weak self] player, _ in
            DispatchQueue.main.async {
                switch player.timeControlStatus {
                case .playing: self?.clearStatus()
                case .waitingToPlayAtSpecifiedRate: self?.showStatus("Wiedergabe wird gepuffert …", retry: false, translucent: true)
                case .paused: break
                @unknown default: break
                }
            }
        })
        watchdog = Task { [weak self] in
            try? await Task.sleep(nanoseconds: 30_000_000_000)
            if !Task.isCancelled, self?.player?.timeControlStatus != .playing {
                self?.fail("Zeitlimit beim Laden des Senders erreicht.")
            }
        }
        player.play()
    }

    private func show(_ page: AppleWeb.Page) {
        let web = AppleWeb(
            page: page,
            onFailure: { [weak self] in self?.fail("Die Webseite ist derzeit nicht verfügbar.") },
            onLoaded: { [weak self] in
                self?.clearStatus()
                self?.ensureStarted()
            },
            contentRules: rules
        )
        browser = web
        attach(web.view)
        web.start()
    }

    /// Embeds often wait for a click. If nothing plays shortly after loading, click once (twice at most).
    private func ensureStarted() {
        tapTask?.cancel()
        tapTask = Task { [weak self] in
            for _ in 0..<2 {
                try? await Task.sleep(nanoseconds: 4_000_000_000)
                guard !Task.isCancelled, let web = self?.browser, !web.playing else { return }
                web.tapCenter()
            }
        }
    }

    private func attach(_ view: NSView) {
        view.translatesAutoresizingMaskIntoConstraints = false
        content.addSubview(view, positioned: .below, relativeTo: overlay)
        NSLayoutConstraint.activate([
            view.leadingAnchor.constraint(equalTo: content.leadingAnchor),
            view.trailingAnchor.constraint(equalTo: content.trailingAnchor),
            view.topAnchor.constraint(equalTo: content.topAnchor),
            view.bottomAnchor.constraint(equalTo: content.bottomAnchor),
        ])
        window.makeFirstResponder(view)
    }

    private func fail(_ text: String) {
        watchdog?.cancel()
        player?.pause()
        showStatus(text, retry: true)
    }

    private func clearStatus() {
        watchdog?.cancel()
        overlay?.removeFromSuperview()
        overlay = nil
    }

    private func showStatus(_ text: String, retry: Bool, translucent: Bool = false) {
        overlay?.removeFromSuperview()
        let label = NSTextField(labelWithString: text)
        label.textColor = .white
        label.font = .systemFont(ofSize: 17)
        var views: [NSView] = []
        if !retry {
            let spinner = NSProgressIndicator()
            spinner.style = .spinning
            spinner.startAnimation(nil)
            views.append(spinner)
        }
        views.append(label)
        if retry {
            let again = NSButton(title: "Erneut versuchen", target: self, action: #selector(retryAction))
            let close = NSButton(title: "Schließen", target: self, action: #selector(closeAction))
            again.keyEquivalent = "\r"
            views.append(NSStackView(views: [again, close]))
        }
        let stack = NSStackView(views: views)
        stack.orientation = .vertical
        stack.spacing = 14
        let panel = NSView()
        panel.wantsLayer = true
        panel.layer?.backgroundColor = NSColor.black.withAlphaComponent(translucent ? 0.45 : 1).cgColor
        panel.addSubview(stack)
        stack.translatesAutoresizingMaskIntoConstraints = false
        panel.translatesAutoresizingMaskIntoConstraints = false
        content.addSubview(panel)
        NSLayoutConstraint.activate([
            stack.centerXAnchor.constraint(equalTo: panel.centerXAnchor),
            stack.centerYAnchor.constraint(equalTo: panel.centerYAnchor),
            panel.leadingAnchor.constraint(equalTo: content.leadingAnchor),
            panel.trailingAnchor.constraint(equalTo: content.trailingAnchor),
            panel.topAnchor.constraint(equalTo: content.topAnchor),
            panel.bottomAnchor.constraint(equalTo: content.bottomAnchor),
        ])
        overlay = panel
    }

    func begin() { startTracking() }

    // MARK: Commands

    @objc private func retryAction() {
        start()
        begin()
    }
    @objc private func closeAction() { window.close() }
    @objc private func toggleFullscreen() { if window.styleMask.contains(.titled) { window.toggleFullScreen(nil) } }

    private func escape() {
        if window.styleMask.contains(.fullScreen) { window.toggleFullScreen(nil) } else { window.close() }
    }

    private func installMenu() {
        let main = NSMenu()
        let app = NSMenuItem()
        let appMenu = NSMenu()
        appMenu.addItem(withTitle: "Edels Gute App beenden", action: #selector(NSApplication.terminate(_:)), keyEquivalent: "q")
        app.submenu = appMenu
        let win = NSMenuItem()
        let winMenu = NSMenu(title: "Wiedergabe")
        for (title, action, key, flags) in [
            ("Neu laden", #selector(retryAction), "r", NSEvent.ModifierFlags.command),
            ("Vollbild", #selector(toggleFullscreen), "f", [NSEvent.ModifierFlags.command, .control]),
            ("Schließen", #selector(closeAction), "w", NSEvent.ModifierFlags.command),
        ] {
            let item = NSMenuItem(title: title, action: action, keyEquivalent: key)
            item.keyEquivalentModifierMask = flags
            item.target = self
            winMenu.addItem(item)
        }
        win.submenu = winMenu
        main.addItem(app)
        main.addItem(win)
        NSApp.mainMenu = main
    }

    private func teardown() {
        tapTask?.cancel()
        tracker?.invalidate()
        tracker = nil
        watchdog?.cancel()
        observers.removeAll()
        player?.pause()
        player?.replaceCurrentItem(with: nil)
        player = nil
        routePicker?.player = nil
        browser?.stop()
        browser = nil
        overlay = nil
    }

    func windowWillClose(_ notification: Notification) {
        teardown()
        NSApp.terminate(nil)
    }
}

@main
struct MacEntry {
    @MainActor static func main() {
        guard let input = readLine(), let request = try? JSONDecoder().decode(Request.self, from: Data(input.utf8)) else {
            exit(2)
        }
        let app = NSApplication.shared
        app.setActivationPolicy(.accessory)
        let host = Host(request: request)
        host.start()
        host.begin()
        // Later lines move the window; the app closing its pipe ends the player.
        Thread.detachNewThread {
            while let line = readLine() {
                // {"frame": [x, y, w, h], "picker": [x, y, w, h]}; an empty picker takes the AirPlay button away.
                if let data = line.data(using: .utf8),
                   let update = try? JSONDecoder().decode([String: [Double]].self, from: data) {
                    DispatchQueue.main.async {
                        if let frame = update["frame"] { host.place(frame) }
                        if let picker = update["picker"] { host.placePicker(picker) }
                    }
                }
            }
            DispatchQueue.main.async { NSApp.terminate(nil) }
        }
        app.run()
    }
}

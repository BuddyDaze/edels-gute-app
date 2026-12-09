import AVKit
import EdelsSportShared
import UIKit
import WebKit

@main
final class AppDelegate: UIResponder, UIApplicationDelegate {
    var window: UIWindow?
    private var host: PreviewHost?

    func application(_ application: UIApplication, didFinishLaunchingWithOptions options: [UIApplication.LaunchOptionsKey: Any]?) -> Bool {
        let host = PreviewHost()
        let window = UIWindow(frame: UIScreen.main.bounds)
        window.rootViewController = host
        self.window = window
        self.host = host
        window.makeKeyAndVisible()
        return true
    }

    func applicationDidBecomeActive(_ application: UIApplication) { host?.activate() }
    func applicationWillResignActive(_ application: UIApplication) { host?.suspend() }
    func applicationDidEnterBackground(_ application: UIApplication) { host?.enterBackground() }
}

@MainActor
private final class PreviewHost: UIViewController {
    private struct Publication: Decodable {
        let embed: URL?
        let senders: [String]
    }

    private let app = IosPreview()
    private var reader: AppleWeb?
    private var browser: AppleWeb?
    /// The Wiedergabe page's picture and chat while the page is open.
    private weak var picture: PlaybackController?
    private var chat: UIViewController?
    private var chatPage: AppleWeb?
    private var playing = false
    private var refreshTask: Task<Void, Never>?
    private var nextRefresh = Date.distantPast
    private var active = false

    override func viewDidLoad() {
        super.viewDidLoad()
        view.backgroundColor = UIColor(white: 0.035, alpha: 1)
        let compose = app.controller(
            video: { [weak self] kind, value, title in
                let controller = PlaybackController(title: title)
                guard let self else { return controller }
                switch kind {
                case "native": controller.playStream(value)
                default:
                    if let script = self.script("open-original-player") {
                        let autoplay = [self.script("autoplay"), self.script("clean-ep10-player")].compactMap { $0 }
                        controller.openPlayer(sender: value, script: script, autoplay: autoplay.joined(separator: "\n"))
                    } else {
                        controller.show("Der Player ist nicht verfügbar.")
                    }
                }
                self.picture = controller
                return controller
            },
            releaseVideo: { controller in (controller as? PlaybackController)?.stop() },
            chat: { [weak self] in self?.chatController() ?? UIViewController() },
            onPlaying: { [weak self] open in self?.playbackChanged(open.boolValue) },
            onChat: { [weak self] in self?.showBrowser(.chat, title: "Sportchat") }
        )
        addChild(compose)
        compose.view.frame = view.bounds
        compose.view.autoresizingMask = [.flexibleWidth, .flexibleHeight]
        view.addSubview(compose.view)
        compose.didMove(toParent: self)
        let saved = Date(timeIntervalSince1970: Double(app.lastScheduleAtMillis) / 1000)
        if saved <= Date() { nextRefresh = saved.addingTimeInterval(300) }
    }

    func activate() {
        active = true
        scheduleRefresh()
    }

    func suspend() {
        active = false
        refreshTask?.cancel()
        refreshTask = nil
        stopReader()
        if app.lastScheduleAtMillis == 0 { nextRefresh = .distantPast }
        picture?.pause()
    }

    func enterBackground() { picture?.pauseWebMedia() }

    private func scheduleRefresh() {
        guard active && !playing && presentedViewController == nil && reader == nil && refreshTask == nil else { return }
        let seconds = max(0, nextRefresh.timeIntervalSinceNow)
        refreshTask = Task { [weak self] in
            try? await Task.sleep(nanoseconds: UInt64(seconds * 1_000_000_000))
            if !Task.isCancelled {
                self?.refreshTask = nil
                self?.refresh()
            }
        }
    }

    private func refresh() {
        guard active && !playing && presentedViewController == nil else { return }
        nextRefresh = Date().addingTimeInterval(300)
        beginReading(.publication) { [weak self] json in
            guard let self else { return }
            let publication = json.flatMap { try? JSONDecoder().decode(Publication.self, from: Data($0.utf8)) }
            self.app.updateSenders(senders: publication?.senders ?? [])
            guard let embed = publication?.embed, let script = self.script("read-schedule") else {
                self.complete(nil)
                return
            }
            self.beginReading(.schedule(embed, script)) { [weak self] rows in self?.complete(rows) }
        }
    }

    private func beginReading(_ page: AppleWeb.Page, completion: @escaping (String?) -> Void) {
        stopReader()
        let web = AppleWeb(page: page, onRows: completion)
        reader = web
        web.view.frame = view.bounds
        web.view.alpha = 0.01
        web.view.isUserInteractionEnabled = false
        web.view.accessibilityElementsHidden = true
        view.insertSubview(web.view, at: 0)
        web.start()
    }

    private func complete(_ rows: String?) {
        stopReader()
        app.finishSchedule(rowsJson: rows)
        scheduleRefresh()
    }

    private func stopReader() {
        reader?.stop()
        reader?.view.removeFromSuperview()
        reader = nil
    }

    private func script(_ name: String) -> String? {
        Bundle.main.url(forResource: name, withExtension: "js").flatMap {
            try? String(contentsOf: $0, encoding: .utf8)
        }
    }

    /// While the Wiedergabe page is open the plan waits: its hidden reader page would compete with the stream.
    private func playbackChanged(_ open: Bool) {
        guard open != playing else { return }
        playing = open
        if open {
            refreshTask?.cancel()
            refreshTask = nil
            stopReader()
        } else {
            chatPage?.stop()
            chatPage = nil
            chat = nil
            try? AVAudioSession.sharedInstance().setActive(false, options: .notifyOthersOnDeactivation)
            scheduleRefresh()
        }
    }

    /// The sidebar's chat page, kept while the page is open so that switching to "Läuft gerade" and back keeps it.
    private func chatController() -> UIViewController {
        if let chat { return chat }
        let controller = UIViewController()
        let web = AppleWeb(page: .chat, onFailure: { [weak controller] in
            (controller?.view.subviews.first as? WKWebView)?.isHidden = true
            controller?.view.addSubview(statusLabel("Sportchat derzeit nicht verfügbar", in: controller?.view))
        }, contentRules: contentRules)
        controller.view.backgroundColor = UIColor(red: 0x18 / 255, green: 0x18 / 255, blue: 0x19 / 255, alpha: 1)
        web.view.isOpaque = false
        web.view.backgroundColor = .clear
        web.view.frame = controller.view.bounds
        web.view.autoresizingMask = [.flexibleWidth, .flexibleHeight]
        controller.view.addSubview(web.view)
        chatPage = web
        chat = controller
        web.start()
        return controller
    }

    private func showBrowser(_ page: AppleWeb.Page, title: String) {
        guard presentedViewController == nil else { return }
        stopReader()
        let controller = UIViewController()
        let web = AppleWeb(page: page, onFailure: { [weak controller] in
            let alert = UIAlertController(title: "Die Webseite ist derzeit nicht verfügbar", message: nil, preferredStyle: .alert)
            alert.addAction(UIAlertAction(title: "OK", style: .default))
            controller?.present(alert, animated: true)
        })
        browser = web
        controller.view = web.view
        configure(controller, title: title)
        let wrapper = UINavigationController(rootViewController: controller)
        wrapper.modalPresentationStyle = .fullScreen
        present(wrapper, animated: true) { web.start() }
    }

    private func configure(_ controller: UIViewController, title: String) {
        controller.title = title
        controller.navigationItem.leftBarButtonItem = UIBarButtonItem(
            title: "Zurück", primaryAction: UIAction { [weak self] _ in self?.close() }
        )
    }

    private func close() {
        browser?.stop()
        browser = nil
        dismiss(animated: true) { [weak self] in self?.scheduleRefresh() }
    }
}

/// The advertising and tracking filters for the player and chat pages, made from the shared lists at build time.
private let contentRules = Bundle.main.url(forResource: "content-rules", withExtension: "json")

/// A centred note over a player or chat page, e.g. when the stream fails.
@MainActor
private func statusLabel(_ text: String, in parent: UIView?) -> UILabel {
    let label = UILabel(frame: parent?.bounds ?? .zero)
    label.autoresizingMask = [.flexibleWidth, .flexibleHeight]
    label.text = text
    label.textColor = .white
    label.font = .systemFont(ofSize: 14, weight: .medium)
    label.textAlignment = .center
    label.numberOfLines = 3
    label.backgroundColor = UIColor(white: 0, alpha: 0.6)
    return label
}

/**
 * The Wiedergabe page's picture: the system player for an HLS stream, or the Edels Stube player page for a station
 * that only plays there. The Compose page places it and releases it with [stop].
 */
@MainActor
private final class PlaybackController: UIViewController {
    private var player: AVPlayer?
    private var status: NSKeyValueObservation?
    private var web: AppleWeb?

    init(title: String) {
        super.init(nibName: nil, bundle: nil)
        self.title = title
    }

    @available(*, unavailable)
    required init?(coder: NSCoder) { fatalError("init(coder:) is not used") }

    override func viewDidLoad() {
        super.viewDidLoad()
        view.backgroundColor = .black
    }

    func playStream(_ value: String) {
        guard let url = URL(string: value), isHTTPS(url) else { return show("Wiedergabe derzeit nicht verfügbar") }
        let item = AVPlayerItem(url: url)
        let player = AVPlayer(playerItem: item)
        // AirPlay (the page's send button or the player's own) hands the stream to the Apple TV, which loads it itself;
        // with the screen mirrored to a TV the picture goes there full size instead of mirrored.
        player.allowsExternalPlayback = true
        player.usesExternalPlaybackWhileExternalScreenIsActive = true
        self.player = player
        try? AVAudioSession.sharedInstance().setCategory(.playback, mode: .moviePlayback)
        try? AVAudioSession.sharedInstance().setActive(true)
        let controller = AVPlayerViewController()
        controller.player = player
        controller.view.backgroundColor = .black
        embed(controller.view)
        addChild(controller)
        controller.didMove(toParent: self)
        status = item.observe(\.status, options: [.new]) { [weak self] item, _ in
            guard item.status == .failed else { return }
            DispatchQueue.main.async { self?.show("Wiedergabe derzeit nicht verfügbar") }
        }
        player.play()
    }

    func openPlayer(sender: String, script: String, autoplay: String) {
        let web = AppleWeb(page: .player(sender, script, autoplay), onFailure: { [weak self] in
            self?.show("Der Player ist derzeit nicht verfügbar.")
        }, contentRules: contentRules)
        self.web = web
        web.view.isOpaque = false
        web.view.backgroundColor = .black
        embed(web.view)
        web.start()
    }

    func show(_ message: String) {
        view.addSubview(statusLabel(message, in: view))
    }

    /// Stops the phone's own picture. A stream on an Apple TV goes on (the app has the audio background mode for that).
    func pause() {
        guard player?.isExternalPlaybackActive != true else { return }
        player?.pause()
    }

    /// The background mode would let a station's web player go on sounding in the background; it stops as before.
    func pauseWebMedia() {
        web?.view.pauseAllMediaPlayback(completionHandler: nil)
    }

    func stop() {
        status = nil
        player?.pause()
        player?.replaceCurrentItem(with: nil)
        player = nil
        web?.stop()
        web = nil
    }

    private func embed(_ content: UIView) {
        content.frame = view.bounds
        content.autoresizingMask = [.flexibleWidth, .flexibleHeight]
        view.addSubview(content)
    }
}

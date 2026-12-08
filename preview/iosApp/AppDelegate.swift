import AVKit
import EdelsSportShared
import UIKit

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
}

@MainActor
private final class PreviewHost: UIViewController {
    private struct Publication: Decodable {
        let embed: URL?
        let senders: [String]
    }

    private let app = IosPreview()
    private var reader: AppleWeb?
    private var player: AVPlayer?
    private var playerStatus: NSKeyValueObservation?
    private var browser: AppleWeb?
    private var refreshTask: Task<Void, Never>?
    private var nextRefresh = Date.distantPast
    private var active = false

    override func viewDidLoad() {
        super.viewDidLoad()
        view.backgroundColor = UIColor(white: 0.035, alpha: 1)
        let compose = app.controller(
            onNativePlayer: { [weak self] url, title in self?.play(url, title: title) },
            onBrowserPlayer: { [weak self] sender in
                guard let self, let script = self.script("open-original-player") else { return }
                self.showBrowser(.player(sender, script), title: sender)
            },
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
        player?.pause()
    }

    private func scheduleRefresh() {
        guard active && presentedViewController == nil && reader == nil && refreshTask == nil else { return }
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
        guard active && presentedViewController == nil else { return }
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

    private func play(_ value: String, title: String) {
        guard let url = URL(string: value), isHTTPS(url), presentedViewController == nil else { return }
        stopReader()
        let item = AVPlayerItem(url: url)
        let player = AVPlayer(playerItem: item)
        self.player = player
        try? AVAudioSession.sharedInstance().setCategory(.playback, mode: .moviePlayback)
        try? AVAudioSession.sharedInstance().setActive(true)
        let controller = AVPlayerViewController()
        controller.player = player
        let wrapper = UINavigationController(rootViewController: controller)
        wrapper.modalPresentationStyle = .fullScreen
        configure(controller, title: title)
        playerStatus = item.observe(\.status, options: [.new]) { [weak controller] item, _ in
            guard item.status == .failed else { return }
            DispatchQueue.main.async {
                let alert = UIAlertController(title: "Wiedergabe derzeit nicht verfügbar", message: nil, preferredStyle: .alert)
                alert.addAction(UIAlertAction(title: "OK", style: .default))
                controller?.present(alert, animated: true)
            }
        }
        present(wrapper, animated: true) { player.play() }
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
        playerStatus = nil
        if let player {
            player.pause()
            player.replaceCurrentItem(with: nil)
            try? AVAudioSession.sharedInstance().setActive(false, options: .notifyOthersOnDeactivation)
        }
        player = nil
        browser?.stop()
        browser = nil
        dismiss(animated: true) { [weak self] in self?.scheduleRefresh() }
    }
}

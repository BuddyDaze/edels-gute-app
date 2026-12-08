import Foundation
import WebKit

let sportPage = URL(string: "https://edels-stube.eu/sport.html")!
let sportChat = URL(string: "https://stube-sport.chatango.com/")!

func isHTTPS(_ url: URL) -> Bool {
    url.scheme == "https" && url.host != nil && url.user == nil && url.password == nil
}

func isSchedule(_ url: URL) -> Bool {
    isHTTPS(url) && url.host == "cryptpad.fr" && (url.port == nil || url.port == 443) &&
        url.path == "/pad" && url.fragment?.hasPrefix("/2/pad/view/") == true &&
        url.fragment?.hasSuffix("/embed/") == true
}

@MainActor
final class AppleWeb: NSObject, WKNavigationDelegate, WKUIDelegate, WKScriptMessageHandler {
    enum Page {
        case schedule(URL, String)
        case publication
        case player(String, String, String)
        case chat
    }

    let view: WKWebView
    private let page: Page
    private var onRows: ((String?) -> Void)?
    private let onFailure: () -> Void
    private let onLoaded: () -> Void
    private let contentRules: URL?
    private var timeout: Task<Void, Never>?
    private var loaded = false
    /// True once a frame of a player page reported a running video.
    private(set) var playing = false
    var onPlaying: () -> Void = {}

    init(
        page: Page, onRows: ((String?) -> Void)? = nil, onFailure: @escaping () -> Void = {},
        onLoaded: @escaping () -> Void = {}, contentRules: URL? = nil, websiteDataStore: WKWebsiteDataStore? = nil
    ) {
        self.page = page
        self.onRows = onRows
        self.onFailure = onFailure
        self.onLoaded = onLoaded
        self.contentRules = contentRules
        let config = WKWebViewConfiguration()
        #if os(macOS)
        config.preferences.isElementFullscreenEnabled = true
        #endif
        config.websiteDataStore = websiteDataStore ?? .nonPersistent()
        config.mediaTypesRequiringUserActionForPlayback = []
        #if os(iOS)
        config.allowsInlineMediaPlayback = true
        #endif
        view = WKWebView(frame: .zero, configuration: config)
        super.init()
        view.navigationDelegate = self
        view.uiDelegate = self

        let scripts = config.userContentController
        switch page {
        case let .schedule(_, script):
            scripts.add(self, contentWorld: .defaultClient, name: "edelsSchedule")
            let bridge = """
            if (location.origin === (window === window.top ? "https://cryptpad.fr" : "https://sandbox.cryptpad.info")) {
                window.edelsSchedule = window.webkit.messageHandlers.edelsSchedule;
                \(script)
            }
            """
            scripts.addUserScript(WKUserScript(
                source: bridge, injectionTime: .atDocumentStart, forMainFrameOnly: false, in: .defaultClient
            ))
        case .publication:
            scripts.add(self, contentWorld: .defaultClient, name: "edelsSchedule")
            let discovery = """
            if (location.origin === "https://edels-stube.eu" && location.pathname === "/sport.html") {
                const embed = Array.from(document.querySelectorAll("iframe[src]"), frame => frame.src)
                    .find(src => {
                        const url = new URL(src);
                        return url.origin === "https://cryptpad.fr" && url.pathname === "/pad/" &&
                            url.hash.startsWith("#/2/pad/view/") && url.hash.endsWith("/embed/");
                    });
                const senders = Array.from(document.querySelectorAll("a"), link => {
                    const label = link.textContent.trim();
                    return (link.target.toLowerCase() === "player" && label.toLowerCase() !== "player-off") ||
                        label.toLowerCase() === "fetz hp" ? label : "";
                }).filter(Boolean);
                window.webkit.messageHandlers.edelsSchedule.postMessage(JSON.stringify({embed, senders}));
            }
            """
            scripts.addUserScript(WKUserScript(
                source: discovery, injectionTime: .atDocumentEnd, forMainFrameOnly: true, in: .defaultClient
            ))
        case let .player(sender, script, autoplay):
            scripts.add(self, contentWorld: .defaultClient, name: "edelsPlayback")
            let encoded = try? JSONEncoder().encode(sender)
            let label = encoded.flatMap { String(data: $0, encoding: .utf8) } ?? "\"\""
            let source = """
            if (location.origin === "https://edels-stube.eu" && location.pathname === "/sport.html") {
                (function(sender) { \(script) })(\(label));
            }
            """
            scripts.addUserScript(WKUserScript(
                source: source, injectionTime: .atDocumentStart, forMainFrameOnly: true, in: .defaultClient
            ))
            scripts.addUserScript(WKUserScript(
                source: autoplay, injectionTime: .atDocumentStart, forMainFrameOnly: false, in: .defaultClient
            ))
        case .chat:
            #if os(macOS)
            view.pageZoom = 0.8
            #endif
        }
    }

    func start() {
        let url: URL
        switch page {
        case let .schedule(embed, _):
            guard isSchedule(embed) else { finish(nil); return }
            url = embed
        case .publication, .player:
            url = sportPage
        case .chat:
            url = sportChat
        }
        if onRows != nil {
            timeout = Task { [weak self] in
                try? await Task.sleep(nanoseconds: 28_000_000_000)
                if !Task.isCancelled { self?.finish(nil) }
            }
        } else {
            timeout = Task { [weak self] in
                try? await Task.sleep(nanoseconds: 25_000_000_000)
                if !Task.isCancelled, let self, !self.loaded { self.failed() }
            }
        }
        Task { [weak self] in
            await self?.installContentRules()
            guard let self, self.onRows != nil || !self.loaded else { return }
            self.view.load(URLRequest(url: url))
        }
    }

    /// Blocks advertising and tracking hosts for player and chat pages. The schedule reader stays unfiltered.
    private func installContentRules() async {
        guard let contentRules, onRows == nil else { return }
        let store = WKContentRuleListStore.default()
        let identifier = "edels-block-v1"
        var list = try? await store?.contentRuleList(forIdentifier: identifier)
        if list == nil, let json = try? String(contentsOf: contentRules, encoding: .utf8) {
            list = try? await store?.compileContentRuleList(forIdentifier: identifier, encodedContentRuleList: json)
        }
        if let list { view.configuration.userContentController.add(list) }
    }

    func webView(_ webView: WKWebView, didFinish navigation: WKNavigation!) {
        guard !loaded else { return }
        loaded = true
        timeout?.cancel()
        onLoaded()
    }

    #if os(macOS)
    /// One genuine click in the middle of the page grants the autoplay gesture an embed may insist on.
    func tapCenter() {
        guard let window = view.window else { return }
        let location = view.convert(NSPoint(x: view.bounds.midX, y: view.bounds.midY), to: nil)
        for type in [NSEvent.EventType.leftMouseDown, .leftMouseUp] {
            if let event = NSEvent.mouseEvent(
                with: type, location: location, modifierFlags: [], timestamp: ProcessInfo.processInfo.systemUptime,
                windowNumber: window.windowNumber, context: nil, eventNumber: 0, clickCount: 1, pressure: 1
            ) { window.sendEvent(event) }
        }
    }
    #endif

    func stop() {
        timeout?.cancel()
        view.stopLoading()
        view.navigationDelegate = nil
        view.uiDelegate = nil
        view.configuration.userContentController.removeScriptMessageHandler(forName: "edelsSchedule", contentWorld: .defaultClient)
        view.configuration.userContentController.removeScriptMessageHandler(forName: "edelsPlayback", contentWorld: .defaultClient)
        onRows = nil
    }

    private func finish(_ rows: String?) {
        guard let callback = onRows else { return }
        stop()
        callback(rows)
    }

    func userContentController(_ controller: WKUserContentController, didReceive message: WKScriptMessage) {
        if message.name == "edelsPlayback" {
            if !playing, message.frameInfo.securityOrigin.protocol == "https" { playing = true; onPlaying() }
            return
        }
        let frame = message.frameInfo
        let origin = frame.securityOrigin
        let expected: String
        switch page {
        case .schedule:
            expected = frame.isMainFrame ? "cryptpad.fr" : "sandbox.cryptpad.info"
        case .publication where frame.isMainFrame:
            expected = "edels-stube.eu"
        default:
            return
        }
        guard message.name == "edelsSchedule",
              message.webView === view, origin.protocol == "https", origin.host == expected,
              origin.port == 0 || origin.port == 443,
              let rows = message.body as? String, rows.utf8.count <= 320_000 else { return }
        finish(rows)
    }

    func webView(_ webView: WKWebView, decidePolicyFor action: WKNavigationAction) async -> WKNavigationActionPolicy {
        guard let url = action.request.url else { return .cancel }
        guard let frame = action.targetFrame else { return .cancel }
        guard frame.isMainFrame else {
            if case .publication = page { return .cancel }
            return isHTTPS(url) || url.scheme == "about" || url.scheme == "blob" ? .allow : .cancel
        }
        switch page {
        case .schedule:
            return isSchedule(url) ? .allow : .cancel
        case .publication, .player:
            return url == sportPage ? .allow : .cancel
        case .chat:
            return isHTTPS(url) && url.host == sportChat.host && (url.port == nil || url.port == 443) &&
                ["", "/", "/group"].contains(url.path) ? .allow : .cancel
        }
    }

    func webView(_ webView: WKWebView, decidePolicyFor response: WKNavigationResponse) async -> WKNavigationResponsePolicy {
        if response.isForMainFrame, let http = response.response as? HTTPURLResponse, http.statusCode >= 400 {
            failed()
            return .cancel
        }
        return .allow
    }

    func webView(
        _ webView: WKWebView, createWebViewWith configuration: WKWebViewConfiguration,
        for action: WKNavigationAction, windowFeatures: WKWindowFeatures
    ) -> WKWebView? {
        return nil
    }

    func webView(_ webView: WKWebView, didFailProvisionalNavigation navigation: WKNavigation!, withError error: Error) {
        if (error as NSError).code != NSURLErrorCancelled { failed() }
    }

    func webView(_ webView: WKWebView, didFail navigation: WKNavigation!, withError error: Error) { failed() }
    func webViewWebContentProcessDidTerminate(_ webView: WKWebView) { failed() }

    private func failed() {
        if onRows != nil { finish(nil) }
        else { onFailure() }
    }
}

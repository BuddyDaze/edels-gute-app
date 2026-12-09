(() => {
    const cacheKey = "edels-sport-snapshot-v1";
    const chatUrl = "https://stube-sport.chatango.com/";
    // The Wiedergabe page's picture and chat: page elements over the places the Compose layout keeps free for them.
    const stage = document.getElementById("stage");
    const video = document.getElementById("video");
    const chat = document.getElementById("chat");
    let reportVideoError = null;
    let hlsSession = null;
    let playerRequest = null;
    let playerFrame = null;

    // Sending to a TV (docs/SENDEN-AIRPLAY-CAST.md). Only a direct HLS stream can be sent: the receiver loads its address
    // itself. The stations' web players publish none, so their pages get no send button.
    // Safari (WebKit) sends with AirPlay, Chrome with Google Cast and the Default Media Receiver.
    const airPlay = "WebKitPlaybackTargetAvailabilityEvent" in window;
    const chromium = !airPlay && "chrome" in window;
    const castSdk = "https://www.gstatic.com/cv/js/sender/v1/cast_sender.js?loadCastFramework=1";
    let stream = null;
    let airPlayAvailable = false;
    let castAvailable = false;
    let castConnected = false;
    let castLoading = null;
    let castNote = null;
    let reportSend = null;

    function updateSend() {
        const kind = !stream ? "" : airPlay ? (airPlayAvailable ? "airplay" : "") : (castAvailable ? "cast" : "");
        const active = kind === "airplay" ? video.webkitCurrentPlaybackTargetIsWireless === true : kind === "cast" && castConnected;
        reportSend?.(kind, active);
    }

    if (airPlay) {
        video.setAttribute("x-webkit-airplay", "allow");
        video.addEventListener("webkitplaybacktargetavailabilitychanged", event => {
            airPlayAvailable = event.availability === "available";
            updateSend();
        });
        video.addEventListener("webkitcurrentplaybacktargetiswirelesschanged", updateSend);
    }

    /** Google's Cast sender, loaded only in Chrome and only once a direct stream plays. */
    function loadCast() {
        if (!chromium || castLoading) return;
        castLoading = new Promise(resolve => {
            window.__onGCastApiAvailable = available => resolve(available && setUpCast());
            const script = document.createElement("script");
            script.src = castSdk;
            script.onerror = () => resolve(false);
            document.head.append(script);
        });
    }

    function setUpCast() {
        const framework = globalThis.cast.framework;
        const context = framework.CastContext.getInstance();
        context.setOptions({
            receiverApplicationId: chrome.cast.media.DEFAULT_MEDIA_RECEIVER_APP_ID,
            autoJoinPolicy: chrome.cast.AutoJoinPolicy.ORIGIN_SCOPED,
        });
        context.addEventListener(framework.CastContextEventType.CAST_STATE_CHANGED, ({ castState }) => {
            castAvailable = castState !== framework.CastState.NO_DEVICES_AVAILABLE;
            castConnected = castState === framework.CastState.CONNECTED;
            updateSend();
        });
        context.addEventListener(framework.CastContextEventType.SESSION_STATE_CHANGED, ({ sessionState }) => {
            const states = framework.SessionState;
            if (sessionState === states.SESSION_STARTED || sessionState === states.SESSION_RESUMED) castStream();
            if (sessionState === states.SESSION_ENDED) playHere();
        });
        return true;
    }

    /** Plays the open stream on the connected receiver; the page's own video stops loading meanwhile. */
    function castStream() {
        const session = globalThis.cast?.framework.CastContext.getInstance().getCurrentSession();
        if (!session || !stream) return;
        const media = new chrome.cast.media.MediaInfo(stream.url, "application/x-mpegurl");
        media.streamType = chrome.cast.media.StreamType.LIVE;
        // ARD and ZDF deliver MPEG-TS segments; the receiver needs to know that for HLS.
        media.hlsSegmentFormat = chrome.cast.media.HlsSegmentFormat?.TS;
        media.hlsVideoSegmentFormat = chrome.cast.media.HlsVideoSegmentFormat?.MPEG2_TS;
        media.metadata = new chrome.cast.media.GenericMediaMetadata();
        media.metadata.title = stream.title;
        media.metadata.subtitle = "Edels Gute App";
        const device = session.getCastDevice()?.friendlyName || "dem Fernseher";
        session.loadMedia(new chrome.cast.media.LoadRequest(media)).then(() => {
            video.pause();
            hlsSession?.stopLoad();
            showCastNote(`Läuft auf ${device}`);
        }, () => showCastNote(`${device} konnte den Sender nicht starten.`));
    }

    function showCastNote(text) {
        castNote ??= Object.assign(document.createElement("div"), { role: "status" });
        castNote.style.cssText = "position:absolute;inset:0;display:grid;place-items:center;padding:24px;" +
            "background:rgba(0,0,0,.8);color:#e4e4e8;font:500 15px system-ui,sans-serif;text-align:center";
        castNote.textContent = text;
        stage.append(castNote);
    }

    /** Back from the receiver: the page's own video picks the stream up again. */
    function playHere() {
        castNote?.remove();
        if (!stream) return;
        hlsSession?.startLoad();
        startVideo();
    }

    /** Leaving a stream for the page or for a web player ends sending, as it ends the player on every platform. */
    function endCast() {
        castNote?.remove();
        if (castConnected) globalThis.cast?.framework.CastContext.getInstance().endCurrentSession(true);
    }

    function stopVideo(keepCast = false) {
        playerRequest?.abort();
        playerRequest = null;
        playerFrame?.remove();
        playerFrame = null;
        video.hidden = false;
        reportVideoError = null;
        stream = null;
        if (!keepCast) endCast();
        updateSend();
        const session = hlsSession;
        hlsSession = null;
        session?.destroy();
        video.pause();
        video.removeAttribute("src");
        video.load();
    }

    function failVideo(message) {
        const report = reportVideoError;
        stopVideo();
        report?.(message);
    }

    function startVideo() {
        // If autoplay with sound is refused, the video's own controls start it.
        video.play().catch(() => {});
    }

    video.addEventListener("error", () => {
        if (video.error && reportVideoError) failVideo("Der Stream konnte nicht geladen werden.");
    });

    globalThis.edelsWeb = {
        readCache() {
            try { return localStorage.getItem(cacheKey); } catch { return null; }
        },
        writeCache(snapshot) {
            try { localStorage.setItem(cacheKey, snapshot); } catch { /* Storage is optional. */ }
        },
        async refresh(done) {
            let text = null;
            try {
                const response = await fetch("./schedule.json", {
                    cache: "no-store",
                    redirect: "error",
                    signal: AbortSignal.timeout(8000),
                });
                if (response.ok && response.headers.get("content-type")?.includes("application/json")) {
                    const reader = response.body.getReader();
                    const decoder = new TextDecoder();
                    let bytes = 0;
                    let content = "";
                    while (true) {
                        const { value, done } = await reader.read();
                        if (done) break;
                        bytes += value.byteLength;
                        if (bytes > 350000) {
                            await reader.cancel();
                            throw new Error("Schedule too large");
                        }
                        content += decoder.decode(value, { stream: true });
                    }
                    text = content + decoder.decode();
                }
            } catch { /* The Kotlin state keeps the last valid snapshot. */ }
            done(text);
        },
        place(id, x, y, width, height, radius) {
            const element = document.getElementById(id);
            if (!element) return;
            Object.assign(element.style, {
                left: `${x}px`, top: `${y}px`, width: `${width}px`, height: `${height}px`, borderRadius: `${radius}px`,
            });
            element.hidden = false;
        },
        hide(id) {
            const element = document.getElementById(id);
            if (!element) return;
            element.hidden = true;
            if (element === stage) {
                // "Läuft gerade" swaps the picture's place within one frame: sending ends only if no stream follows.
                stopVideo(true);
                setTimeout(() => { if (!stream) endCast(); }, 0);
            }
        },
        showVideo(Hls, url, title, onError) {
            stopVideo(true);
            video.title = title;
            reportVideoError = onError;
            stream = { url, title };
            if (airPlay && video.canPlayType("application/vnd.apple.mpegurl")) {
                // Safari plays HLS itself: only such a video goes to an Apple TV (hls.js turns AirPlay off for its own).
                video.src = url;
                startVideo();
            } else if (Hls.isSupported()) {
                const session = new Hls();
                hlsSession = session;
                session.on(Hls.Events.MEDIA_ATTACHED, () => {
                    if (hlsSession === session) session.loadSource(url);
                });
                session.on(Hls.Events.MANIFEST_PARSED, () => {
                    if (hlsSession === session) startVideo();
                });
                session.on(Hls.Events.ERROR, (_event, data) => {
                    if (hlsSession === session && data.fatal) failVideo("Der Stream konnte nicht geladen werden.");
                });
                session.attachMedia(video);
            } else if (video.canPlayType("application/vnd.apple.mpegurl")) {
                video.src = url;
                startVideo();
            } else {
                failVideo("Dieser Browser unterstützt keine HLS-Wiedergabe.");
                return;
            }
            loadCast();
            updateSend();
            // Already sending (another broadcast was picked): the new one goes to the receiver as well.
            if (castConnected) castStream();
        },
        /** Tells [onChange] whether the open stream can be sent ("airplay", "cast" or "") and whether it is. */
        watchSend(onChange) {
            reportSend = onChange;
            updateSend();
        },
        showSendPicker() {
            if (airPlay) video.webkitShowPlaybackTargetPicker?.();
            else globalThis.cast?.framework.CastContext.getInstance().requestSession().catch(() => {
                // Closing the device dialog without a choice rejects; nothing to do.
            });
        },
        async showPublishedPlayer(sender, onError) {
            stopVideo();
            const controller = new AbortController();
            playerRequest = controller;
            const { signal } = controller;

            try {
                const response = await fetch("./players.json", {
                    redirect: "error",
                    signal: AbortSignal.any([signal, AbortSignal.timeout(10_000)]),
                });
                if (!response.ok) throw new Error("Senderverzeichnis nicht verfügbar");
                const players = await response.json();
                if (signal.aborted) return;
                const url = players[sender.trim().toLowerCase()];
                if (typeof url !== "string" || !url.startsWith("https://")) {
                    onError("Für diesen Sender ist kein eingebetteter Player verfügbar.");
                    return;
                }
                const frame = document.createElement("iframe");
                frame.title = sender;
                frame.setAttribute("credentialless", "");
                frame.setAttribute("sandbox", "allow-scripts allow-same-origin allow-forms");
                frame.allow = "autoplay; fullscreen";
                frame.referrerPolicy = "no-referrer";
                frame.src = url;
                video.hidden = true;
                playerFrame = frame;
                stage.append(frame);
            } catch {
                if (!signal.aborted) onError("Der veröffentlichte Player konnte nicht geladen werden.");
            }
        },
        showChat() {
            if (chat.firstElementChild) return;
            const frame = document.createElement("iframe");
            frame.title = "Sportchat";
            frame.src = chatUrl;
            frame.referrerPolicy = "no-referrer";
            frame.setAttribute("sandbox", "allow-scripts allow-same-origin allow-forms");
            chat.append(frame);
        },
        releaseChat() {
            chat.hidden = true;
            chat.replaceChildren();
        },
    };

    if ("serviceWorker" in navigator) {
        navigator.serviceWorker.register("./sw.js", { updateViaCache: "none" }).catch(() => {
            // The web app also runs with service workers disabled.
        });
    }
})();

(() => {
    // Runs in every frame of a player page: start with sound and hide the embed's own chrome.
    if (window.__edelsAutoplay) return;
    window.__edelsAutoplay = true;
    const chrome = new Set(["spieler wechseln", "aktiv"]);
    const playButtons = ".vjs-big-play-button,.jw-icon-display,.plyr__control--overlay,.ytp-large-play-button,[aria-label*='play' i],[title*='play' i]";
    let rounds = 0;
    let reported = false;
    // Start videos with sound and keep them going (a fullscreen change or a stall may pause one) until the viewer touches
    // the player: from then on a pause, mute or seek stays as they left it.
    let viewerTookOver = false;
    for (const type of ["pointerdown", "touchstart", "keydown"]) {
        document.addEventListener(type, () => { viewerTookOver = true; }, true);
    }
    const report = () => {
        if (reported) return;
        const playing = Array.from(document.querySelectorAll("video")).some(v => !v.paused && !v.ended && v.currentTime > 0);
        if (!playing) return;
        reported = true;
        try { window.webkit.messageHandlers.edelsPlayback.postMessage("playing"); } catch (_) {}
    };
    const tick = () => {
        report();
        for (const video of document.querySelectorAll("video")) {
            try {
                video.style.setProperty("object-fit", "contain");
                if (viewerTookOver) continue;
                video.muted = false;
                if (video.volume === 0) video.volume = 1;
                if (video.paused) video.play().catch(() => {});
            } catch (_) {}
        }
        // Play buttons are often play/pause toggles: never press one once a video runs.
        if (!viewerTookOver && !reported && rounds++ < 4) for (const button of document.querySelectorAll(playButtons)) { try { button.click(); } catch (_) {} }
        // Hide the smallest element whose whole text is one of the embed's own labels (icons may be children).
        for (const element of document.querySelectorAll("button,a,div,span,label")) {
            if (!chrome.has(element.textContent.trim().toLowerCase())) continue;
            if (Array.from(element.children).some(child => chrome.has(child.textContent.trim().toLowerCase()))) continue;
            (element.closest("button,[role=button]") || element).style.setProperty("display", "none", "important");
        }
    };
    const timer = setInterval(tick, 700);
    setTimeout(() => clearInterval(timer), 90000);
    document.addEventListener("DOMContentLoaded", tick);
})();

(() => {
    const cacheKey = "edels-sport-snapshot-v1";
    const dialog = document.getElementById("player");
    const video = document.getElementById("video");
    const error = document.getElementById("player-error");

    function showPlaybackError(message) {
        error.textContent = message;
        error.hidden = false;
    }

    dialog.addEventListener("close", () => {
        video.pause();
        video.removeAttribute("src");
        video.load();
    });
    video.addEventListener("error", () => {
        if (dialog.open) showPlaybackError("Der Stream konnte nicht geladen werden.");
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
        play(url, title, official) {
            document.getElementById("player-title").textContent = title;
            document.getElementById("official-player").href = official;
            error.hidden = true;
            if (!dialog.open) dialog.showModal();
            if (!video.canPlayType("application/vnd.apple.mpegurl")) {
                showPlaybackError("Dieser Browser unterstützt den HLS-Stream nicht direkt.");
                return;
            }
            video.src = url;
            video.play().catch(() => {
                if (dialog.open) showPlaybackError("Wiedergabe über die Videosteuerung starten.");
            });
        },
    };

    if ("serviceWorker" in navigator) {
        navigator.serviceWorker.register("./sw.js", { updateViaCache: "none" }).catch(() => {
            // The web app also runs with service workers disabled.
        });
    }
})();

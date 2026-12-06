(() => {
    // These controls and the HLS video are specific to ep10's embed page.
    if (location.hostname !== "ep10.top" || location.pathname !== "/embed.php") return;

    const style = document.createElement("style");
    style.textContent = "#player-selector, #selector-menu { display: none !important; }";
    const installStyle = () => {
        const parent = document.head || document.documentElement;
        if (parent && !style.isConnected) parent.appendChild(style);
    };

    let initialized = false;
    const prepareVideo = () => {
        installStyle();
        if (initialized) return;
        const video = document.querySelector("#player-container video#hls-video");
        if (!video) return;
        initialized = true;
        video.muted = false;
        if (video.volume === 0) video.volume = 1;
        // Keep the site's unmute control available if the browser rejects the change.
        if (!video.muted && video.volume > 0) {
            style.textContent += " #unmute-btn { display: none !important; }";
        }
        observer.disconnect();
    };
    const observer = new MutationObserver(prepareVideo);
    observer.observe(document, { childList: true, subtree: true });
    prepareVideo();
})();

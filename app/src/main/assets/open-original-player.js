(() => {
    if (window !== window.top) return;
    const choose = () => {
        if (document.documentElement.dataset.edelsPlayerOpened) return;
        document.documentElement.dataset.edelsPlayerOpened = "true";
        const label = value => value.replace(/\s+/g, " ").trim().toLowerCase();
        const link = Array.from(document.querySelectorAll('a[target="player"][href]'))
            .find(anchor => label(anchor.textContent) === label(sender));
        const frame = document.querySelector('iframe[name="player"]');
        const url = link && new URL(link.href);
        document.documentElement.style.cssText = "background:#000;height:100%";
        document.body.style.cssText = "margin:0;height:100%;background:#000;color:#fff";
        if (!frame || !url || url.protocol !== "https:" || url.username || url.password) {
            document.body.textContent = "Der Originalplayer ist auf der Sportseite derzeit nicht verlinkt.";
            document.body.style.cssText += ";display:grid;place-items:center;font:20px sans-serif";
            return;
        }
        frame.title = sender;
        frame.removeAttribute("width");
        frame.removeAttribute("height");
        frame.style.cssText = "display:block;width:100%;height:100%;border:0";
        // The station's player sits in a frame of another origin: without this its fullscreen button does nothing.
        frame.allowFullscreen = true;
        frame.setAttribute("allow", "autoplay; fullscreen; picture-in-picture; encrypted-media");
        frame.src = url.href;
        document.body.replaceChildren(frame);
    };
    if (document.readyState === "loading") {
        document.addEventListener("DOMContentLoaded", choose, { once: true });
    } else {
        choose();
    }
})();

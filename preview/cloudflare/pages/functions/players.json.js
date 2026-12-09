const source = "https://edels-stube.eu/sport.html";
const playerHosts = new Set([
    "ep10.top", "movie-paradise.tv", "new.finalspot.top", "popler.tv", "www.popler.tv", "ssh101.com",
]);

export async function onRequestGet({ env }) {
    try {
        const verified = env.VERIFIED_PLAYERS ? new Map(Object.entries(JSON.parse(env.VERIFIED_PLAYERS))) : null;
        const response = await fetch(source, { redirect: "manual", signal: AbortSignal.timeout(8000) });
        if (!response.ok) throw new Error("Senderverzeichnis nicht verfügbar");
        const entries = [];
        const document = new HTMLRewriter().on('a[target="player"][href]', {
            element(anchor) {
                this.entry = null;
                const href = anchor.getAttribute("href");
                if (!URL.canParse(href, source)) return;
                const url = new URL(href, source);
                if (url.protocol === "https:" && !url.username && !url.password && !url.port &&
                    playerHosts.has(url.hostname)) {
                    this.entry = { title: "", url: url.href };
                    entries.push(this.entry);
                }
            },
            text(chunk) {
                if (this.entry) this.entry.title += chunk.text;
            },
        }).transform(response);
        await document.arrayBuffer();
        const players = entries.map(({ title, url }) => [title.replace(/\s+/g, " ").trim().toLowerCase(), url])
            .filter(([title, url]) => title &&
                (!verified || verified.get(title) === new URL(url).hostname));
        return Response.json(Object.fromEntries(players), { headers: { "Cache-Control": "public, max-age=300" } });
    } catch (error) {
        console.warn("Could not read the public player directory", error.message);
        return Response.json({}, { status: 503, headers: { "Cache-Control": "no-store" } });
    }
}

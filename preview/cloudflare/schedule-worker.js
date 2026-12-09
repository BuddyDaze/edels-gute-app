import puppeteer from "@cloudflare/puppeteer";
import extractor from "../desktopApp/src/main/resources/read-rendered-schedule.js";

const sourceUrl = "https://edels-stube.eu/sport.html";
const allowedOrigins = new Set(["https://cryptpad.fr", "https://sandbox.cryptpad.info"]);

async function discover() {
    const response = await fetch(sourceUrl);
    if (!response.ok) throw new Error(`Schedule source returned HTTP ${response.status}`);

    let embed;
    const senderLabels = [];
    const document = new HTMLRewriter()
        .on("iframe[src]", {
            element(frame) {
                try {
                    const url = new URL(frame.getAttribute("src"));
                    if (url.origin === "https://cryptpad.fr" && !url.username && !url.password &&
                        url.pathname === "/pad/" && url.hash.startsWith("#/2/pad/view/") &&
                        url.hash.endsWith("/embed/")) {
                        embed ??= url.href;
                    }
                } catch {
                    // Ignore iframe sources that are not absolute URLs.
                }
            },
        })
        .on("a", {
            element(anchor) {
                this.label = { text: "", player: anchor.getAttribute("target") === "player" };
                senderLabels.push(this.label);
            },
            text(chunk) {
                this.label.text += chunk.text;
            },
        })
        .transform(response);
    await document.arrayBuffer();
    if (!embed) throw new Error("Schedule embed missing from source");
    const senders = senderLabels
        .map(({ text, player }) => ({ label: text.replace(/\s+/g, " ").trim(), player }))
        .filter(({ label, player }) => label && label.length <= 300 &&
            !/^player-off$/i.test(label) && (player || label === "Fetz HP"))
        .map(({ label }) => label);
    return { embed, senders: [...new Set(senders)].slice(0, 250) };
}

async function readRows(binding, embed) {
    const browser = await puppeteer.launch(binding);
    try {
        const page = await browser.newPage();
        const response = await page.goto(embed, { waitUntil: "domcontentloaded", timeout: 12_000 });
        if (!response?.ok()) throw new Error(`CryptPad returned HTTP ${response?.status()}`);
        const deadline = Date.now() + 10_000;
        while (Date.now() < deadline) {
            for (const frame of page.frames()) {
                const origin = URL.canParse(frame.url()) ? new URL(frame.url()).origin : null;
                if (!allowedOrigins.has(origin)) continue;
                const json = await frame.evaluate(extractor).catch(() => null);
                if (!json) continue;
                const rows = JSON.parse(json).map(row =>
                    Array.from({ length: 4 }, (_, column) => row[column] ?? ""));
                if (rows.some(([time, , event]) =>
                    /^(?:c[aä]\.?\s*)?(?:[01]?\d|2[0-3]):[0-5]\d(?:\s*Uhr)?$/i.test(time) && event)) return rows;
            }
            await new Promise(resolve => setTimeout(resolve, 500));
        }
        throw new Error("CryptPad did not yield any timed schedule rows");
    } finally {
        await browser.close();
    }
}

export default {
    async scheduled(_event, env) {
        const { embed, senders } = await discover();
        const rows = await readRows(env.BROWSER, embed);
        const previous = await env.SCHEDULE.get("schedule.json", "json");
        const savedAt = Date.now();
        const rowsChanged = JSON.stringify(previous?.rows) !== JSON.stringify(rows);
        const snapshot = {
            version: 1,
            savedAt,
            observedAt: rowsChanged ? savedAt : previous.observedAt ?? previous.savedAt,
            rows,
            senders: senders.length ? senders : previous?.senders ?? [],
            sendersCheckedAt: senders.length ? savedAt : previous?.sendersCheckedAt,
        };
        await env.SCHEDULE.put("schedule.json", JSON.stringify(snapshot));
        console.log("Published schedule snapshot", { savedAt, rows: rows.length, rowsChanged });
    },
};

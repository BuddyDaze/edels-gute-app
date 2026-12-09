# Cloudflare Browser Run test

On 8 December 2026, Cloudflare Browser Run's Script Studio returned **200 Success** for a read of the live Edels Stube CryptPad schedule. Both the sports page and the CryptPad navigation returned HTTP 200. The existing extractor returned 57 rows from the `https://sandbox.cryptpad.info` frame. Of those, 36 had a start time, sender, and event. The wrapper measured 6,072 ms from the start of the script through extraction, after Cloudflare began executing the script. Session startup and billable browser time were outside that measurement.

## Reproduce

1. Open Cloudflare Dashboard → Compute → Browser Run → Script Studio and use Puppeteer.
2. In an `async ({ page }) => { … }` wrapper, navigate to the sports page defined by `START_URL` in [Schedule.kt](../preview/desktopApp/src/main/kotlin/app/edelssport/desktop/Schedule.kt). Discover the live `iframe[src]` using the same view-embed checks as `validScheduleEmbed`, then navigate directly to that embed.
3. Poll `page.frames()` every 500 ms for up to 18 seconds after navigation. Evaluate [read-rendered-schedule.js](../preview/desktopApp/src/main/resources/read-rendered-schedule.js) unchanged as a string in each frame whose origin is `https://cryptpad.fr` or `https://sandbox.cryptpad.info`. A frame may detach during loading. Ignore that evaluation failure and continue polling. The sandbox frame yielded the rows in this run.
4. Parse the returned JSON string. Count rows whose first cell is an hour and minute and whose second and third cells are populated. Return counts, origin, status codes, and elapsed time. The test output omits the CryptPad link fragment and schedule contents.
5. On a narrow dashboard, switch to **Live session** to expose **Run**. Switch back to **Script editor** to read **Execution output**.

The test used Script Studio's authenticated session with no API token. Puppeteer supplied navigation and per-frame evaluation in place of the desktop JVM launcher. No app, Worker, snapshot, or schedule was deployed or published.

## Before automating publication

This was one manual run. Verify repeatability and elapsed browser time at the intended refresh cadence. Test the production snapshot validator and timestamps, including preservation of the last valid snapshot on empty reads or errors. Then verify that a real CryptPad edit appears at the same-origin `/schedule.json` endpoint on a Pages preview without rebuilding the app. Follow the [web publication contract](VORSCHAU-PRUEFPROTOKOLL.md#web-publikation) and confirm permission to republish before enabling publication.

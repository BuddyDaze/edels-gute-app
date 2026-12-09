# Cloudflare schedule preview

The scheduled Worker reads the live CryptPad schedule with Browser Run and saves the latest valid snapshot to Workers KV. The Pages Function at `/schedule.json` reads that key directly. The PWA and its static assets are deployed separately. A failed read leaves the existing snapshot available.

The preview runs at minute 13 every hour. Choose a different cadence only after measuring Browser Run usage and checking the account's quota. The snapshot's `savedAt` advances on successful refreshes. `observedAt` stays fixed when the rows are unchanged so that the app keeps the correct date for relative schedule headings.

## Deployment

The isolated [Pages preview](https://schedule-preview.edels-gute-app-schedule-preview.pages.dev/) was deployed from the existing local web build on 8 December 2026. Its [fixed deployment URL](https://efc05432.edels-gute-app-schedule-preview.pages.dev/) can be used to verify updates independently of any later app deploys.

With Wrangler authorized for the target account, run these commands from this directory. The web build must already exist at `../webApp/build/dist/wasmJs/productionExecutable`.

```sh
npm ci
npx wrangler kv namespace create edels-schedule-preview
npx wrangler pages project create edels-gute-app-schedule-preview --production-branch main --force
```

For a new account, set the newly created preview namespace ID in both Wrangler configurations. Then deploy.

```sh
npx wrangler deploy
cd pages
npx wrangler pages deploy --branch schedule-preview
```

On the branch preview URL, request `/schedule.json` after two successful scheduled invocations and check that `savedAt` advances. Check that the same Pages deployment URL and app bundle still serve both reads. With unchanged CryptPad rows, `observedAt` should stay the same. KV updates can take time to reach different locations. The endpoint returns HTTP 503 until the first successful upload.

See the [live extraction test](../../docs/CLOUDFLARE-BROWSER-RUN-TEST.md) and [snapshot contract](../../docs/VORSCHAU-PRUEFPROTOKOLL.md#web-publikation).

## Hosted verification

A manually invoked scheduled event on Cloudflare's remote Worker runtime published 57 live CryptPad rows and 21 sender labels. The fixed Pages deployment served that snapshot with HTTP 200, JSON content type, and `Cache-Control: no-store`. The app's HTML and JavaScript matched the existing build byte for byte.

## Production

[edelsguteapp.pages.dev](https://edelsguteapp.pages.dev/) is the production site. The production environment uses the same `SCHEDULE` binding and an explicit `VERIFIED_PLAYERS` map for Fetz 1, Fetz 2, and Fetz 3. The playback preview exposes the supported provider directory for further testing.

Build the extension with `python3 preview/web-extension/build.py dist/Edels-Gute-App-Playerfilter`. Zip the generated folder as `Edels-Gute-App-Playerfilter.zip` and place it in the web build output after Gradle completes. From the `pages` directory, deploy the approved assets with `npx --no-install wrangler pages deploy --project-name edelsguteapp --branch main`. Verify the schedule, production player allowlist, download archive, and playback with the extension on the main URL.

The hosted preview test used two manually invoked scheduled events. The second snapshot advanced `savedAt`, preserved `observedAt` for unchanged rows, and retained byte-identical app assets at the fixed deployment URL. The Sendeplan screen rendered the live entries in a browser.

Two automatic cron refreshes were confirmed at 18:38:29 and 18:42:31 Berlin time on 8 December 2026, following the two manual invocations. Each returned 57 rows and 21 sender labels from the same Pages deployment. The HTML and JavaScript hashes stayed identical across both automatic reads. The two-minute test trigger was temporary.

The final deployment restored the hourly trigger at minute 13.

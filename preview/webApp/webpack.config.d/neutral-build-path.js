// Webpack inlines `import.meta.url` of skiko.mjs as the absolute file:// URL of the local build folder.
// The browser never resolves that value, but it would ship the machine's folder path in every release.
// Replace it with a neutral placeholder before minification.
;(function () {
    const { pathToFileURL } = require("url");
    const local = pathToFileURL(__dirname).href;
    const neutral = "file:///edels-gute-app";

    class NeutralBuildPath {
        apply(compiler) {
            const { Compilation, sources } = compiler.webpack;
            compiler.hooks.thisCompilation.tap("NeutralBuildPath", (compilation) => {
                compilation.hooks.processAssets.tap(
                    { name: "NeutralBuildPath", stage: Compilation.PROCESS_ASSETS_STAGE_OPTIMIZE },
                    (assets) => {
                        for (const name of Object.keys(assets)) {
                            if (!name.endsWith(".js") && !name.endsWith(".mjs")) continue;
                            const text = assets[name].source().toString();
                            if (text.includes(local)) {
                                compilation.updateAsset(name, new sources.RawSource(text.split(local).join(neutral)));
                            }
                        }
                    },
                );
            });
        }
    }

    config.plugins = config.plugins || [];
    config.plugins.push(new NeutralBuildPath());
})();

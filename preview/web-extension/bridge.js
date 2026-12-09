window.addEventListener("message", async ({ source, origin, data }) => {
    if (source !== window || origin !== location.origin ||
        data?.type !== "edels-filter-request" || typeof data.requestId !== "string") return;

    const enabled = await chrome.runtime.sendMessage("edels-filter-status").catch(() => false);
    window.postMessage({
        type: "edels-filter-response",
        requestId: data.requestId,
        enabled: enabled === true,
    }, location.origin);
});

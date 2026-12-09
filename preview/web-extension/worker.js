chrome.runtime.onMessage.addListener((message, _sender, sendResponse) => {
    if (message !== "edels-filter-status") return;
    chrome.declarativeNetRequest.getEnabledRulesets().then(
        rulesets => sendResponse(rulesets.includes("edels-filters")),
        () => sendResponse(false),
    );
    return true;
});

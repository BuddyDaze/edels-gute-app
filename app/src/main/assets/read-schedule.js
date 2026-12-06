(() => {
    const clean = value => value.replace(/\s+/g, " ").trim().slice(0, 300);
    const headerText = value => (value || '').normalize('NFKC').replace(/[\u200b-\u200d\ufeff]/g, '').trim();
    let polls = 0;
    function scan(doc) {
        for (const table of doc.querySelectorAll("table")) {
            const rows = Array.from(table.rows, row =>
                Array.from(row.cells).slice(0, 4).map(cell => clean(cell.innerText)));
            const header = rows.findIndex(row =>
                /^uhrzeit$/i.test(headerText(row[0])) && /^(stream|sender)$/i.test(headerText(row[1])) &&
                /^(event|veranstaltung)$/i.test(headerText(row[2])));
            if (header >= 0) {
                const entries = rows.slice(header + 1).filter(row => row.slice(0, 3).some(Boolean));
                if (entries.length > 0) return entries.slice(0, 250);
            }
        }
        for (const frame of doc.querySelectorAll("iframe")) {
            try {
                const match = frame.contentDocument && scan(frame.contentDocument);
                if (match) return match;
            } catch (_) {
                // A separate document-start script runs on the approved sandbox origin.
            }
        }
    }
    const timer = setInterval(() => {
        const rows = scan(document);
        if (rows && window.edelsSchedule) {
            clearInterval(timer);
            window.edelsSchedule.postMessage(JSON.stringify(rows));
        } else if (++polls >= 50) {
            clearInterval(timer);
        }
    }, 500);
})();

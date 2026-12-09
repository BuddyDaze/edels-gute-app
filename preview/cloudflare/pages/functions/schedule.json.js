export async function onRequestGet({ env }) {
    const snapshot = await env.SCHEDULE.get("schedule.json");
    const headers = { "Cache-Control": "no-store" };
    if (snapshot === null) return new Response("Schedule unavailable", { status: 503, headers });
    headers["Content-Type"] = "application/json; charset=utf-8";
    return new Response(snapshot, { headers });
}

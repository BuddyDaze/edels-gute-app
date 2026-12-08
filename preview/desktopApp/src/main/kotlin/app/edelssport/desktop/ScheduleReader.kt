package app.edelssport.desktop

import app.edelssport.shared.data.decodeScheduleRows
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.net.http.WebSocket
import java.nio.file.Files
import java.time.Duration
import java.util.concurrent.CompletableFuture
import java.util.concurrent.CompletionStage
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger

/** Reads the rendered CryptPad table in a short-lived local browser. */
internal object ScheduleReader {
    private val chromePaths = listOf(
        "/Applications/Google Chrome.app/Contents/MacOS/Google Chrome",
        "/Applications/Brave Browser.app/Contents/MacOS/Brave Browser",
        "/Applications/Chromium.app/Contents/MacOS/Chromium",
    )

    fun read(embed: String, timeoutSeconds: Long = 40): List<List<String>>? {
        if (!validScheduleEmbed(embed)) return null
        val chrome = chromePaths.firstOrNull { File(it).canExecute() } ?: return null
        val expression = checkNotNull(javaClass.getResource("/read-rendered-schedule.js")).readText()
        val profile = Files.createTempDirectory("edels-schedule-").toFile()
        try {
            val process = ProcessBuilder(
                chrome, "--headless", "--no-first-run", "--no-default-browser-check", "--disable-extensions",
                "--disable-gpu", "--disable-background-timer-throttling", "--disable-renderer-backgrounding",
                "--window-size=1280,800", "--remote-debugging-port=0", "--user-data-dir=${profile.absolutePath}",
                "about:blank",
            ).redirectErrorStream(true).redirectOutput(ProcessBuilder.Redirect.DISCARD).start()
            try {
                val http = HttpClient.newHttpClient()
                val wsUrl = pageSocket(http, profile) ?: return null
                return Cdp(http, wsUrl).use { it.read(embed, expression, timeoutSeconds) }
            } finally {
                process.destroy()
                if (!process.waitFor(3, TimeUnit.SECONDS)) {
                    process.destroyForcibly()
                    process.waitFor(3, TimeUnit.SECONDS)
                }
            }
        } finally {
            profile.deleteRecursively()
        }
    }

    private fun pageSocket(http: HttpClient, profile: File): String? {
        val deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(10)
        while (System.nanoTime() < deadline) {
            val socket = runCatching {
                val port = profile.resolve("DevToolsActivePort").useLines { it.first().toInt() }
                val request = HttpRequest.newBuilder(URI("http://127.0.0.1:$port/json/list"))
                    .timeout(Duration.ofSeconds(2)).build()
                val pages = JSONArray(http.send(request, HttpResponse.BodyHandlers.ofString()).body())
                (0 until pages.length()).asSequence().map(pages::getJSONObject).firstOrNull {
                    it.optString("type") == "page" && it.optString("url") == "about:blank"
                }?.getString("webSocketDebuggerUrl")
            }.getOrNull()
            if (socket != null) return socket
            Thread.sleep(200)
        }
        return null
    }

    private class Cdp(http: HttpClient, url: String) : AutoCloseable {
        private data class Context(val session: String?, val id: Int)

        private val ids = AtomicInteger()
        private val pending = ConcurrentHashMap<Int, CompletableFuture<JSONObject>>()
        private val contexts = ConcurrentHashMap.newKeySet<Context>()
        private val buffer = StringBuilder()
        private var outgoing = CompletableFuture.completedFuture<Unit>(Unit)
        private val ws: WebSocket = http.newWebSocketBuilder().buildAsync(URI(url), object : WebSocket.Listener {
            override fun onText(webSocket: WebSocket, data: CharSequence, last: Boolean): CompletionStage<*>? {
                buffer.append(data)
                if (last) {
                    val text = buffer.toString()
                    buffer.setLength(0)
                    handle(JSONObject(text))
                }
                webSocket.request(1)
                return null
            }
        }).get(10, TimeUnit.SECONDS)

        @Synchronized
        private fun send(method: String, params: JSONObject = JSONObject(), session: String? = null): CompletableFuture<JSONObject> {
            val id = ids.incrementAndGet()
            val future = CompletableFuture<JSONObject>().also { pending[id] = it }
            val message = JSONObject().put("id", id).put("method", method).put("params", params)
            session?.let { message.put("sessionId", it) }
            outgoing = outgoing.thenCompose { ws.sendText(message.toString(), true) }.thenApply { Unit }
            outgoing.whenComplete { _, failure ->
                if (failure != null) pending.remove(id)?.completeExceptionally(failure)
            }
            return future
        }

        private fun attachFrames(session: String?) = send(
            "Target.setAutoAttach",
            JSONObject().put("autoAttach", true).put("waitForDebuggerOnStart", false).put("flatten", true)
                .put("filter", JSONArray().put(JSONObject().put("type", "iframe"))),
            session,
        )

        private fun handle(message: JSONObject) {
            if (message.has("id")) {
                pending.remove(message.getInt("id"))?.complete(message)
                return
            }
            val params = message.optJSONObject("params") ?: return
            val session = message.optString("sessionId").ifEmpty { null }
            when (message.optString("method")) {
                "Target.attachedToTarget" -> {
                    val child = params.getString("sessionId")
                    send("Runtime.enable", session = child)
                    attachFrames(child)
                }
                "Target.detachedFromTarget" -> contexts.removeIf { it.session == params.getString("sessionId") }
                "Runtime.executionContextsCleared" -> contexts.removeIf { it.session == session }
                "Runtime.executionContextDestroyed" -> contexts.remove(Context(session, params.optInt("executionContextId")))
                "Runtime.executionContextCreated" -> {
                    val context = params.getJSONObject("context")
                    val origin = context.optString("origin")
                    if (context.optJSONObject("auxData")?.optBoolean("isDefault") == true &&
                        origin in setOf("https://cryptpad.fr", "https://sandbox.cryptpad.info")
                    ) contexts.add(Context(session, context.getInt("id")))
                }
            }
        }

        fun read(embed: String, expression: String, timeoutSeconds: Long): List<List<String>>? {
            send("Runtime.enable").get(5, TimeUnit.SECONDS)
            attachFrames(null).get(5, TimeUnit.SECONDS)
            send("Page.navigate", JSONObject().put("url", embed)).get(5, TimeUnit.SECONDS)
            val deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(timeoutSeconds)
            while (System.nanoTime() < deadline) {
                val evaluations = contexts.toList().map { context ->
                    val params = JSONObject().put("expression", expression)
                        .put("contextId", context.id).put("returnByValue", true)
                    send("Runtime.evaluate", params, context.session)
                }
                for (evaluation in evaluations) {
                    val remaining = deadline - System.nanoTime()
                    if (remaining <= 0) return null
                    val value = runCatching { evaluation.get(remaining, TimeUnit.NANOSECONDS) }.getOrNull()
                        ?.optJSONObject("result")?.optJSONObject("result")?.optString("value")
                    decodeScheduleRows(value)?.let { return it }
                }
                Thread.sleep(500)
            }
            return null
        }

        override fun close() {
            ws.abort()
        }
    }
}

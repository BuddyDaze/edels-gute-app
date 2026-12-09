package app.edelssport.desktop

import java.io.BufferedWriter
import java.io.File
import org.json.JSONObject

/**
 * Starts a native player or chat process. It draws a borderless window exactly over an area of the app window (the
 * Wiedergabe page's picture or chat page, or the whole content area), so it looks embedded. The process follows window
 * moves by itself and layout changes through [reposition], and ends on Esc.
 */
internal class AppleHost {
    private val binary = File(
        System.getProperty("edels.apple.host")
            ?: File(System.getProperty("compose.application.resources.dir", "."), "edels-apple").path,
    )
    private var player: Process? = null
    private var commands: BufferedWriter? = null

    /** Screen rectangle (x, y, width, height; origin top left) of the area the player must cover. */
    var frame: () -> List<Int>? = { null }

    /**
     * Screen rectangle of the page's send button, null while the page shows none. A native player puts the system
     * AirPlay button there: only the player's own process can send its picture to an Apple TV.
     */
    var pickerFrame: () -> List<Int>? = { null }
    var onClosed: () -> Unit = {}

    fun open(mode: String, title: String, url: String? = null, sender: String? = null, radius: Double = 0.0) {
        close()
        val request = JSONObject().put("mode", mode).put("title", title).put("url", url).put("sender", sender)
            .put("radius", radius)
        frame()?.let { request.put("frame", it).put("parent", ProcessHandle.current().pid()) }
        if (mode == "native") pickerFrame()?.let { request.put("picker", it) }
        if (mode == "browser") {
            request.put("script", script("open-original-player.js")).put("autoplay", script("autoplay.js") + "\n" + script("clean-ep10-player.js"))
        }
        player = start(request)
    }

    /** Moves the covered area and the AirPlay button along with the layout; an empty picker takes the button away. */
    fun reposition() {
        val update = JSONObject().put("picker", pickerFrame() ?: emptyList<Int>())
        frame()?.let { update.put("frame", it) }
        runCatching { commands?.run { write(update.toString()); newLine(); flush() } }
    }

    fun close() {
        runCatching { commands?.close() }
        commands = null
        player?.destroy()
        player = null
    }

    private fun script(name: String) = checkNotNull(javaClass.getResource("/$name")).readText()

    private fun start(request: JSONObject): Process {
        check(binary.canExecute()) { "Der native Mac-Host ist nicht verfügbar." }
        val process = ProcessBuilder(binary.absolutePath)
            .redirectOutput(ProcessBuilder.Redirect.DISCARD)
            .redirectError(ProcessBuilder.Redirect.DISCARD)
            .start()
        try {
            val writer = process.outputStream.bufferedWriter()
            writer.write(request.toString()); writer.newLine(); writer.flush()
            commands = writer
        } catch (error: Exception) {
            process.destroy()
            throw error
        }
        process.onExit().thenRun { if (player === process) { player = null; commands = null; onClosed() } }
        return process
    }
}

package app.edelssport.shared

import platform.Foundation.NSString
import platform.Foundation.decomposedStringWithCanonicalMapping

@Suppress("CAST_NEVER_SUCCEEDS") // Kotlin/Native bridges String to NSString at this boundary.
actual fun searchText(value: String): String {
    val decomposed = (value.lowercase().replace("ß", "ss") as NSString).decomposedStringWithCanonicalMapping
    return decomposed.replace(Regex("\\p{M}+"), "").replace(Regex("[^a-z0-9]+"), " ").trim()
}

package app.edelssport.shared

import java.text.Normalizer
import java.util.Locale

actual fun searchText(value: String): String =
    Normalizer.normalize(value.lowercase(Locale.ROOT).replace("ß", "ss"), Normalizer.Form.NFD)
        .replace(Regex("\\p{M}+"), "").replace(Regex("[^a-z0-9]+"), " ").trim()

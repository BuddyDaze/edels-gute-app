@file:OptIn(ExperimentalWasmJsInterop::class)

package app.edelssport.shared

@JsFun("(value) => value.toLowerCase().replaceAll('ß', 'ss').normalize('NFD').replace(/\\p{M}+/gu, '').replace(/[^a-z0-9]+/g, ' ').trim()")
private external fun normalizeSearchText(value: String): String

actual fun searchText(value: String): String = normalizeSearchText(value)

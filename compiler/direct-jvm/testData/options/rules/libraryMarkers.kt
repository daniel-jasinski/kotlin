// OPTIONS: -opt-in=marked.Marker
// ACCEPTED: entries of a library
val one = marked.Entries.MARKED
val other = marked.Entries.GONE
fun f(e: marked.Entries) = when (e) { marked.Entries.FINE -> 1; else -> 2 }

package sample.rejected
fun bad(rows: List<String>): List<String> = rows.flatMap { it.length }

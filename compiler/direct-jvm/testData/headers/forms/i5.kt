package forms.i5
val c: Comparator<Int> = { a, b -> a - b }
val r: Runnable = { println() }
val s: java.util.function.Supplier<String> = { "" }
val t: java.util.function.Function<in String, out Int> = { it.length }
val u: java.util.concurrent.Callable<Int> = { 1 }

package org.jetbrains.kotlin.direct

import java.io.File
import java.util.Random
import java.util.concurrent.Callable
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicInteger

// Compares the trees of the two parsers. The one of the direct compiler may leave a file to K2's,
// but it may not read what K2's refuses or read anything differently.

private class Check(private val output: File) {
    val same = AtomicInteger()
    val left = AtomicInteger()
    val refused = AtomicInteger()
    val wrong = AtomicInteger()

    fun compare(file: String, text: String, parsers: Parsers, own: Parser) {
        var reason = ""
        val expected = try { Ast(file, text, parsers) } catch (e: Decline) { reason = e.message.orEmpty(); null }
        val actual = Ast(file, "", parsers)
        val problem = try {
            when {
                !own.parse(text, actual) -> { (if (expected == null) refused else left).incrementAndGet(); return }
                expected == null -> try { actual.unfold(); "K2 refuses it: $reason" } catch (_: Decline) { refused.incrementAndGet(); return }
                else -> difference(expected, actual.also { it.unfold() }, text) ?: run { same.incrementAndGet(); return }
            }
        } catch (e: RuntimeException) {
            e.stackTraceToString()
        }
        if (wrong.incrementAndGet() > 20) return
        val copy = File.createTempFile("wrong", ".kt", output).also { it.writeText(text) }
        println("FAIL $copy from $file: $problem")
    }

    private fun difference(expected: Ast, actual: Ast, text: String): String? {
        for (i in 0 until maxOf(expected.size, actual.size)) {
            val nodes = listOf(expected, actual).map { if (i < it.size) listOf(it.kind(i), it.start(i), it.end(i), it.next(i), it.parent(i)) else null }
            if (nodes[0] == nodes[1]) continue
            val (k2, own) = nodes.map { node -> node?.let { "${kindNames[it[0]]} ${it.drop(1)}" } }
            return "node $i is $k2 for K2 and $own here, at ${text.drop(nodes.firstNotNullOf { it }[1]).take(60).replace("\n", "\\n")}"
        }
        return if (expected.annotations == actual.annotations) null else "other annotations"
    }
}

private val PIECES = Regex("[A-Za-z_][A-Za-z_0-9]*|[0-9]+|\"\"\"|//[^\n]*|/\\*|\\*/|\\s+|[^\\sA-Za-z0-9]")
private val NAMES = ("catch finally by get set where out in field file import init constructor companion open data inner context enum suspend dynamic " +
        "contract value vararg receiver delegate all fun val var class interface object typealias this super if else when is as try for while do return " +
        "throw null true").split(' ')
private val SIGNS = ("\n|\n\n| |@A |@A(1) |@[A B] |@field:[A] |private |suspend |in |out |!|!!|?|?.|?:|.|;|,|:|(|)|[|]|{|}|<|>|= |==|->|l@ |@l|::|context(a: A) |context(a) |<T>|()|{}|" +
        "/** d */|/* c */|// x\n|\"|\"\"|\"\"\"|\$|\${|1|1.|1.5|'c'|a |`a b`|*|&|&&|as? |..|..<|+|++|-|#|;;").split('|') + "||"

private fun <T> Random.of(list: List<T>) = list[nextInt(list.size)]

/** Most changes are small, so that the text often stays valid or nearly so. */
private fun change(text: String, random: Random): String {
    val pieces = PIECES.findAll(text).map { it.value }.toMutableList()
    fun next(from: Int, wanted: (String) -> Boolean) = (from until pieces.size).firstOrNull { wanted(pieces[it]) }
    fun isWord(piece: String) = piece[0].isLetter() || piece[0] == '_'
    repeat(1 + random.nextInt(2)) {
        if (pieces.isEmpty()) return@repeat
        val i = random.nextInt(pieces.size)
        when (random.nextInt(10)) {
            0, 1, 2 -> next(i, ::isWord)?.let { pieces[it] = random.of(NAMES) }
            3, 4, 5 -> pieces.add(i, random.of(SIGNS))
            6 -> next(i) { !isWord(it) }?.let(pieces::removeAt)
            7 -> if (i + 1 < pieces.size) pieces.add(i, pieces.removeAt(i + 1))
            8 -> pieces.add(i, random.of(pieces))
            else -> pieces.add(random.nextInt(pieces.size), pieces.removeAt(i))
        }
    }
    return pieces.joinToString("")
}

/** Each piece of [text] left out, twice, or replaced by each word and sign, and each of these between two pieces. */
private fun changes(text: String): Sequence<String> = sequence {
    val pieces = PIECES.findAll(text).map { it.value }.toList()
    for (i in 0..pieces.size) {
        val before = pieces.take(i).joinToString("")
        val after = pieces.drop(i).joinToString("")
        for (word in NAMES + SIGNS) yield("$before $word $after")
        for (sign in SIGNS) yield(before + sign + after)
        if (i == pieces.size) break
        val rest = pieces.drop(i + 1).joinToString("")
        yield(before + rest)
        yield(before + pieces[i] + " " + after)
        for (word in NAMES + SIGNS) yield(before + word + rest)
    }
}

fun main(args: Array<String>) {
    val workers = args[1].toInt()
    val seed = args[3].toLong()
    val forms = File(args[4]).readText().trim().split("\n\n")
    val files = args.drop(5).flatMap { root -> File(root).walk().filter { it.extension == "kt" } }.sorted()
    val pool = Executors.newFixedThreadPool(workers) { task -> Thread(null, task, "parser", 64L shl 20).apply { isDaemon = true } }
    val whole = Check(File(args[0]))
    val changed = Check(File(args[0]))
    val small = Check(File(args[0]))
    val next = AtomicInteger()
    val order = files.shuffled(Random(seed))
    var end = 0L
    fun <T> run(check: Check, all: List<T>, work: (T, Parsers, Parser) -> Unit) {
        next.set(0)
        List(workers) { pool.submit(Callable { val parsers = Parsers(null); val own = Parser(); while (true) work(all.getOrNull(next.getAndIncrement()) ?: break, parsers, own) }) }
            .forEach { it.get() }
        println("${check.same} the same, ${check.left} left to K2, ${check.refused} refused by both, ${check.wrong} wrong")
    }
    print("Changes to ${forms.size} small programs: ")
    run(small, forms) { form, parsers, own ->
        for (text in changes(form) + form) small.compare("a small program", text, parsers, own)
        val random = Random(seed + form.hashCode())
        repeat(5000) { small.compare("a small program", change(form, random), parsers, own) }
    }
    print("${files.size} files: ")
    run(whole, order) { file, parsers, own -> whole.compare(file.path, file.readText(), parsers, own) }
    print("Changes with seed $seed: ")
    end = System.nanoTime() + args[2].toLong() * 1_000_000_000
    run(changed, order) { file, parsers, own ->
        val text = file.readText()
        val random = Random(seed * 31 + file.name.hashCode())
        for (i in 0 until 20) if (text.length < 20_000 && System.nanoTime() < end) changed.compare(file.path, change(text, random), parsers, own)
    }
    check(small.wrong.get() == 0 && whole.wrong.get() == 0 && changed.wrong.get() == 0) { "The parsers differ" }
    // Otherwise the comparison says little, and the compiler is slow.
    check(whole.same.get() > 1000 && whole.left.get() * 20 < whole.same.get()) { "Too many files are left to K2" }
    println("PASS the parsers read the same trees")
}

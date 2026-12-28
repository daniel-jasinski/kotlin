import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.file.Path
import java.util.jar.JarEntry
import java.util.jar.JarOutputStream
import org.jetbrains.kotlin.parsing.DirectParser

private fun jar(entries: Map<String,ByteArray>): ByteArray {
    val result = ByteArrayOutputStream()
    JarOutputStream(result).use { zip ->
        for ((key, bytes) in entries) {
            zip.putNextEntry(JarEntry(key).apply { time = 0 })
            zip.write(bytes)
            zip.closeEntry()
        }
    }
    return result.toByteArray()
}

fun main(args: Array<String>) {
    val key = args[0]
    val module = args[1]
    val paths = args.drop(2)
    require(paths.isNotEmpty())
    val library = ResidentLibraries().acquire(BuildSnapshot.capture(File("work/$key.cp").readText()))
    val syntax = SyntaxStore()
    val parser = DirectParser()
    fun compile(retain: Boolean): Session {
        val trees = paths.map { if (retain) syntax.read(Path.of(it)) else readTree(it,parser) }
        return Session(Module(trees,library)).also(Session::analyze)
    }
    val expected = emitModule(compile(false),module)
    val archive = jar(expected)
    val iterations = 32
    for (round in -24 until 24) {
        for (i in 0..1) {
            val retained = (round+i) and 1 == 0
            val samples = arrayOfNulls<Map<String,ByteArray>>(iterations)
            val packages = arrayOfNulls<ByteArray>(iterations)
            val a = Clock()
            for (j in samples.indices) samples[j] = emitModule(compile(retained),module)
            val b = Clock()
            for (j in samples.indices) packages[j] = jar(requireNotNull(samples[j]))
            val c = Clock()
            for (j in samples.indices) {
                val produced = requireNotNull(samples[j])
                check(produced.keys == expected.keys && produced.all { (k,v) -> v.contentEquals(expected.getValue(k)) })
                check(archive.contentEquals(packages[j]))
            }
            if (round >= 0) println(listOf(key,round,retained,iterations,b.cpu-a.cpu,b.wall-a.wall,b.alloc-a.alloc,
                c.cpu-b.cpu,c.wall-b.wall,c.alloc-b.alloc,expected.values.sumOf { it.size },archive.size).joinToString(","))
        }
    }
    check(syntax.parsed == paths.size)
}

import java.io.ByteArrayOutputStream
import java.io.File
import java.lang.management.ManagementFactory
import java.nio.file.Path
import java.util.jar.JarEntry
import java.util.jar.JarOutputStream

private fun pack(bytes: Map<String, ByteArray>): ByteArray {
    val sink = ByteArrayOutputStream()
    JarOutputStream(sink).use { jar ->
        for ((key, data) in bytes.toSortedMap()) {
            jar.putNextEntry(JarEntry(key).apply { time = 0 })
            jar.write(data)
            jar.closeEntry()
        }
    }
    return sink.toByteArray()
}

private fun File.outputs(): Map<String, File> =
    walkTopDown().filter { it.isFile }.associateBy { it.relativeTo(this).invariantSeparatorsPath }

fun main(args: Array<String>) {
    val (classpath, module, golden, root) = args
    require(module.isNotBlank() && module.none { it in ",\r\n\"" })
    val paths = File(root).walkTopDown().filter { it.extension == "kt" }.map { it.path }.sorted().toList()
    require(paths.isNotEmpty())
    val expected = File(golden).outputs().mapValues { it.value.readBytes() }
    require(expected.isNotEmpty())
    val expectedJar = pack(expected)
    val compiler = JvmCompiler(BuildSnapshot.capture(File(classpath).readText().trim()))
    val threads = ManagementFactory.getThreadMXBean() as com.sun.management.ThreadMXBean
    check(threads.isThreadAllocatedMemoryEnabled && threads.isThreadCpuTimeEnabled)
    val jit = ManagementFactory.getCompilationMXBean()
    val smoke = System.getenv("DIRECT_SMOKE") == "1"
    val quiet = System.getenv("CPU")?.takeIf { it.isNotBlank() }?.let { QuietCore(it.toInt()) }
    println("module,round,iteration,cpu_ns,wall_ns,allocated_bytes,output_cpu_ns,output_wall_ns," +
            "output_allocated_bytes,jar_cpu_ns,jar_wall_ns,jar_allocated_bytes,matched_outputs,jar_bytes,jit_ms")
    for (round in if (smoke) 0..0 else -24 until 12) {
        if (round >= 0) quiet?.awaitIdle(round)
        repeat(if (smoke) 1 else 16) { iteration ->
            val dest = Path.of("output-$round-$iteration")
            val start = jit.totalCompilationTime
            val a = Clock()
            val output = compiler.compile(paths, module)
            val b = Clock()
            compiler.publish(dest, output)
            val c = Clock()
            val jar = pack(output)
            val d = Clock()
            val elapsed = jit.totalCompilationTime - start

            val fresh = dest.toFile().outputs()
            check(fresh.keys == expected.keys) { "Output set differs from K2" }
            for ((name, data) in expected) {
                check(data.contentEquals(fresh.getValue(name).readBytes())) { "Byte mismatch in $name" }
            }
            check(jar.contentEquals(expectedJar)) { "Archive differs from the same packaging of K2 output" }
            println(listOf(
                module, round, iteration, b.cpu - a.cpu, b.wall - a.wall, b.alloc - a.alloc,
                c.cpu - b.cpu, c.wall - b.wall, c.alloc - b.alloc,
                d.cpu - c.cpu, d.wall - c.wall, d.alloc - c.alloc, fresh.size, jar.size, elapsed,
            ).joinToString(","))
        }
    }
}

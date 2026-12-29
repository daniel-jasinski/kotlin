import java.io.File
import java.io.PrintStream
import java.lang.management.ManagementFactory
import java.nio.file.Path
import org.jetbrains.kotlin.cli.jvm.K2JVMCompiler
import org.jetbrains.kotlin.direct.DirectCompiler

/** Compiles the same files many times in one process and prints the speed of the last third of the runs. */
fun main(args: Array<String>) {
    val classpath = args[1].split(File.pathSeparator)
    val runs = args[2].toInt()
    val files = args.drop(4).flatMap { at -> File(at).walk().filter { it.extension == "kt" }.sorted().toList() }
    val lines = files.sumOf { f -> f.readLines().count { it.isNotBlank() } }
    val compile: () -> Unit = if (args[0] == "k2") {
        val flags = arrayOf("-no-stdlib", "-no-reflect", "-nowarn", "-jvm-target", "25", "-classpath", args[1], "-d", args[3]) + files.map { it.path }
        fun() { check(K2JVMCompiler().exec(PrintStream(System.err), *flags).code == 0) { "K2 failed" } }
    } else {
        val compiler = System.getenv("THREADS")?.let { DirectCompiler(it.toInt()) } ?: DirectCompiler()
        val paths = classpath.map { Path.of(it) }
        val sources = files.map { it.toPath() }
        fun() { compiler.compile(paths, "main", sources) }
    }
    val threads = ManagementFactory.getThreadMXBean() as com.sun.management.ThreadMXBean
    val process = ManagementFactory.getOperatingSystemMXBean() as com.sun.management.OperatingSystemMXBean
    val wall = ArrayList<Long>()
    val cpu = ArrayList<Long>()
    var bytes = 0L
    repeat(runs) {
        val allocated = threads.totalThreadAllocatedBytes
        val used = process.processCpuTime
        val start = System.nanoTime()
        compile()
        wall.add(System.nanoTime() - start)
        cpu.add(process.processCpuTime - used)
        bytes = threads.totalThreadAllocatedBytes - allocated
    }
    fun show(times: List<Long>): String {
        val last = times.drop(runs * 2 / 3).sorted()
        return "median ${lines * 1_000_000_000L / last[last.size / 2]} best ${lines * 1_000_000_000L / last[0]}"
    }
    println("${args[0]}: ${files.size} files, $lines lines, $runs runs")
    println("  lines per second: ${show(wall)}, of CPU time of the process: ${show(cpu)}")
    println("  first run ${wall[0] / 1_000_000} ms, ${bytes / 1_000_000} MB allocated in a run")
}

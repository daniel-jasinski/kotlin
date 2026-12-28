import java.io.File
import java.time.Instant

/** Optional Linux gate. Wait before a measured group and keep every completed sample. */
internal class QuietCore(private val cpu: Int) {
    private val sibling = cpu xor 1
    private class Sample(val idle: Long, val total: Long)

    init {
        val pair = File("/sys/devices/system/cpu/cpu$cpu/topology/thread_siblings_list").readText().trim()
        require(pair == "${minOf(cpu, sibling)}-${maxOf(cpu, sibling)}") { "Select a paired physical core" }
    }

    private fun sample(): Sample = File("/proc/stat").useLines { rows ->
        val ticks = rows.first { it.startsWith("cpu$sibling ") }.trim().split(Regex(" +")).drop(1).take(8).map(String::toLong)
        Sample(ticks[3], ticks.sum())
    }

    fun awaitIdle(round: Int) {
        var start = sample()
        while (true) {
            Thread.sleep(1000)
            val end = sample()
            val share = (end.idle - start.idle).toDouble() / (end.total - start.total).coerceAtLeast(1)
            val load = File("/proc/loadavg").readText().substringBefore(' ').toDouble()
            val pressure = File("/proc/pressure/cpu").readText().substringAfter("some avg10=").substringBefore(' ').toDouble()
            if (load < 16 && pressure < 5 && share >= 0.8) {
                System.err.println("${Instant.now()} group=$round load=$load pressure=$pressure cpu=$cpu siblingIdle=$share")
                return
            }
            start = end
        }
    }
}

package forms.vo8
import java.nio.file.*
class S(val p: Path) : Path by p
fun f(s: S) = s.register(TODO(), StandardWatchEventKinds.ENTRY_CREATE)

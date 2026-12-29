// K2: class 'PH' is not abstract and does not implement abstract member
interface St<P>; interface El
abstract class K<S : St<P>, P : El>(protected val type: String) : SF<S, P> { final override fun getId(): String = type; override fun ix(stub: S, sink: String) {}; override fun sc(n: String): Boolean = true }
class SI<P : El>(val t: String) : St<P>
class PH<P : El>(type: String, private val f: (St<P>) -> P) : K<SI<P>, P>(type) {
  override fun createPsi(stub: SI<P>): P = f(stub); override fun createStub(psi: P, ps: St<*>?): SI<P> = SI("a"); override fun ser(stub: SI<P>, ds: String) {}; override fun deser(ds: String, ps: St<*>?): SI<P> = SI("")
}
// FILE: SF.java
import org.jetbrains.annotations.*;
public interface SF<T extends St<P>, P extends El> extends Ser<T> { P createPsi(@NotNull T stub); @NotNull T createStub(@NotNull P psi, @Nullable St<? extends El> ps); boolean sc(@NotNull String n); }
// FILE: Ser.java
import org.jetbrains.annotations.*;
public interface Ser<T extends St<?>> { @NotNull String getId(); void ser(@NotNull T stub, @NotNull String ds); @NotNull T deser(@NotNull String ds, St ps); void ix(@NotNull T stub, @NotNull String sink); }

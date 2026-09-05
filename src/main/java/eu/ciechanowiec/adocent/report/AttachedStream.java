package eu.ciechanowiec.adocent.report;

import java.lang.foreign.FunctionDescriptor;
import java.lang.foreign.Linker;
import java.lang.foreign.SymbolLookup;
import java.lang.foreign.ValueLayout;
import java.lang.invoke.MethodHandleProxies;
import java.util.function.IntPredicate;
import java.util.function.IntUnaryOperator;

/**
 * Whether a stream of the process is attached to a terminal.
 *
 * <p>The question is asked of the operating system rather than of the Java runtime, because the
 * runtime answers it only for the process as a whole. Its own console exists when standard input and
 * standard output are both terminals, which says nothing about a run whose output is piped into a
 * pager while its diagnostics still reach the person. Each stream is therefore asked about on its own,
 * through the C library the process already runs on, as the muting of the model runtime is.
 *
 * <p>A system whose C library cannot be reached this way reports no terminal at all, which is the
 * answer that writes plain text and draws no progress. Losing color on such a system loses nothing
 * that can be read wrongly.
 *
 * @param isatty the call that answers whether a descriptor is attached to a terminal
 */
record AttachedStream(IntUnaryOperator isatty) implements IntPredicate {

    private static final String ISATTY = "isatty";

    private static final int ATTACHED = 1;

    /**
     * Reads the question against the C library of the running process.
     *
     * @return the answer for any descriptor of this process
     */
    static IntPredicate reached() {
        return of(Linker.nativeLinker().defaultLookup());
    }

    /**
     * Reads the question against the given library.
     *
     * <p>The library arrives from outside rather than being looked up here, so a test states the
     * library it means to observe instead of inheriting the one the machine happens to carry.
     *
     * @param library where the call is looked for
     * @return the answer for any descriptor of this process, or one reporting no terminal when the
     *         library carries no such call
     */
    static IntPredicate of(SymbolLookup library) {
        return library.find(ISATTY)
            .map(
                symbol -> Linker.nativeLinker().downcallHandle(
                    symbol, FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.JAVA_INT)
                )
            )
            .map(handle -> MethodHandleProxies.asInterfaceInstance(IntUnaryOperator.class, handle))
            .<IntPredicate>map(AttachedStream::new)
            .orElse(_ -> false);
    }

    @Override
    public boolean test(int descriptor) {
        return this.isatty().applyAsInt(descriptor) == ATTACHED;
    }
}

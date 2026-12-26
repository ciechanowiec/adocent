package eu.ciechanowiec.adocent.model;

import java.lang.foreign.Arena;
import java.lang.foreign.FunctionDescriptor;
import java.lang.foreign.Linker;
import java.lang.foreign.MemorySegment;
import java.lang.foreign.SymbolLookup;
import java.lang.foreign.ValueLayout;
import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandleProxies;
import java.lang.invoke.MethodHandles;
import java.util.Optional;
import java.util.function.IntConsumer;
import java.util.function.IntSupplier;
import java.util.function.IntUnaryOperator;
import java.util.function.Supplier;
import java.util.stream.Stream;

/**
 * The standard error stream of the process, muted for the moments the model runtime probes the processor.
 *
 * <p>A run reports only its own diagnostics on standard error. The model runtime, while it probes
 * the processor it starts on and again when it picks the kernels a model runs with, may write a
 * warning of its own straight to the stream of the process, before it has a logger that could be
 * told to keep quiet, and on a virtual machine that hides the make of its processor it does. The
 * descriptor of the stream is therefore pointed at the null device while the runtime starts or
 * opens a model and pointed back afterwards, through the C library the process already runs on. A system whose C
 * library cannot be reached this way starts the runtime
 * unmuted, which loses nothing but the quiet.
 *
 * <p>The calls are not checked for failure. A duplicate of the stream that cannot be made, or a
 * null device that cannot be opened, leaves the later calls to fail on the descriptor they were
 * handed and the stream as it was, and the only stream that is lost by that is one that was
 * already closed. The calls that point and close a descriptor answer with a status nothing is done
 * with, so they are bound as answering nothing.
 *
 * @param duplicate     the call that duplicates a descriptor and answers with the copy
 * @param duplicateOnto the call that points the second descriptor at the first
 * @param open          the call that opens a path with flags and answers with a descriptor
 * @param close         the call that closes a descriptor
 */
record MutedErrorStream(IntUnaryOperator duplicate, MethodHandle duplicateOnto, MethodHandle open, IntConsumer close) {

    private static final int STANDARD_ERROR = 2;

    private static final int WRITE_ONLY = 1;

    private static final int FIRST_ARGUMENT = 0;

    private static final String NULL_DEVICE = "/dev/null";

    private static final String DUPLICATE = "dup";

    private static final String DUPLICATE_ONTO = "dup2";

    private static final String OPEN = "open";

    private static final String CLOSE = "close";

    /**
     * Runs an action with the stream muted.
     *
     * @param action what to run
     */
    static void muted(Runnable action) {
        muted(
            () -> {
                action.run();
                return Boolean.TRUE;
            }
        );
    }

    /**
     * Reads a value with the stream muted while it is computed.
     *
     * @param <T>    the kind of value
     * @param action what computes the value
     * @return the value
     */
    static <T> T muted(Supplier<T> action) {
        return reached().map(stream -> stream.around(action)).orElseGet(action);
    }

    private static Optional<MutedErrorStream> reached() {
        Linker linker = Linker.nativeLinker();
        SymbolLookup library = linker.defaultLookup();
        boolean complete = Stream.of(DUPLICATE, DUPLICATE_ONTO, OPEN, CLOSE)
            .map(library::find)
            .allMatch(Optional::isPresent);
        return Optional.of(complete).filter(Boolean::booleanValue).map(
            _ -> new MutedErrorStream(
                MethodHandleProxies.asInterfaceInstance(
                    IntUnaryOperator.class,
                    linker.downcallHandle(
                        library.findOrThrow(DUPLICATE), FunctionDescriptor.of(
                            ValueLayout.JAVA_INT, ValueLayout.JAVA_INT
                        )
                    )
                ),
                linker.downcallHandle(
                    library.findOrThrow(DUPLICATE_ONTO), FunctionDescriptor.ofVoid(
                        ValueLayout.JAVA_INT, ValueLayout.JAVA_INT
                    )
                ),
                linker.downcallHandle(
                    library.findOrThrow(OPEN),
                    FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.ADDRESS, ValueLayout.JAVA_INT),
                    Linker.Option.firstVariadicArg(2)
                ),
                MethodHandleProxies.asInterfaceInstance(
                    IntConsumer.class,
                    linker.downcallHandle(library.findOrThrow(CLOSE), FunctionDescriptor.ofVoid(ValueLayout.JAVA_INT))
                )
            )
        );
    }

    private <T> T around(Supplier<T> action) {
        try (Arena arena = Arena.ofConfined()) {
            int remembered = this.duplicate().applyAsInt(STANDARD_ERROR);
            int device = this.opened(arena.allocateFrom(NULL_DEVICE));
            return this.silenced(action, remembered, device);
        }
    }

    private <T> T silenced(Supplier<T> action, int remembered, int device) {
        this.pointed(device);
        try {
            return action.get();
        } finally {
            this.pointed(remembered);
            this.close().accept(device);
            this.close().accept(remembered);
        }
    }

    /*
     * A call is made through the one-method interfaces the runtime wraps a handle in, which take
     * the place of the handle's own invocation and the throwable it declares. The arguments are
     * bound into the handle first, so that the interface is one the runtime already knows.
     */
    private int opened(MemorySegment path) {
        MethodHandle bound = MethodHandles.insertArguments(this.open(), FIRST_ARGUMENT, path, WRITE_ONLY);
        return MethodHandleProxies.asInterfaceInstance(IntSupplier.class, bound).getAsInt();
    }

    private void pointed(int from) {
        MethodHandle bound = MethodHandles.insertArguments(this.duplicateOnto(), FIRST_ARGUMENT, from, STANDARD_ERROR);
        MethodHandleProxies.asInterfaceInstance(Runnable.class, bound).run();
    }
}

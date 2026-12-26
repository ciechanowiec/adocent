package eu.ciechanowiec.adocent.model;

import ai.onnxruntime.OrtEnvironment;
import ai.onnxruntime.OrtException;
import eu.ciechanowiec.adocent.host.FailedRunException;
import java.lang.foreign.Arena;
import java.lang.foreign.FunctionDescriptor;
import java.lang.foreign.Linker;
import java.lang.foreign.MemorySegment;
import java.lang.foreign.ValueLayout;
import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandleProxies;
import java.lang.invoke.MethodHandles;
import java.util.function.Supplier;
import lombok.experimental.UtilityClass;

/**
 * The model runtime of the process, started with its usage reporting off.
 *
 * <p>The model runtime carries a client that reports how it is used to its vendor over the network.
 * On macOS and Linux the client starts together with the runtime and tries to connect within seconds,
 * and telling the runtime afterwards to report nothing leaves it running. A run reaches no network, so
 * the client must never start. The runtime leaves it unstarted when the environment of the process
 * names {@value #VARIABLE} as it starts. The same client is what aborted a process on macOS now and then
 * as the process exited, when it was still busy while the native code of the runtime was torn down.
 *
 * <p>A Java program cannot add to the environment the virtual machine read when it started, but the
 * runtime reads the environment the C library keeps, so the variable is set there, through the C
 * library the process already runs on, before any class of the runtime is first used. That is why
 * every use of the runtime reaches it through here. A system whose C library has no call that sets a
 * variable is one where the runtime reports through the operating system rather than through a client
 * of its own, and there the runtime is told through its own switch, which it is told on every system.
 *
 * <p>The call that sets the variable is not checked for failure. It fails only for a name it cannot
 * take or for want of memory, and the name is a fixed one it takes, so it is bound as answering nothing.
 *
 * <p>The runtime executes the models with a native library of its own, and it carries one for macOS
 * on Apple Silicon and for Linux on x64 and on arm64, the platforms the installer accepts. A process
 * on any other platform, such as one under a Java built for Intel processors on a Mac, finds no library
 * to load, and that is named as the one reason the run stopped rather than as the error the runtime
 * raises for it.
 */
@UtilityClass
final class ModelRuntime {

    private static final String VARIABLE = "ORT_DISABLE_TELEMETRY";

    private static final String DISABLED = "1";

    private static final String SET = "setenv";

    private static final int REPLACING = 1;

    private static final int FIRST_ARGUMENT = 0;

    private static final OrtEnvironment ENVIRONMENT = started();

    /**
     * Gives the environment of the runtime, started with its usage reporting off.
     *
     * @return the environment
     */
    static OrtEnvironment environment() {
        return ENVIRONMENT;
    }

    private static OrtEnvironment started() {
        Linker linker = Linker.nativeLinker();
        linker.defaultLookup().find(SET).ifPresent(
            setter -> set(
                linker.downcallHandle(
                    setter, FunctionDescriptor.ofVoid(ValueLayout.ADDRESS, ValueLayout.ADDRESS, ValueLayout.JAVA_INT)
                )
            )
        );
        OrtEnvironment environment = loaded(OrtEnvironment::getEnvironment);
        try {
            environment.setTelemetry(false);
        } catch (OrtException exception) {
            throw new FailedRunException("The model runtime could not be told to report nothing", exception);
        }
        return environment;
    }

    /**
     * Starts the runtime, naming the platform when the runtime carries no native library for it.
     *
     * @param runtime what starts the runtime
     * @return the environment of the started runtime
     * @throws FailedRunException when the runtime cannot be loaded on this platform
     */
    static OrtEnvironment loaded(Supplier<OrtEnvironment> runtime) {
        try {
            return runtime.get();
        } catch (IllegalStateException | LinkageError _) {
            throw new FailedRunException(
                "The text recognition adocent carries runs on macOS with Apple Silicon and on Linux on x64 or "
                    + "arm64, and this Java runs on %s %s".formatted(
                        System.getProperty("os.name"), System.getProperty("os.arch")
                    )
            );
        }
    }

    /*
     * The call copies the name and the value it is given, so the memory they were written to is
     * released as soon as it answers.
     */
    private static void set(MethodHandle setter) {
        try (Arena arena = Arena.ofConfined()) {
            MemorySegment name = arena.allocateFrom(VARIABLE);
            MemorySegment value = arena.allocateFrom(DISABLED);
            MethodHandle bound = MethodHandles.insertArguments(setter, FIRST_ARGUMENT, name, value, REPLACING);
            MethodHandleProxies.asInterfaceInstance(Runnable.class, bound).run();
        }
    }
}

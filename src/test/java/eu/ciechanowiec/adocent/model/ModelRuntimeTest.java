package eu.ciechanowiec.adocent.model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

import ai.onnxruntime.OrtEnvironment;
import eu.ciechanowiec.adocent.host.FailedRunException;
import java.lang.foreign.Arena;
import java.lang.foreign.FunctionDescriptor;
import java.lang.foreign.Linker;
import java.lang.foreign.MemorySegment;
import java.lang.foreign.ValueLayout;
import java.lang.invoke.MethodHandle;
import java.util.List;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;

/**
 * The runtime starts once per process, and by the time it has started the environment the C library
 * keeps tells it to leave its usage reporting unstarted.
 */
class ModelRuntimeTest {

    private static final String VARIABLE = "ORT_DISABLE_TELEMETRY";

    @Test
    void startsTheRuntimeWithTheVariableThatKeepsItsReportingOff() {
        assertNotNull(ModelRuntime.environment());
        assertEquals("1", variable());
    }

    /*
     * The runtime keeps one environment per process and hands it to whoever asks, so the environment
     * started here is the one it hands out afterwards. It is asked second, once this one has started.
     */
    @Test
    void startsTheOneEnvironmentOfTheProcess() {
        assertSame(ModelRuntime.environment(), OrtEnvironment.getEnvironment());
    }

    /*
     * The runtime refuses a platform it carries no library for with an error of its own, and fails to
     * link a library built for another processor with another, and either is named as the platform the
     * run is on.
     */
    @Test
    void namesThePlatformTheRuntimeCarriesNoLibraryFor() {
        String expected = "The text recognition adocent carries runs on macOS with Apple Silicon and on Linux on "
            + "x64 or arm64, and this Java runs on %s %s".formatted(
                System.getProperty("os.name"), System.getProperty("os.arch")
            );
        FailedRunException refused = assertThrows(
            FailedRunException.class, () -> ModelRuntime.loaded(ModelRuntimeTest::refused).close()
        );
        FailedRunException unlinked = assertThrows(
            FailedRunException.class, () -> ModelRuntime.loaded(ModelRuntimeTest::unlinked).close()
        );
        assertEquals(List.of(expected, expected), List.of(refused.getMessage(), unlinked.getMessage()));
    }

    private static OrtEnvironment refused() {
        throw new IllegalStateException("Unsupported arch:x86");
    }

    private static OrtEnvironment unlinked() {
        throw new UnsatisfiedLinkError("libonnxruntime.dylib");
    }

    /*
     * Read through the C library rather than System.getenv, which answers from the copy of the
     * environment the virtual machine took when it started and never sees a variable set later.
     */
    @SneakyThrows
    private static String variable() {
        Linker linker = Linker.nativeLinker();
        MethodHandle getter = linker.downcallHandle(
            linker.defaultLookup().findOrThrow("getenv"), FunctionDescriptor.of(
                ValueLayout.ADDRESS, ValueLayout.ADDRESS
            )
        );
        try (Arena arena = Arena.ofConfined()) {
            MemorySegment value = (MemorySegment) getter.invoke(arena.allocateFrom(VARIABLE));
            assertNotEquals(MemorySegment.NULL, value);
            return value.reinterpret(Long.MAX_VALUE).getString(0);
        }
    }
}

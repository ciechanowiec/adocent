package eu.ciechanowiec.adocent.model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;

import ai.onnxruntime.OrtEnvironment;
import java.lang.foreign.Arena;
import java.lang.foreign.FunctionDescriptor;
import java.lang.foreign.Linker;
import java.lang.foreign.MemorySegment;
import java.lang.foreign.ValueLayout;
import java.lang.invoke.MethodHandle;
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

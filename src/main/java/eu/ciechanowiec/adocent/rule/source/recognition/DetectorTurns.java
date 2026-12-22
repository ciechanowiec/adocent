package eu.ciechanowiec.adocent.rule.source.recognition;

import ai.onnxruntime.OrtException;
import com.sun.management.OperatingSystemMXBean;
import eu.ciechanowiec.adocent.model.ModelSession;
import eu.ciechanowiec.adocent.model.Tensor;
import java.lang.management.ManagementFactory;
import java.util.concurrent.Semaphore;
import lombok.experimental.UtilityClass;

/**
 * The turns the pictures of a run take at the detector.
 *
 * <p>The detector searches a whole page at once and holds more than a gigabyte outside the heap while
 * it does, so the limit on the heap doesn't bound it. A run recognizes the pictures its document cites
 * side by side, and a machine with many processors would search that many pages at the same time and
 * run out of memory. How many are searched at once therefore follows the memory of the machine, or of
 * the container the run is confined to: one for every eight gibibytes, and never more than four, which
 * is as many as the pages of one scan that are read together.
 */
@UtilityClass
final class DetectorTurns {

    private static final long GIBIBYTE = 1L << 30;

    private static final long MEMORY_OF_ONE = 8 * GIBIBYTE;

    private static final long MOST = 4;

    private static final Semaphore TURNS = new Semaphore(permitted(memory()));

    /**
     * Runs the detector over one picture once a turn is free.
     *
     * @param detector the detector
     * @param input    the picture, prepared for the detector
     * @return what the detector answers with
     * @throws OrtException when the runtime cannot run the detector over the picture
     */
    static Tensor taken(ModelSession detector, DetectorInput input) throws OrtException {
        TURNS.acquireUninterruptibly();
        try {
            return detector.run(input.tensor());
        } finally {
            TURNS.release();
        }
    }

    /**
     * Gives how many pictures are searched at once on a machine of the given memory.
     *
     * @param memory the memory of the machine, in bytes
     * @return how many turns are taken at the same time
     */
    static int permitted(long memory) {
        return Math.toIntExact(Math.clamp(memory / MEMORY_OF_ONE, 1, MOST));
    }

    private static long memory() {
        return ManagementFactory.getPlatformMXBean(OperatingSystemMXBean.class).getTotalMemorySize();
    }
}

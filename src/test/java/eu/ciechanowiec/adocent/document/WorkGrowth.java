package eu.ciechanowiec.adocent.document;

import java.util.function.IntFunction;
import java.util.stream.LongStream;
import lombok.experimental.UtilityClass;

/**
 * How the time a piece of work takes grows with the size of what it reads.
 *
 * <p>The work is prepared at two sizes before any clock runs, so only the work itself is timed. Each
 * size is run a few times first, which lets the virtual machine compile what the work calls, and then
 * timed several times, and the fastest run counts, so a pause of the machine slows one run rather than
 * the verdict. A ratio of the two times sets work growing with the size apart from work growing with
 * its square by a margin no machine speed closes: at four times the size, linear work takes about four
 * times as long and quadratic work about sixteen times.
 */
@UtilityClass
public final class WorkGrowth {

    private static final int WARMUPS = 3;

    private static final int RUNS = 5;

    private static final long LEAST = 1;

    /**
     * Times one piece of work at two sizes and gives how many times longer the larger one took.
     *
     * @param work    what prepares the work for one size, returning the work to time
     * @param smaller the size first timed
     * @param larger  the size compared with it
     * @return the fastest time at the larger size divided by the fastest time at the smaller one
     */
    public static double ratio(IntFunction<Runnable> work, int smaller, int larger) {
        Runnable small = work.apply(smaller);
        Runnable large = work.apply(larger);
        return (double) fastest(large) / fastest(small);
    }

    private static long fastest(Runnable work) {
        LongStream.range(0, WARMUPS).forEach(_ -> work.run());
        return LongStream.range(0, RUNS).map(_ -> timed(work)).min().orElseThrow();
    }

    private static long timed(Runnable work) {
        long start = System.nanoTime();
        work.run();
        return Math.max(LEAST, System.nanoTime() - start);
    }
}

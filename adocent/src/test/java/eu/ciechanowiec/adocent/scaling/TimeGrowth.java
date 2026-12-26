package eu.ciechanowiec.adocent.scaling;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

/**
 * How the time a piece of work takes grows when its input grows fourfold.
 *
 * <p>Work whose time doesn't depend on its input takes about as long on an input four times as large,
 * work whose time grows in proportion to its input takes about four times as long, and work repeated
 * over the whole input for every element of it takes about sixteen times as long. Each verdict sits
 * halfway, on a logarithmic scale, between the growth it accepts and the next one, so it follows the
 * shape of the work rather than the speed of the machine: a machine twice as slow slows both inputs
 * alike.
 *
 * <p>The two sizes are run in turns, so a machine that slows down for a while slows both of them, and
 * the median of the measured rounds stands for each size, so one round held up by the collector or the
 * scheduler decides nothing. The first rounds are run unmeasured while the compiler settles. Every
 * round is handed its own number, which lets the work read an input no earlier round has read and no
 * memory of an earlier round answers for.
 *
 * <p>The smaller input is sized so that the work takes some tens of milliseconds, which keeps the whole
 * check under a few seconds while leaving the time well above the resolution of the clock.
 *
 * @param subject what the work is, as the failure message names it
 * @param size    the size of the smaller input
 */
public record TimeGrowth(String subject, int size) {

    /*
     * How much larger the larger input is than the smaller one.
     */
    private static final int FACTOR = 4;

    /*
     * The largest growth of the time accepted for a fourfold input from work of constant time, between
     * its own growth of one and the fourfold growth of linear work.
     */
    private static final double CONSTANT_CEILING = 2;

    /*
     * The largest growth of the time accepted for a fourfold input from linear work, between its own
     * fourfold growth and the sixteenfold growth of quadratic work.
     */
    private static final double LINEAR_CEILING = 9;

    private static final int UNMEASURED_ROUNDS = 2;

    private static final int MEASURED_ROUNDS = 5;

    /**
     * Fails when the time of the work grows with its input.
     *
     * @param workload the work, run on inputs of both sizes in turns
     */
    public void assertConstant(Workload workload) {
        this.assertGrowth(workload, CONSTANT_CEILING);
    }

    /**
     * Fails when the time of the work grows faster than in proportion to its input.
     *
     * @param workload the work, run on inputs of both sizes in turns
     */
    public void assertLinear(Workload workload) {
        this.assertGrowth(workload, LINEAR_CEILING);
    }

    private void assertGrowth(Workload workload, double ceiling) {
        Collection<Long> smaller = new ArrayList<>();
        Collection<Long> larger = new ArrayList<>();
        for (int round = 0; round < UNMEASURED_ROUNDS + MEASURED_ROUNDS; round++) {
            long small = elapsed(workload.prepared(this.size(), round));
            long large = elapsed(workload.prepared(this.size() * FACTOR, round));
            if (round >= UNMEASURED_ROUNDS) {
                smaller.add(small);
                larger.add(large);
            }
        }
        double growth = (double) median(larger) / Math.max(1, median(smaller));
        assertTrue(
            growth <= ceiling,
            () -> "%s took %.1f times as long on an input %d times as large: %s ns against %s ns".formatted(
                this.subject(), growth, FACTOR, larger, smaller
            )
        );
    }

    private static long elapsed(Runnable work) {
        long start = System.nanoTime();
        work.run();
        return System.nanoTime() - start;
    }

    private static long median(Collection<Long> durations) {
        List<Long> sorted = durations.stream().sorted().toList();
        return sorted.get(sorted.size() / 2);
    }

    /**
     * A piece of work run once on an input of a given size.
     */
    @FunctionalInterface
    public interface Workload {

        /**
         * Prepares the input the work reads, outside the measured time, and gives the work itself.
         *
         * @param size  the size of the input
         * @param round the number of the round, distinct for every round of every size
         * @return the work whose time is measured
         */
        Runnable prepared(int size, int round);
    }
}

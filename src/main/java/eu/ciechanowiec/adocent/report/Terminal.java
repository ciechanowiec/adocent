package eu.ciechanowiec.adocent.report;

import java.util.Optional;
import java.util.function.Function;
import java.util.function.IntPredicate;

/**
 * What the terminal a run was started from accepts.
 *
 * <p>The two streams are answered for separately, because they go separate places. A run whose output
 * is redirected into a file and whose diagnostics still reach the person owes plain text to the file
 * and color to the person, and a run piped into a pager owes the opposite. Deciding once for the
 * process would get one of the two wrong every time.
 *
 * <p>The environment is asked before the streams are, and it overrules them. A person who states an
 * answer has stated it about the whole run, so the same answer reaches both streams.
 *
 * @param outputColored      whether what a command produces is written with color and symbols
 * @param diagnosticsColored whether a diagnostic and the progress of a run are written the same way
 */
public record Terminal(boolean outputColored, boolean diagnosticsColored) {

    private static final String NO_COLOR = "NO_COLOR";

    private static final String CLICOLOR = "CLICOLOR";

    private static final String CLICOLOR_FORCE = "CLICOLOR_FORCE";

    private static final String TERM = "TERM";

    private static final String OFF = "0";

    private static final String DUMB = "dumb";

    private static final int STANDARD_OUTPUT = 1;

    private static final int STANDARD_ERROR = 2;

    /**
     * Reads what the terminal of the running process accepts.
     *
     * @return the answer for both streams of the run
     */
    public static Terminal detected() {
        return decided(name -> Optional.ofNullable(System.getenv(name)), AttachedStream.reached());
    }

    /**
     * Gives the answer that writes plain text on both streams.
     *
     * @return the answer accepting neither color nor progress
     */
    public static Terminal plain() {
        return new Terminal(false, false);
    }

    /**
     * Reads what the given environment and the given streams accept.
     *
     * @param variables where an environment variable is read
     * @param attached  what answers whether a descriptor is attached to a terminal
     * @return the answer for both streams of the run
     */
    static Terminal decided(Function<String, Optional<String>> variables, IntPredicate attached) {
        Optional<Boolean> stated = stated(variables);
        return new Terminal(
            stated.orElseGet(() -> attached.test(STANDARD_OUTPUT)),
            stated.orElseGet(() -> attached.test(STANDARD_ERROR))
        );
    }

    /*
     * The answer the environment states, when it states one. The order is the order the variables are
     * defined in: a refusal is final, a demand outranks everything left, and the remaining ways of
     * refusing are read last. An empty NO_COLOR states nothing, which is what the convention behind it
     * says of it.
     */
    private static Optional<Boolean> stated(Function<String, Optional<String>> variables) {
        if (variables.apply(NO_COLOR).filter(value -> !value.isEmpty()).isPresent()) {
            return Optional.of(Boolean.FALSE);
        }
        return variables.apply(CLICOLOR_FORCE).filter(value -> !OFF.equals(value)).isPresent()
            ? Optional.of(Boolean.TRUE)
            : refused(variables);
    }

    private static Optional<Boolean> refused(Function<String, Optional<String>> variables) {
        boolean off = variables.apply(CLICOLOR).filter(OFF::equals).isPresent()
            || variables.apply(TERM).filter(DUMB::equals).isPresent();
        return Optional.of(off).filter(Boolean::booleanValue).map(_ -> Boolean.FALSE);
    }
}

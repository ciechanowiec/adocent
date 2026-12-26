package eu.ciechanowiec.adocent.standalone;

import java.util.List;
import lombok.experimental.UtilityClass;

/**
 * A run that {@link Bootstrap} starts in a test, which answers with the number of its arguments when the
 * context class loader is the one it was started in, and fails when asked to.
 */
@UtilityClass
public final class StartedProbe {

    /**
     * The only argument that makes the run fail.
     */
    static final String FAIL = "fail";

    /**
     * The name of the class loader the run expects to be started in.
     */
    static final String LOADER = "probe";

    /**
     * Answers as the run this stands for.
     *
     * @param arguments the arguments
     * @return the number of arguments, or -1 when the context class loader is not the one started in
     * @throws IllegalArgumentException when the only argument asks the run to fail
     */
    public static int exitCodeOf(String... arguments) {
        if (List.of(arguments).equals(List.of(FAIL))) {
            throw new IllegalArgumentException(FAIL);
        }
        boolean started = LOADER.equals(Thread.currentThread().getContextClassLoader().getName());
        return started ? arguments.length : -1;
    }
}

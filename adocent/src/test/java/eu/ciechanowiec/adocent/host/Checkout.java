package eu.ciechanowiec.adocent.host;

import java.nio.file.Path;
import lombok.experimental.UtilityClass;

/**
 * The checkout of this repository the tests run in, whose root holds the manual, the writing guidelines and
 * the installer beside the directory of this module.
 */
@UtilityClass
public final class Checkout {

    private static final Path ROOT = Path.of("..").toAbsolutePath().normalize();

    /**
     * Gives the root of the checkout.
     *
     * @return the absolute path of the root
     */
    public static Path root() {
        return ROOT;
    }

    /**
     * Gives one file or directory of the checkout.
     *
     * @param relative the path relative to the root of the checkout, written with forward slashes
     * @return the absolute path of the file or directory
     */
    public static Path resolved(String relative) {
        return ROOT.resolve(relative);
    }
}

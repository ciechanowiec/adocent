package eu.ciechanowiec.adocent.host;

import java.util.Optional;
import lombok.experimental.UtilityClass;

/**
 * The command a diagnostic names when a run of the initialization puts a project in order.
 *
 * <p>Whoever starts the application knows how its user reaches that command. The Maven plugin runs on
 * machines without the installed launcher, so it names a goal of its own instead.
 */
@UtilityClass
public final class InitCommand {

    /**
     * The system property by which whatever starts the application names the command.
     */
    public static final String PROPERTY = "adocent.init";

    /**
     * Says whether the installed launcher started the application, so that its user has every command.
     *
     * @return whether nothing named another command
     */
    public static boolean launched() {
        return Optional.ofNullable(System.getProperty(PROPERTY)).isEmpty();
    }

    /**
     * Gives the command as its user types it.
     *
     * @return the command, in single quotation marks
     */
    public static String quoted() {
        return "'%s'".formatted(System.getProperty(PROPERTY, "adocent init"));
    }
}

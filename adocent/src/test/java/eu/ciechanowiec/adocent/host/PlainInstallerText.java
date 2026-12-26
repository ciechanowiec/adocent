package eu.ciechanowiec.adocent.host;

import java.nio.file.Path;
import java.util.Locale;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import lombok.experimental.UtilityClass;

/*
 * What the installer writes on a stream that is not decorated, spelt out for a test to compare with.
 *
 * A plain stream keeps the columns a decorated one has, with a blank where a mark would stand, so a
 * refusal opens four columns in and what explains it stands below it at the same depth. Writing the
 * layout here once keeps every test that compares a whole stream agreeing with the others about it.
 */
@UtilityClass
final class PlainInstallerText {

    /**
     * What a run refused before it touched an installation already in place ends with.
     */
    static final String UNCHANGED = "The installed adocent was not changed.";

    /**
     * What a run refused before it installed anything into an account that had no adocent ends with.
     */
    static final String NOTHING = "Nothing was installed.";

    private static final String DEPTH = "    ";

    /**
     * Writes a refusal and the lines that follow it, the way a plain standard error carries them.
     *
     * @param refusal the sentence the installer refused with
     * @param remarks the lines below it, each already written as {@link #found} or as a sentence
     * @return the whole of what the stream holds
     */
    static String refused(String refusal, String... remarks) {
        return Stream.concat(Stream.of(refusal), Stream.of(remarks))
            .map(line -> DEPTH + line + "\n")
            .collect(Collectors.joining());
    }

    /**
     * Writes the line a refusal of the Java on PATH names that Java by, below its sentence.
     *
     * @param java the path of the java the installer found
     * @return the line without its depth
     */
    static String found(Path java) {
        return String.format(Locale.ROOT, "%-10s %s", "Found", java);
    }
}

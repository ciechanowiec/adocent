package eu.ciechanowiec.adocent.host.resource;

import eu.ciechanowiec.adocent.host.FailedRunException;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The product manual with its packaged reference listings expanded as literal source text.
 *
 * <p>The manual carries full-file reference includes. Recognizing that closed form keeps usage
 * independent of Asciidoctor, local files, and the network. A new include form must be supported
 * explicitly rather than silently leaving part of the manual behind.
 */
public final class UsageManual {

    private static final Pattern INCLUDE = Pattern.compile("(?m)^\\h*include::[^\\r\\n]*(?:\\R|$)");

    private static final Pattern REFERENCE = Pattern.compile(
        "include::adocent/src/main/resources/reference/([a-z0-9]+(?:[.-][a-z0-9]+)*\\.json)\\[]"
    );

    /**
     * Reads and expands the whole manual before the caller writes any output.
     *
     * @return the installed manual with the original catalog text in place of each include
     * @throws FailedRunException when a resource is missing or an include form is unsupported
     */
    public String text() {
        return expanded(new CarriedResource("/usage/README.adoc").text());
    }

    static String expanded(CharSequence source) {
        return INCLUDE.matcher(source).replaceAll(
            found -> Matcher.quoteReplacement(included(found.group().stripTrailing()))
        );
    }

    private static String included(CharSequence directive) {
        Matcher reference = REFERENCE.matcher(directive);
        if (!reference.matches()) {
            throw new FailedRunException("The usage manual carries an unsupported include: " + directive);
        }
        return new CarriedResource("/reference/" + reference.group(1)).text();
    }
}

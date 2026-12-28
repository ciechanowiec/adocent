package eu.ciechanowiec.adocent.config;

import eu.ciechanowiec.adocent.host.FailedRunException;
import java.util.List;
import java.util.Optional;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import tools.jackson.databind.JsonNode;

/**
 * The required document fragments a {@code document} entry supplies.
 *
 * <p>A fragment is exact AsciiDoc source text that adocent compares character by character, so the
 * only liberty taken with it is the one the specification grants: line endings become line feeds and
 * one line feed at the end is ignored. Nothing is substituted, and nothing is repaired.
 *
 * <p>A header fragment also has to declare the attributes {@link RequiredHeader} requires of every
 * document header.
 *
 * <p>No fragment may name the address the files of the default fragments were published at before,
 * because that address is going away and a page that loads it would lose its look.
 *
 * <p>Only a fragment the entry actually supplies is checked. A fragment left out is not wrong, it
 * merely falls through to the next place of the configuration resolution sequence.
 *
 * @param document the {@code document} entry of a configuration file or of a language entry
 */
record DocumentFragments(JsonNode document) {

    private static final String CONDITIONAL_OPEN = "ifdef::";

    private static final String CONDITIONAL_CLOSE = "[]";

    private static final String BACKEND = "backend-html5";

    private static final Pattern TERMS = Pattern.compile("[+,]");

    private static final String CONDITIONAL_END = "endif::[]";

    private static final String PASSTHROUGH = "++++";

    private static final String HEADING = "== ";

    private static final String DEPRECATED = "ciechanowiec.eu/linux_mantra";

    private static final String CURRENT = "ciechanowiec.eu/adocent";

    void validated() {
        Stream.of("header", "htmlPreamble", "about", "htmlFooter").forEach(this::current);
        this.supplied("header").ifPresent(DocumentFragments::header);
        this.conditional("htmlPreamble");
        this.conditional("htmlFooter");
        this.supplied("about").ifPresent(DocumentFragments::about);
    }

    private void current(String key) {
        this.supplied(key).filter(text -> text.contains(DEPRECATED)).ifPresent(
            _ -> {
                throw new FailedRunException(
                    "The document.%s required document fragment names the deprecated address %s. ".formatted(
                        key, DEPRECATED
                    ) + "Write %s there and in every document of the project".formatted(CURRENT)
                );
            }
        );
    }

    private static void header(String text) {
        nonEmpty("header", text);
        new RequiredHeader().validated(text);
    }

    private void conditional(String key) {
        this.supplied(key).ifPresent(text -> wrapped(key, text));
    }

    private static void wrapped(String key, String text) {
        nonEmpty(key, text);
        List<String> lines = text.lines().toList();
        boolean shaped = conditionalOn(lines.getFirst())
            && CONDITIONAL_END.equals(lines.getLast())
            && lines.stream().filter(PASSTHROUGH::equals).count() == 2;
        if (!shaped) {
            throw new FailedRunException(
                ("The document.%s required document fragment has to hold one conditional on the "
                    + "%s attribute around one %s block").formatted(key, BACKEND, PASSTHROUGH)
            );
        }
    }

    /*
     * A document may render its HTML block under narrower conditions than the backend alone, as one
     * published as a site and read as a repository page does when it hides raw HTML from the
     * repository renderer. What the fragment is asked for is that the block stands under the HTML
     * backend, so the conditional is read for the attributes it names rather than compared against
     * a single spelling of it.
     */
    private static boolean conditionalOn(String line) {
        return line.startsWith(CONDITIONAL_OPEN)
            && line.endsWith(CONDITIONAL_CLOSE)
            && TERMS.splitAsStream(
                line.substring(CONDITIONAL_OPEN.length(), line.length() - CONDITIONAL_CLOSE.length())
            ).anyMatch(BACKEND::equals);
    }

    private static void about(String text) {
        nonEmpty("about", text);
        long headings = text.lines().filter(line -> line.startsWith(HEADING)).count();
        boolean shaped = text.startsWith(HEADING) && headings == 1;
        if (!shaped) {
            throw new FailedRunException(
                "The document.about required document fragment has to begin with one level-one "
                    + "heading and hold no other heading at that level"
            );
        }
    }

    private Optional<String> supplied(String key) {
        return Optional.ofNullable(this.document().get(key))
            .map(JsonNode::asString)
            .map(DocumentFragments::normalized);
    }

    /**
     * Normalizes a fragment the way the specification requires before any comparison.
     *
     * @param written the fragment as the configuration file holds it
     * @return the fragment with line feeds as line endings and one trailing line feed removed
     */
    static String normalized(String written) {
        String feeds = written.replace("\r\n", "\n").replace("\r", "\n");
        return feeds.endsWith("\n") ? feeds.substring(0, feeds.length() - 1) : feeds;
    }

    private static void nonEmpty(String key, String text) {
        if (text.isBlank()) {
            throw new FailedRunException(
                "The document.%s required document fragment has to be nonempty".formatted(key)
            );
        }
    }
}

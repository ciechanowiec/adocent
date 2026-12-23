package eu.ciechanowiec.adocent.document.inline;

import eu.ciechanowiec.adocent.facts.SourceLine;
import eu.ciechanowiec.adocent.facts.SourceSpan;
import java.util.List;
import java.util.Optional;
import java.util.regex.MatchResult;
import java.util.regex.Pattern;

/**
 * One-line double-bracket declarations read with their complete labels and original columns.
 *
 * @param line    the original source line
 * @param scanned its context-specific masked view, with the same character positions
 */
public record AnchorDeclarations(SourceLine line, String scanned) {

    private static final Pattern OCCURRENCE = Pattern.compile("(?<![\\[\\\\])\\[\\[(?!\\[)(.*?)(?:]]|$)");

    private static final Pattern PASSTHROUGH = Pattern.compile(
        "(?U)(\\+{2,3}|\\$\\$).*?\\1|pass:(?:[a-z]+(?:,[a-z-]+)*)?\\[(?:]|.*?[^\\\\]])"
            + "|(?<![\\w\\\\+])\\+(?![+\\s])(?:[^+\\n\\x00]|\\n(?!\\h*\\n))++(?<!\\s)\\+(?![\\w+])"
    );

    private static final List<String> OPENINGS = List.of("+", "$$", "pass:");

    private static final int OPENING = 2;

    /**
     * Reads native anchors while leaving literal passthrough text out of the reading.
     *
     * @param line the source line to read
     */
    public AnchorDeclarations(SourceLine line) {
        this(line, withoutPassthrough(line.text()));
    }

    /**
     * Gives occurrences in source order, retaining malformed openers for structural diagnostics.
     *
     * @return the occurrences, without joining lines or normalizing their identifiers
     */
    public List<AnchorDeclaration> all() {
        return OCCURRENCE.matcher(this.scanned()).results().map(this::declaration).toList();
    }

    /**
     * Masks existing inline passthrough syntax without moving any source column.
     *
     * <p>Every passthrough opens with a plus sign, two dollar signs or the name of the pass macro. Most
     * texts hold none of them and are given back without the search, which is slow on a long text.
     *
     * @param text the source text to mask
     * @return the text with protected spans replaced by spaces
     */
    public static String withoutPassthrough(CharSequence text) {
        String written = text.toString();
        return OPENINGS.stream().anyMatch(written::contains)
            ? PASSTHROUGH.matcher(written).replaceAll(match -> match.group().replaceAll("[^\n]", " "))
            : written;
    }

    private AnchorDeclaration declaration(MatchResult match) {
        String written = this.line().text().substring(match.start(), match.end());
        boolean complete = written.endsWith("]]");
        String body = written.substring(OPENING, complete ? written.length() - OPENING : written.length());
        int comma = body.indexOf(',');
        return new AnchorDeclaration(
            comma < 0 ? body : body.substring(0, comma),
            comma < 0 ? Optional.empty() : Optional.of(body.substring(comma + 1)),
            complete,
            new SourceSpan(
                this.line().path(), this.line().number(), match.start() + 1,
                this.line().number(), match.end()
            )
        );
    }
}

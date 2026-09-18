package eu.ciechanowiec.adocent.rule.citation;

import eu.ciechanowiec.adocent.api.Finding;
import eu.ciechanowiec.adocent.api.SourceLine;
import eu.ciechanowiec.adocent.api.SourceSpan;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.regex.Pattern;
import java.util.stream.IntStream;

/**
 * One footnote macro as the citation rules read it.
 *
 * <p>A footnote is a citation footnote when its body opens with a reference to the bibliography,
 * after the inference prefix where the body carries one. A footnote that opens with anything else is
 * an ordinary footnote and no rule of this group restricts it, so the distinction is drawn once here
 * rather than in each rule.
 *
 * <p>The claim segment is the text the footnote marker covers: from the marker before it on the same
 * line, or from the start of the line, up to the marker itself. That is the citation scope the
 * guideline fixes, and it is what a rule comparing a claim against its quotes reads.
 *
 * @param line       the source line the footnote was written on
 * @param start      the zero-based offset of the macro in that line
 * @param identifier the identifier the footnote declares or reuses
 * @param body       the text between the brackets of the macro
 * @param bodyStart  the zero-based offset of that text in the line
 * @param claim      the claim segment in the column-preserving author-wording view
 */
public record CitedFootnote(
    SourceLine line, int start, String identifier, String body, int bodyStart, String claim
) {

    /**
     * The prefix that marks a footnote as citing the premises of an inference.
     */
    static final String INFERENCE = "Inferred from:";

    private static final String REFERENCE = "<<";

    private static final String PERIOD = ".";

    private static final Pattern SEPARATOR = Pattern.compile("; (?=<<)");

    /**
     * Says whether the footnote reuses a footnote defined earlier.
     *
     * @return whether the macro was written with an empty pair of brackets
     */
    public boolean reuse() {
        return this.body().isBlank();
    }

    /**
     * Says whether the footnote cites sources of its own rather than the premises of an inference.
     *
     * <p>The question is asked this way round because a footnote that declares its claim an
     * inference is left out of every reading the rules make of the citations of a document.
     *
     * @return whether the body opens with anything but the inference prefix
     */
    boolean direct() {
        return !this.body().stripLeading().startsWith(INFERENCE);
    }

    /**
     * Says whether the footnote attaches a claim to its sources rather than remarking on it.
     *
     * @return whether the body opens with a reference to the bibliography
     */
    boolean citation() {
        return citation(this.body());
    }

    /**
     * Classifies a footnote body using the same convention as the citation rules.
     *
     * @param body the text between the footnote brackets
     * @return whether a source reference opens the body after any inference prefix
     */
    public static boolean citation(String body) {
        return payload(body).startsWith(REFERENCE);
    }

    /**
     * Gives the zero-based offset where the claim segment starts on its source line.
     *
     * @return the marker offset minus the length-preserving claim segment
     */
    int claimStart() {
        return this.start() - this.claim().length();
    }

    /**
     * Gives the source items the body of the footnote is written as.
     *
     * @return the items, in the order they are written
     */
    public List<CitedItem> items() {
        String read = payload(this.body());
        int offset = this.bodyStart() + this.body().indexOf(read);
        List<String> written = List.of(SEPARATOR.split(read, -1));
        return IntStream.range(0, written.size())
            .mapToObj(index -> new CitedItem(written.get(index), offset + this.consumed(written, index)))
            .toList();
    }

    /**
     * Raises a finding placed at the footnote macro itself.
     *
     * @param message what the rule objects to
     * @return the finding, placed at the column the macro was written at
     */
    Finding found(String message) {
        return this.found(message, this.start(), 1);
    }

    /**
     * Raises a finding placed at a stretch of the line the footnote was written on.
     *
     * @param message what the rule objects to
     * @param offset  the zero-based offset the stretch starts at
     * @param length  how many characters the stretch covers
     * @return the finding, placed at the columns that stretch covers
     */
    public Finding found(String message, int offset, int length) {
        return new Finding(
            new SourceSpan(
                this.line().path(),
                this.line().number(),
                offset + 1,
                this.line().number(),
                Math.max(offset + 1, offset + length)
            ),
            message,
            Optional.empty()
        );
    }

    private int consumed(Collection<String> written, int index) {
        return written.stream().limit(index).mapToInt(item -> item.length() + 2).sum();
    }

    /*
     * The body without the inference prefix and without the period that closes the last item, which
     * is what leaves the source items themselves and nothing else.
     */
    private static String payload(String body) {
        String read = body.strip();
        String bare = read.startsWith(INFERENCE) ? read.substring(INFERENCE.length()).strip() : read;
        return bare.endsWith(PERIOD) ? bare.substring(0, bare.length() - 1).stripTrailing() : bare;
    }
}

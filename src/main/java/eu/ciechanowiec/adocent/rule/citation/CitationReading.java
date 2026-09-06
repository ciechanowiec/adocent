package eu.ciechanowiec.adocent.rule.citation;

import eu.ciechanowiec.adocent.api.Document;
import eu.ciechanowiec.adocent.api.RuleId;
import eu.ciechanowiec.adocent.api.SourceLine;
import eu.ciechanowiec.adocent.document.AuthorWording;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.Set;
import java.util.regex.MatchResult;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.IntStream;

/**
 * One document as every citation rule reads it.
 *
 * <p>A citation footnote is notation, so its macro is read from the retained source lines rather
 * than from the author-written wording view, which blanks the whole macro out. The claim attached
 * to that macro is prose, so it is carried from the column-preserving author-wording view. A line
 * the document does not write as its own markup - a comment, an attribute entry, a verbatim block,
 * a bibliography entry - is skipped.
 *
 * <p>The macro is scanned for rather than matched with one pattern, because the bracket that closes
 * a footnote may be escaped inside the body, and a pattern stopping at the first bracket would read
 * half a citation.
 *
 * @param document the parsed document to read the citations of
 */
public record CitationReading(Document document) {

    private static final String GROUP = "Citation";

    private static final Pattern OPENING = Pattern.compile("footnote:([\\p{Alnum}_.-]*)\\[");

    private static final Pattern CODE = Pattern.compile("`+[^`]+`+");

    private static final Pattern BOUNDARY = Pattern.compile("[.!?]\\s+");

    private static final Pattern CELL = Pattern.compile("\\|");

    private static final String ROW = "|";

    private static final char CLOSING = ']';

    private static final char ESCAPE = '\\';

    /**
     * Names one rule of the citation group.
     *
     * @param name the name of the rule inside the group
     * @return the rule ID the catalog carries that rule under
     */
    static RuleId rule(String name) {
        return RuleId.of(GROUP, name);
    }

    /**
     * Gives every footnote macro the document writes as markup of its own.
     *
     * <p>The reuses are among these and are not among the citations, because a reuse carries no body
     * of its own to open with a reference. A reader that has to write a reuse back out as the footnote
     * it repeats therefore reads this rather than the citations.
     *
     * @return the footnotes, in the order they are written
     */
    public List<CitedFootnote> footnotes() {
        AuthorWording author = new AuthorWording(this.document().source());
        Set<Integer> skipped = author.excluded();
        List<SourceLine> written = this.document().source().lines();
        List<SourceLine> wording = author.masked().lines();
        return IntStream.range(0, written.size())
            .filter(index -> !skipped.contains(written.get(index).number()))
            .mapToObj(index -> onLine(written.get(index), wording.get(index)))
            .flatMap(Collection::stream)
            .toList();
    }

    /**
     * Gives every citation footnote the document writes.
     *
     * @return the footnotes whose body opens with a reference to the bibliography
     */
    public List<CitedFootnote> citations() {
        return this.footnotes().stream().filter(CitedFootnote::citation).toList();
    }

    private static List<CitedFootnote> onLine(SourceLine written, SourceLine wording) {
        String scanned = blanked(written.text());
        Collection<CitedFootnote> found = new ArrayList<>();
        Matcher opening = OPENING.matcher(scanned);
        int previous = 0;
        while (opening.find()) {
            int claimStart = claimed(scanned, opening.start(), previous);
            String claim = wording.text().substring(claimStart, opening.start());
            Optional<CitedFootnote> macro = read(written, scanned, opening, claim);
            found.addAll(macro.stream().toList());
            previous = macro.map(read -> read.bodyStart() + read.body().length() + 1).orElse(previous);
        }
        return List.copyOf(found);
    }

    private static Optional<CitedFootnote> read(
        SourceLine written, String scanned, MatchResult opening, String claim
    ) {
        return closing(scanned, opening.end())
            .stream()
            .mapToObj(
                close -> new CitedFootnote(
                    written,
                    opening.start(),
                    opening.group(1),
                    scanned.substring(opening.end(), close),
                    opening.end(),
                    claim
                )
            )
            .findFirst();
    }

    /*
     * The claim segment of a marker runs from the marker before it on the same line, from the start
     * of the sentence it stands in, or from the start of the cell it is written in, whichever is
     * latest. That is the citation scope the guideline fixes: a marker sits on exactly the text its
     * source supports.
     */
    private static int claimed(CharSequence scanned, int marker, int previous) {
        int sentence = boundary(BOUNDARY, scanned, marker);
        int cell = row(scanned) ? boundary(CELL, scanned, marker) : 0;
        return Math.max(Math.max(sentence, cell), previous);
    }

    /*
     * The cells of a table row are written on one line, so the wording of one cell would otherwise
     * run back through every cell before it and a marker would sit on figures another cell states.
     * The separator opening a cell bounds the claim the way the end of a sentence bounds it. Only a
     * row is read this way, so a bar written in ordinary prose cuts no sentence in half.
     */
    private static boolean row(CharSequence scanned) {
        return scanned.toString().stripLeading().startsWith(ROW);
    }

    private static int boundary(Pattern pattern, CharSequence scanned, int marker) {
        return pattern.matcher(scanned)
            .results()
            .mapToInt(MatchResult::end)
            .filter(end -> end <= marker)
            .max()
            .orElse(0);
    }

    /*
     * The offset of the bracket that closes the macro, skipping a bracket the body escapes, which
     * the guideline requires of a bracket standing inside a quote.
     */
    private static OptionalInt closing(CharSequence text, int from) {
        int index = from;
        while (index < text.length() && text.charAt(index) != CLOSING) {
            index += skipped(text.charAt(index));
        }
        return IntStream.of(index).filter(found -> found < text.length()).findFirst();
    }

    /*
     * How far the scan moves past one character. The escape carries the character after it, which
     * is how a bracket standing inside a quote is written without closing the macro around it.
     */
    private static int skipped(char read) {
        return read == ESCAPE ? 2 : 1;
    }

    /**
     * Blanks every monospaced span of a line.
     *
     * @param text the line to blank the monospaced spans of
     * @return the line with each span replaced by as many spaces as it was written with
     */
    static String blanked(String text) {
        StringBuilder built = new StringBuilder(text);
        CODE.matcher(text)
            .results()
            .forEach(match -> built.replace(match.start(), match.end(), " ".repeat(match.end() - match.start())));
        return built.toString();
    }
}

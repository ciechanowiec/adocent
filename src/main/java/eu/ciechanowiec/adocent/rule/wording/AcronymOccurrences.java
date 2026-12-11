package eu.ciechanowiec.adocent.rule.wording;

import eu.ciechanowiec.adocent.document.line.SourceFragment;
import eu.ciechanowiec.adocent.document.wording.AuthorWording;
import eu.ciechanowiec.adocent.facts.Document;
import eu.ciechanowiec.adocent.facts.DocumentSource;
import eu.ciechanowiec.adocent.facts.SourceSpan;
import eu.ciechanowiec.adocent.facts.parse.BodyParagraph;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.notation.LegalIdentifiers;
import eu.ciechanowiec.adocent.vocabulary.TermText;
import java.util.List;
import java.util.regex.MatchResult;
import java.util.regex.Pattern;
import java.util.stream.IntStream;
import java.util.stream.Stream;

/**
 * Acronym occurrences in the expanded authored source, retaining native prose boundaries.
 *
 * @param parsed the parsed document
 */
public record AcronymOccurrences(ParsedDocument parsed) {

    private static final Pattern USED = Pattern.compile("(?<![\\p{L}\\p{N}_])(\\p{Lu}{3,5}s?)(?![\\p{L}\\p{N}_])");

    /**
     * Gives the mechanically recognized acronym candidates in occurrence order.
     *
     * <p>The underscores of italics are read as spaces, so an acronym written in italics is a
     * candidate like any other, while one joined to an identifier by an underscore is not. Letters
     * inside a recognized legal identifier, such as {@code DKN} in {@code DKN.5131.17.2024}, are no
     * candidate.
     *
     * @return the candidates at their original offsets
     */
    public List<MatchResult> uses() {
        String wording = new TermText(this.wording()).unmarked();
        LegalIdentifiers identifiers = new LegalIdentifiers(wording);
        return USED.matcher(wording).results()
            .filter(match -> !identifiers.holds(match.start(), match.end())).toList();
    }

    /**
     * Reads explicit expansions without joining independent prose owners.
     *
     * @return the expansions at their original offsets
     */
    public List<AcronymExpansion> expansions() {
        DocumentSource masked = new AuthorWording(this.parsed()).maskedAcrossInlineLanguages();
        Stream<SourceFragment> lines = IntStream.rangeClosed(1, masked.count()).mapToObj(
            line -> new SourceFragment(masked, line, 1, 1, masked.at(line).text().length())
        );
        Stream<SourceFragment> paragraphs = this.parsed().facts().structure().references().paragraphs().stream()
            .map(paragraph -> fragment(masked, paragraph));
        return Stream.concat(lines, paragraphs).flatMap(this::within).distinct().toList();
    }

    private Stream<AcronymExpansion> within(SourceFragment fragment) {
        int offset = this.offset(fragment.firstLine(), fragment.firstColumn());
        return AcronymExpansions.located(fragment.raw()).stream().map(
            expansion -> new AcronymExpansion(
                expansion.term(), expansion.first() + offset, expansion.offset() + offset, expansion.name(),
                expansion.abbreviated(), expansion.direct()
            )
        );
    }

    private static SourceFragment fragment(DocumentSource source, BodyParagraph paragraph) {
        return new SourceFragment(
            source, paragraph.position(), paragraph.paragraph().span().startColumn(),
            paragraph.lineCount(), paragraph.lastColumn()
        );
    }

    private String wording() {
        return new AuthorWording(this.parsed()).text();
    }

    /**
     * Maps one expanded source coordinate to its character offset.
     *
     * @param line   the expanded source line
     * @param column the one-based column
     * @return the corresponding offset
     */
    public int offset(int line, int column) {
        DocumentSource source = this.document().source();
        return source.offset(Math.min(line, source.count() + 1)) + column - 1;
    }

    /**
     * Preserves an occurrence's original included-file location.
     *
     * @param match the acronym candidate
     * @return the source location of that candidate
     */
    public SourceSpan span(MatchResult match) {
        DocumentSource source = this.document().source();
        return new SourceFragment(source, 1, 1, source.count(), source.at(source.count()).text().length())
            .spanOf(match.start(), match.end());
    }

    /**
     * Gives the source location of one expanded offset.
     *
     * @param offset the expanded character offset
     * @return the source location of that character
     */
    public SourceSpan span(int offset) {
        DocumentSource source = this.document().source();
        return new SourceFragment(source, 1, 1, source.count(), source.at(source.count()).text().length())
            .spanOf(offset, offset + 1);
    }

    private Document document() {
        return this.parsed().document();
    }
}

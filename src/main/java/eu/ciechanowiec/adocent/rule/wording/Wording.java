package eu.ciechanowiec.adocent.rule.wording;

import eu.ciechanowiec.adocent.document.line.TwoLineTitles;
import eu.ciechanowiec.adocent.document.wording.AuthorWording;
import eu.ciechanowiec.adocent.facts.Document;
import eu.ciechanowiec.adocent.facts.DocumentSource;
import eu.ciechanowiec.adocent.facts.SourceLine;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.facts.parse.ParsedHeading;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * One document as every rule about words reads it.
 *
 * <p>The reading is the author-written wording view and nothing else. A comment, an attribute entry,
 * a URL, a macro, a monospaced span, a verbatim block, a bibliography entry and a citation locator
 * are already blanked out there, which is exactly the input scope the specification fixes for a rule
 * about wording, so asking for that view here is what keeps each rule about words from restating the
 * same list of exclusions.
 *
 * <p>A line that carries no wording at all is dropped rather than matched against, because a rule
 * that walked it would only ever match spaces.
 *
 * @param parsed the parsed document to read the wording of
 */
public record Wording(ParsedDocument parsed) {

    /**
     * Gives every line the document writes wording on.
     *
     * @return the lines, in the order the document writes them, each masked down to its wording
     */
    public List<WordedLine> lines() {
        return new AuthorWording(this.parsed())
            .masked()
            .lines()
            .stream()
            .map(WordedLine::new)
            .filter(line -> !line.wording().isBlank())
            .toList();
    }

    /**
     * Gives every heading the document writes.
     *
     * <p>Native ownership selects the lines. The source wording retains the author's case and
     * diagnostic columns. A title written on two lines is read at the level its underline stands for.
     *
     * @return the headings, the document title among them, in the order the document writes them
     */
    public List<WordedHeading> headings() {
        DocumentSource written = this.document().source();
        DocumentSource masked = new AuthorWording(this.parsed()).masked();
        Map<Integer, Integer> twoLines = new TwoLineTitles(written).levels();
        return this.parsed().facts().headings().stream()
            .map(ParsedHeading::position)
            .map(number -> heading(written.at(number), masked.at(number), Optional.ofNullable(twoLines.get(number))))
            .flatMap(Optional::stream)
            .toList();
    }

    private static Optional<WordedHeading> heading(SourceLine written, SourceLine masked, Optional<Integer> twoLine) {
        return twoLine.map(level -> underlined(written, masked, level))
            .orElseGet(() -> WordedHeading.of(written, masked));
    }

    /*
     * A title written on two lines opens with its own wording rather than with equals signs, so the
     * content starts at its first character that is not whitespace, and the level is the one its
     * underline stands for.
     */
    private static Optional<WordedHeading> underlined(SourceLine written, SourceLine masked, int level) {
        String text = written.text();
        int column = text.length() - text.stripLeading().length() + 1;
        return Optional.of(new WordedHeading(written, masked.text(), level, column))
            .filter(heading -> !heading.wording().isBlank());
    }

    private Document document() {
        return this.parsed().document();
    }
}

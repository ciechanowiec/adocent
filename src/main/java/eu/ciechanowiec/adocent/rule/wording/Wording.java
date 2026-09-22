package eu.ciechanowiec.adocent.rule.wording;

import eu.ciechanowiec.adocent.api.Document;
import eu.ciechanowiec.adocent.api.DocumentSource;
import eu.ciechanowiec.adocent.api.ParsedHeading;
import eu.ciechanowiec.adocent.document.AuthorWording;
import java.util.List;
import java.util.Optional;
import java.util.stream.IntStream;

/**
 * One document as every rule about words reads it.
 *
 * <p>The reading is the author-written wording view and nothing else. A comment, an attribute entry,
 * a URL, a macro, a monospaced span, a verbatim block, a bibliography entry and a citation locator
 * are already blanked out there, which is exactly the input scope the specification fixes for a rule
 * about wording, so asking for that view here is what keeps twenty-two rules from each restating the
 * same list of exclusions.
 *
 * <p>A line that carries no wording at all is dropped rather than matched against, because a rule
 * that walked it would only ever match spaces.
 *
 * @param document the parsed document to read the wording of
 */
public record Wording(Document document) {

    /**
     * Gives every line the document writes wording on.
     *
     * @return the lines, in the order the document writes them, each masked down to its wording
     */
    public List<WordedLine> lines() {
        return new AuthorWording(this.document())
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
     * diagnostic columns. Legacy models without native ownership retain their source-only reading.
     *
     * @return the headings, the document title among them, in the order the document writes them
     */
    public List<WordedHeading> headings() {
        DocumentSource written = this.document().source();
        DocumentSource masked = new AuthorWording(this.document()).masked();
        List<Integer> positions = this.document().reading().headings()
            .map(headings -> headings.stream().map(ParsedHeading::position).toList())
            .orElseGet(() -> IntStream.rangeClosed(1, written.count()).boxed().toList());
        return positions.stream()
            .map(number -> WordedHeading.of(written.at(number), masked.at(number)))
            .flatMap(Optional::stream)
            .toList();
    }
}

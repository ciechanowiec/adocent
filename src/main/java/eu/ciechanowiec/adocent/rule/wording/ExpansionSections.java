package eu.ciechanowiec.adocent.rule.wording;

import eu.ciechanowiec.adocent.facts.Document;
import eu.ciechanowiec.adocent.facts.Section;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.facts.parse.ParsedHeading;
import java.util.List;
import java.util.stream.IntStream;

/**
 * Native section depths paired with their expanded occurrence positions.
 *
 * @param parsed the parsed document
 */
public record ExpansionSections(ParsedDocument parsed) {

    /**
     * Gives the offsets at which a top-level section starts.
     *
     * @return the expanded source boundaries
     */
    public List<Integer> offsets() {
        List<Section> sections = this.document().sections();
        List<ParsedHeading> headings = this.parsed().facts().headings();
        int title = headings.size() - sections.size();
        if (title < 0) {
            return List.of();
        }
        AcronymOccurrences occurrences = new AcronymOccurrences(this.parsed());
        return IntStream.range(0, sections.size()).filter(index -> sections.get(index).level() == 1)
            .mapToObj(index -> occurrences.offset(headings.get(index + title).position(), 1)).toList();
    }

    private Document document() {
        return this.parsed().document();
    }
}

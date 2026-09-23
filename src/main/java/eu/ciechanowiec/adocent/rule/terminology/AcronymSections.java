package eu.ciechanowiec.adocent.rule.terminology;

import eu.ciechanowiec.adocent.api.Document;
import eu.ciechanowiec.adocent.api.ParsedHeading;
import eu.ciechanowiec.adocent.api.Section;
import eu.ciechanowiec.adocent.rule.wording.AcronymOccurrences;
import java.util.List;
import java.util.stream.IntStream;

/**
 * Native section depths paired with their expanded occurrence positions.
 *
 * @param document the parsed document
 */
record AcronymSections(Document document) {

    List<Integer> offsets() {
        List<Section> sections = this.document().sections();
        List<ParsedHeading> headings = this.document().reading().headings().orElse(List.of());
        int title = headings.size() - sections.size();
        if (title < 0) {
            return List.of();
        }
        AcronymOccurrences occurrences = new AcronymOccurrences(this.document());
        return IntStream.range(0, sections.size()).filter(index -> sections.get(index).level() == 1)
            .mapToObj(index -> occurrences.offset(headings.get(index + title).position(), 1)).toList();
    }
}

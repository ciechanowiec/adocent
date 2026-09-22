package eu.ciechanowiec.adocent.rule.markup;

import eu.ciechanowiec.adocent.api.Document;
import eu.ciechanowiec.adocent.api.ParsedHeading;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Native section identifiers and the expanded positions of the headings that own them.
 *
 * @param headings ordered zero-based expanded heading positions
 * @param named    the native identifiers by heading position
 */
record SectionAnchors(List<Integer> headings, Map<Integer, Set<String>> named) {

    SectionAnchors {
        headings = List.copyOf(headings);
        named = Map.copyOf(named);
    }

    /**
     * Reads assessed native ownership without treating source scaffolding as a heading.
     *
     * @param document the parsed input
     * @return the retained section ownership
     */
    static SectionAnchors of(Document document) {
        List<ParsedHeading> headings = document.reading().headings().orElseGet(List::of);
        return new SectionAnchors(
            headings.stream().map(heading -> heading.position() - 1).toList(),
            headings.stream().collect(
                Collectors.toUnmodifiableMap(
                    heading -> heading.position() - 1,
                    heading -> heading.identifier().map(Set::of).orElseGet(Set::of)
                )
            )
        );
    }

    /**
     * Gives the identifiers of the current containing heading at an expanded position.
     *
     * @param position the zero-based expanded source position
     * @return the current heading's identifiers, empty in an unheaded preamble
     */
    Set<String> naming(int position) {
        int found = Collections.binarySearch(this.headings(), position);
        int above = found >= 0 ? found : -found - 2;
        return above >= 0 ? this.named().getOrDefault(this.headings().get(above), Set.of()) : Set.of();
    }
}

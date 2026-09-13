package eu.ciechanowiec.adocent.rule.structure;

import eu.ciechanowiec.adocent.api.Paragraph;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;

/**
 * The sibling paragraphs of one parsed list, with its introduction and local nesting depth.
 *
 * @param marker       the marker its siblings share
 * @param depth        the depth within the containing document, example, or table cell
 * @param introduction the meaningful source line immediately before the first item
 * @param items        the paragraphs written on the item lines
 */
record ListRun(String marker, int depth, Optional<StructureLine> introduction, List<Paragraph> items) {

    ListRun {
        items = List.copyOf(items);
    }

    @Override
    public List<Paragraph> items() {
        return List.copyOf(this.items);
    }

    /**
     * Appends a sibling without changing the run already read.
     *
     * @param paragraph the next sibling
     * @return the extended run
     */
    ListRun appended(Paragraph paragraph) {
        return new ListRun(
            this.marker(), this.depth(), this.introduction(),
            Stream.concat(this.items().stream(), Stream.of(paragraph)).toList()
        );
    }
}

package eu.ciechanowiec.adocent.rule.structure;

import eu.ciechanowiec.adocent.api.DocumentSource;
import java.util.List;
import java.util.Optional;
import java.util.stream.IntStream;

/**
 * Every heading of one document, in the order the document writes them.
 *
 * <p>A heading is a line opening with equals signs and holding something after them, written where
 * the document itself is written. The same line inside a table cell, an example block or a sidebar
 * is content of that block instead, so it is not a heading of the document and no rule about the
 * section tree reads it as one.
 *
 * @param lines  the lines of the document, in the order the document writes them
 * @param masked the same lines with everything that is not author-written wording blanked out
 */
record Headings(List<StructureLine> lines, DocumentSource masked) {

    Headings {
        lines = List.copyOf(lines);
    }

    @Override
    public List<StructureLine> lines() {
        return List.copyOf(this.lines);
    }

    /**
     * Gives every heading of the document.
     *
     * @return the headings, in the order the document writes them
     */
    List<Heading> all() {
        return IntStream.range(0, this.lines().size())
            .mapToObj(this::heading)
            .flatMap(Optional::stream)
            .toList();
    }

    private Optional<Heading> heading(int index) {
        StructureLine line = this.lines().get(index);
        return Optional.of(line)
            .filter(StructureLine::markup)
            .filter(written -> !written.nested())
            .flatMap(StructureLine::heading)
            .map(level -> new Heading(line, this.blanked(index), level, index));
    }

    private String blanked(int index) {
        return this.masked().at(index + 1).text();
    }
}

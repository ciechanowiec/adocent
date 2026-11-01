package eu.ciechanowiec.adocent.rule.structure;

import eu.ciechanowiec.adocent.document.TwoLineTitles;
import eu.ciechanowiec.adocent.facts.DocumentSource;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.IntStream;

/**
 * Every heading of one document, in the order the document writes them.
 *
 * <p>A heading is a line opening with equals signs and holding something after them, written where
 * the document itself is written. The same line inside a table cell, an example block or a sidebar
 * is content of that block instead, so it is not a heading of the document and no rule about the
 * section tree reads it as one. A title written on two lines is a heading as well, at the level its
 * underline stands for, as {@link TwoLineTitles} reads it.
 *
 * @param lines    the lines of the document, in the order the document writes them
 * @param masked   the same lines with everything that is not author-written wording blanked out
 * @param twoLines the level of each title written on two lines, under the number of its title line
 */
record Headings(List<StructureLine> lines, DocumentSource masked, Map<Integer, Integer> twoLines) {

    Headings {
        lines = List.copyOf(lines);
        twoLines = Map.copyOf(twoLines);
    }

    @Override
    public Map<Integer, Integer> twoLines() {
        return Map.copyOf(this.twoLines);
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
        Optional<Integer> underlined = Optional.ofNullable(this.twoLines().get(index + 1));
        return Optional.of(line)
            .filter(StructureLine::markup)
            .filter(StructureLine::topLevel)
            .flatMap(written -> underlined.isPresent() ? underlined : written.heading())
            .map(level -> new Heading(line, this.blanked(index), level, index, underlined.isPresent()));
    }

    private String blanked(int index) {
        return this.masked().at(index + 1).text();
    }
}

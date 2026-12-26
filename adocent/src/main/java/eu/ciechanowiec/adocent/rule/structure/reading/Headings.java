package eu.ciechanowiec.adocent.rule.structure.reading;

import eu.ciechanowiec.adocent.document.expansion.LevelOffset;
import eu.ciechanowiec.adocent.document.line.TwoLineTitles;
import eu.ciechanowiec.adocent.document.line.VerbatimRegions;
import eu.ciechanowiec.adocent.facts.DocumentSource;
import eu.ciechanowiec.adocent.facts.SourceLine;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.IntStream;

/**
 * Every heading of one document, in the order the document writes them.
 *
 * <p>A heading is a line opening with equals signs and holding something after them, written where
 * the document itself is written. The same line inside a table cell, an example block or a sidebar
 * is content of that block instead, so it is not a heading of the document and no rule about the
 * section tree reads it as one. A title written on two lines is a heading as well, at the level its
 * underline stands for, as {@link TwoLineTitles} reads it.
 * A heading stands at the level the level offset in force shifts it to, as {@link LevelOffset} reads
 * the offset.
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
        List<LevelOffset> offsets = this.offsets();
        return IntStream.range(0, this.lines().size())
            .mapToObj(index -> this.heading(index, offsets.get(index)))
            .flatMap(Optional::stream)
            .toList();
    }

    /*
     * The level offset in force at each line, read off the entries the document writes as its own
     * markup, those an include directive asking for an offset stands in for among them. An entry shown
     * inside a verbatim block sets nothing.
     */
    private List<LevelOffset> offsets() {
        List<SourceLine> written = this.lines().stream().map(StructureLine::written).toList();
        Set<Integer> shown = new VerbatimRegions(new DocumentSource(written)).lines();
        List<LevelOffset> found = new ArrayList<>(written.size());
        LevelOffset offset = LevelOffset.NONE;
        for (int index = 0; index < written.size(); index += 1) {
            found.add(offset);
            offset = shown.contains(index + 1) ? offset : offset.after(written.get(index).text());
        }
        return List.copyOf(found);
    }

    private Optional<Heading> heading(int index, LevelOffset offset) {
        StructureLine line = this.lines().get(index);
        Optional<Integer> underlined = Optional.ofNullable(this.twoLines().get(index + 1));
        return Optional.of(line)
            .filter(StructureLine::markup)
            .filter(StructureLine::topLevel)
            .flatMap(written -> underlined.isPresent() ? underlined : written.heading())
            .map(level -> level + offset.levels())
            .map(level -> new Heading(line, this.blanked(index), level, index, underlined.isPresent()));
    }

    private String blanked(int index) {
        return this.masked().at(index + 1).text();
    }
}

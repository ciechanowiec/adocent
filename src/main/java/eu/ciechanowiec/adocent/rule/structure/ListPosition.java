package eu.ciechanowiec.adocent.rule.structure;

import java.util.List;
import java.util.Optional;
import java.util.stream.IntStream;

/**
 * One list marker and the meaningful line that introduces it.
 *
 * @param lines the source context containing the marker
 * @param index the marker's zero-based position
 */
record ListPosition(List<StructureLine> lines, int index) {

    ListPosition {
        lines = List.copyOf(lines);
    }

    @Override
    public List<StructureLine> lines() {
        return List.copyOf(this.lines);
    }

    /**
     * Gives the line carrying the marker.
     *
     * @return the source line
     */
    StructureLine line() {
        return this.lines().get(this.index());
    }

    /**
     * Finds the preceding line without crossing a block boundary.
     *
     * @return the introduction, or nothing at the start of the context
     */
    Optional<StructureLine> above() {
        return IntStream.iterate(this.index() - 1, at -> at >= 0, at -> at - 1)
            .mapToObj(this.lines()::get)
            .dropWhile(ListPosition::silent)
            .findFirst()
            .filter(line -> line.nesting() == this.line().nesting())
            .filter(line -> line.heading().isEmpty());
    }

    private static boolean silent(StructureLine line) {
        String text = line.token();
        return text.isEmpty() || "+".equals(text) || text.startsWith("//")
            || text.matches("\\[.*]");
    }
}

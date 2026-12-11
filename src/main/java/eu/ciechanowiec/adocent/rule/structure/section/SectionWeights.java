package eu.ciechanowiec.adocent.rule.structure.section;

import eu.ciechanowiec.adocent.facts.Section;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.rule.structure.reading.Heading;
import eu.ciechanowiec.adocent.rule.structure.reading.LinePlace;
import eu.ciechanowiec.adocent.rule.structure.reading.ProseLine;
import eu.ciechanowiec.adocent.rule.structure.reading.StructuralWords;
import eu.ciechanowiec.adocent.rule.structure.reading.StructureLine;
import eu.ciechanowiec.adocent.rule.structure.reading.StructureReading;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * The words each section of one document holds, its subsections included.
 *
 * <p>A section holds everything from its heading to the heading of the next section that is not
 * nested inside it, so the weight of a section is the weight of its whole subtree rather than of the
 * body before its first subsection. Only prose is counted, as the section body length rule counts
 * it, so a code listing, a table and a comment weigh nothing.
 *
 * <p>The sections are the ones the document renders, so a section an include directive brings in is
 * weighed where it renders. A section whose heading cannot be placed on exactly one line of the
 * expanded sources has no weight, which happens when one file is included twice, and a rule asking
 * for that weight then judges nothing rather than guessing.
 *
 * @param weights the words of each section, keyed by where its heading was written
 */
record SectionWeights(Map<LinePlace, Long> weights) {

    private static final int UNPLACED = -1;

    SectionWeights {
        weights = Map.copyOf(weights);
    }

    @Override
    public Map<LinePlace, Long> weights() {
        return Map.copyOf(this.weights);
    }

    /**
     * Weighs every section of one document.
     *
     * @param parsed the parsed document to weigh
     * @return the weight of each section that can be placed
     */
    static SectionWeights of(ParsedDocument parsed) {
        StructureReading reading = new StructureReading(parsed);
        List<StructureLine> lines = reading.lines();
        Map<LinePlace, Integer> starts = starts(reading.headings());
        List<Section> ordered = parsed.document().sections();
        long[] running = running(lines);
        Map<LinePlace, Long> found = new HashMap<>();
        for (int at = 0; at < ordered.size(); at += 1) {
            LinePlace place = LinePlace.opening(ordered.get(at).span());
            Optional<Integer> start = Optional.ofNullable(starts.get(place));
            Optional<Integer> end = end(ordered, at, starts, lines.size());
            start.ifPresent(
                opened -> end.ifPresent(closed -> found.put(place, running[closed] - running[opened]))
            );
        }
        return new SectionWeights(found);
    }

    /**
     * Gives the words one section holds.
     *
     * @param section the section to weigh
     * @return the words of the section and of every section nested in it, or nothing when the
     *         heading of the section cannot be placed
     */
    Optional<Long> weight(Section section) {
        return Optional.ofNullable(this.weights().get(LinePlace.opening(section.span())));
    }

    /*
     * The index of the line each heading is written on, keyed by the file and the line in that file.
     * A place written more than once in the expanded sources is left out, because it cannot say
     * which of its occurrences a section stands at.
     */
    private static Map<LinePlace, Integer> starts(Collection<Heading> headings) {
        Map<LinePlace, List<Integer>> grouped = headings.stream().collect(
            Collectors.groupingBy(
                heading -> LinePlace.of(heading.line().written()),
                Collectors.mapping(Heading::index, Collectors.toList())
            )
        );
        return grouped.entrySet().stream()
            .filter(entry -> entry.getValue().size() == 1)
            .collect(Collectors.toUnmodifiableMap(Map.Entry::getKey, entry -> entry.getValue().getFirst()));
    }

    /*
     * The sections are listed in the order the document writes them, each followed by the sections
     * nested in it, so a section ends where the first later section of its level or a shallower one
     * starts, or with the document. A later section whose heading cannot be placed leaves the end
     * unknown, rather than letting the section run on to a section after it.
     */
    private static Optional<Integer> end(List<Section> ordered, int at, Map<LinePlace, Integer> starts, int size) {
        int level = ordered.get(at).level();
        Stream<Integer> later = ordered.subList(at + 1, ordered.size()).stream()
            .filter(section -> section.level() <= level)
            .map(section -> starts.getOrDefault(LinePlace.opening(section.span()), UNPLACED));
        return Stream.concat(later, Stream.of(size)).findFirst().filter(end -> end != UNPLACED);
    }

    /*
     * The prose words written before each line, followed by the words of the whole document, so the
     * words of any run of lines are one subtraction.
     */
    private static long[] running(List<StructureLine> lines) {
        long[] words = lines.stream().mapToLong(SectionWeights::words).toArray();
        long[] running = new long[words.length + 1];
        for (int index = 0; index < words.length; index += 1) {
            running[index + 1] = running[index] + words[index];
        }
        return running;
    }

    private static long words(StructureLine line) {
        return new ProseLine(line).prose() ? new StructuralWords(line.wording()).count() : 0;
    }
}

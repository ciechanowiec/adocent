package eu.ciechanowiec.adocent.rule.structure;

import eu.ciechanowiec.adocent.api.Document;
import eu.ciechanowiec.adocent.api.Paragraph;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Deque;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

/**
 * Sibling items grouped from source order, but only where the parser actually opened items.
 *
 * <p>Examples and table cells have independent list contexts. A continuation stays with its parent,
 * while an unattached paragraph closes the preceding list. These boundaries are shared by the
 * fragment and numbering checks so the two cannot disagree about which items are siblings.
 *
 * @param document the document whose parsed paragraphs and source lines are combined
 */
record ListRuns(Document document) {

    /**
     * Gives every list run outside literal blocks and bibliography entries.
     *
     * @return the independent sibling groups
     */
    List<ListRun> all() {
        Map<LinePlace, Paragraph> headers = this.headers();
        Set<LinePlace> plain = this.document().body().paragraphs().stream()
            .filter(paragraph -> paragraph.listItem().isEmpty())
            .map(paragraph -> LinePlace.opening(paragraph.span()))
            .collect(Collectors.toUnmodifiableSet());
        return new StructureReading(this.document()).readings().stream()
            .flatMap(lines -> walked(lines, headers, plain).stream())
            .toList();
    }

    private Map<LinePlace, Paragraph> headers() {
        return this.document().body().paragraphs().stream()
            .filter(ListRuns::header)
            .collect(
                Collectors.toUnmodifiableMap(
                    paragraph -> LinePlace.opening(paragraph.span()), paragraph -> paragraph,
                    (first, _) -> first
                )
            );
    }

    private static boolean header(Paragraph paragraph) {
        return paragraph.listItem()
            .filter(item -> LinePlace.opening(item.span()).equals(LinePlace.opening(paragraph.span())))
            .isPresent();
    }

    private static List<ListRun> walked(
        List<StructureLine> lines, Map<LinePlace, Paragraph> headers, Set<LinePlace> plain
    ) {
        Collection<ListRun> found = new ArrayList<>();
        ListParagraphs paragraphs = new ListParagraphs(headers, plain);
        Deque<Deque<ListRun>> contexts = new ArrayDeque<>();
        int base = lines.isEmpty() ? 0 : lines.getFirst().nesting();
        contexts.push(new ArrayDeque<>());
        IntStream.range(0, lines.size()).mapToObj(at -> new ListPosition(lines, at)).forEach(
            position -> {
                StructureLine line = position.line();
                resized(contexts, found, Math.max(0, line.nesting() - base));
                if (line.markup()) {
                    read(position, paragraphs, contexts.getFirst(), found);
                }
            }
        );
        while (!contexts.isEmpty()) {
            closed(contexts.pop(), found);
        }
        return List.copyOf(found);
    }

    private static void resized(
        Deque<Deque<ListRun>> contexts, Collection<ListRun> found, int nesting
    ) {
        while (contexts.size() > nesting + 1) {
            closed(contexts.pop(), found);
        }
        descended(contexts, nesting);
    }

    private static void descended(Deque<Deque<ListRun>> contexts, int nesting) {
        while (contexts.size() < nesting + 1) {
            contexts.push(new ArrayDeque<>());
        }
    }

    private static void read(
        ListPosition position, ListParagraphs paragraphs, Deque<ListRun> open, Collection<ListRun> found
    ) {
        StructureLine line = position.line();
        Optional<Paragraph> paragraph = Optional.ofNullable(paragraphs.headers().get(LinePlace.of(line.written())));
        Optional<String> marker = new ListMarker(line).written();
        if (paragraph.isPresent() && marker.isPresent()) {
            counted(position, paragraph.orElseThrow(), open, found);
        } else if (line.heading().isPresent() || paragraphs.plain().contains(LinePlace.of(line.written()))) {
            closed(open, found);
        }
    }

    private static void counted(
        ListPosition position, Paragraph paragraph, Deque<ListRun> open, Collection<ListRun> found
    ) {
        String marker = new ListMarker(position.line()).written().orElseThrow();
        if (open.stream().anyMatch(run -> run.marker().equals(marker))) {
            while (!open.getFirst().marker().equals(marker)) {
                found.add(open.pop());
            }
            open.push(open.pop().appended(paragraph));
        } else {
            open.push(new ListRun(marker, open.size() + 1, position.above(), List.of(paragraph)));
        }
    }

    private static void closed(Deque<ListRun> open, Collection<ListRun> found) {
        while (!open.isEmpty()) {
            found.add(open.pop());
        }
    }

    private record ListParagraphs(Map<LinePlace, Paragraph> headers, Set<LinePlace> plain) {

        ListParagraphs {
            headers = Map.copyOf(headers);
            plain = Set.copyOf(plain);
        }

        @Override
        public Map<LinePlace, Paragraph> headers() {
            return Map.copyOf(this.headers);
        }

        @Override
        public Set<LinePlace> plain() {
            return Set.copyOf(this.plain);
        }
    }
}

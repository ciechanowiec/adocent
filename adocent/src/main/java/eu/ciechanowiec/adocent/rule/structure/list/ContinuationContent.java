package eu.ciechanowiec.adocent.rule.structure.list;

import eu.ciechanowiec.adocent.document.wording.AuthorWording;
import eu.ciechanowiec.adocent.facts.Document;
import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.facts.SourceLine;
import eu.ciechanowiec.adocent.facts.message.StructureListMessage;
import eu.ciechanowiec.adocent.facts.parse.ListGroup;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import eu.ciechanowiec.adocent.rule.structure.reading.StructureLine;
import eu.ciechanowiec.adocent.rule.structure.reading.StructureReading;
import eu.ciechanowiec.adocent.rule.structure.reading.SwallowedMarkup;
import eu.ciechanowiec.adocent.wording.WordingCatalog;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.IntStream;
import java.util.stream.Stream;

/**
 * Rejects a deeper list item detached from the continuation paragraph above it.
 *
 * <p>A deeper list following continuation prose requires an extra plus line. Without it the
 * renderer can swallow the deeper markers, while a separating blank line permits native nesting.
 * Both forms retain the same source-notation requirement.
 *
 * <p>The same source notation is required when a separating blank line lets the renderer build
 * the nested list. Native direct-child ownership establishes that case independently of swallowed
 * marker recognition.
 */
record ContinuationContent() implements BuiltInCheck {

    private static final String CONTINUATION = "+";

    @Override
    public RuleId id() {
        return StructureReading.rule("ContinuationContent");
    }

    @Override
    public List<Finding> findings(ParsedDocument parsed) {
        Document document = parsed.document();
        String message = WordingCatalog.carried().text(StructureListMessage.CONTINUATION_CONTENT, document.language());
        Set<Integer> excluded = new AuthorWording(parsed).excluded();
        Stream<Finding> nativeChildren = new ListRuns(parsed).all().stream().filter(ListGroup::afterContinuation)
            .filter(group -> !closingPlus(document, group.position(), excluded))
            .map(group -> Finding.at(group.items().getFirst().item(), message));
        return Stream.concat(
            new StructureReading(parsed).parsedLists((lines, swallowed) -> over(lines, swallowed, message)).stream(),
            nativeChildren
        ).distinct().toList();
    }

    private static boolean closingPlus(Document document, int position, Set<Integer> excluded) {
        return IntStream.iterate(position - 1, index -> index > 0, index -> index - 1)
            .filter(index -> !excluded.contains(index)).mapToObj(document.source()::at)
            .map(SourceLine::text).map(String::strip).filter(text -> !text.isEmpty()).findFirst()
            .filter(CONTINUATION::equals).isPresent();
    }

    /*
     * One reading of one document, which is the document itself as readily as a cell of a table in
     * it. A deeper list is reported only where the parse shows the renderer swallowed its marker,
     * which is what tells a list the renderer refused from one it nested correctly.
     */
    private static List<Finding> over(List<StructureLine> lines, SwallowedMarkup swallowed, String message) {
        return IntStream.range(0, lines.size())
            .mapToObj(at -> finding(lines, at, swallowed, message))
            .flatMap(Optional::stream)
            .toList();
    }

    private static Optional<Finding> finding(
        List<StructureLine> lines, int at, SwallowedMarkup swallowed, String message
    ) {
        return Optional.of(lines.get(at))
            .filter(StructureLine::markup)
            .filter(swallowed::swallowed)
            .flatMap(line -> new ListMarker(line).rank())
            .flatMap(child -> detached(lines, at, child, message));
    }

    private static Optional<Finding> detached(List<StructureLine> lines, int at, int child, String message) {
        return attachment(lines, at)
            .flatMap(plus -> parent(lines, plus))
            .filter(parent -> child > parent)
            .map(_ -> Finding.at(lines.get(at).written(), message));
    }

    /*
     * The continuation marker the paragraph above the swallowed line is attached with, if it is
     * attached at all. The walk up that paragraph ends at the first line that settles where the
     * paragraph begins: the marker itself, or anything a list may open under. Only the first of the
     * two attaches the paragraph to an item, and a paragraph attached to none swallowed the line for
     * a reason another rule of the group owns.
     */
    private static Optional<Integer> attachment(List<StructureLine> lines, int at) {
        return IntStream.iterate(at - 1, index -> index >= 0, index -> index - 1)
            .boxed()
            .filter(index -> decisive(lines.get(index)))
            .findFirst()
            .filter(index -> attached(lines.get(index)));
    }

    private static boolean decisive(StructureLine line) {
        return attached(line) || new ListBoundary(line).reached();
    }

    private static boolean attached(StructureLine line) {
        return CONTINUATION.equals(line.token());
    }

    private static Optional<Integer> parent(List<StructureLine> lines, int plus) {
        return new LinesAbove(lines).from(plus - 1).stream()
            .filter(above -> !above.token().isEmpty())
            .filter(above -> !CONTINUATION.equals(above.token()))
            .takeWhile(above -> above.heading().isEmpty())
            .map(above -> new ListMarker(above).rank())
            .flatMap(Optional::stream)
            .findFirst();
    }
}

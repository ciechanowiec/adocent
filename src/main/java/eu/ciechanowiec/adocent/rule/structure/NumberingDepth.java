package eu.ciechanowiec.adocent.rule.structure;

import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.ListGroup;
import eu.ciechanowiec.adocent.facts.ListMember;
import eu.ciechanowiec.adocent.facts.ParsedDocument;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.facts.SourceSpan;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;

/**
 * Requires one dot per actual native level, within seven ordered levels.
 */
record NumberingDepth() implements BuiltInCheck {

    private static final int DEPTH = 7;

    private static final String DOTS = "\\.+";

    @Override
    public RuleId id() {
        return StructureReading.rule("NumberingDepth");
    }

    @Override
    public List<Finding> findings(ParsedDocument parsed) {
        List<Finding> nativeItems = new ListRuns(parsed).all().stream()
            .flatMap(group -> group.items().stream().flatMap(item -> finding(group, item).stream())).distinct()
            .toList();
        Stream<Finding> raw = new StructureReading(parsed).readings().stream().flatMap(List::stream)
            .filter(StructureLine::markup).flatMap(line -> raw(line).stream())
            .filter(finding -> nativeItems.stream().noneMatch(item -> sameOpening(item.span(), finding.span())));
        return Stream.concat(nativeItems.stream(), raw).distinct().toList();
    }

    private static boolean sameOpening(SourceSpan first, SourceSpan second) {
        return first.path().equals(second.path()) && first.startLine() == second.startLine()
            && first.startColumn() == second.startColumn();
    }

    private static Optional<Finding> raw(StructureLine line) {
        return new ListMarker(line).written().flatMap(
            marker -> notation(marker).map(
                text -> {
                    int column = line.written().text().length() - line.written().text().stripLeading().length() + 1;
                    SourceSpan span = new SourceSpan(
                        line.written().path(), line.written().number(), column,
                        line.written().number(), line.written().text().length()
                    );
                    return new Finding(span, text, Optional.empty());
                }
            )
        );
    }

    private static Optional<Finding> finding(ListGroup group, ListMember member) {
        String marker = member.item().marker();
        Optional<String> message = message(group, marker);
        return message.map(text -> Finding.at(member.item(), text));
    }

    private static Optional<String> message(ListGroup group, String marker) {
        return notation(marker).or(
            () -> group.depth() > DEPTH
                ? Optional.of("Ordered list exceeds the maximum of seven levels")
                : Optional.of(marker).filter(written -> written.length() != group.depth())
                    .map(
                        written -> "List nesting level %d requires marker '%s', not '%s'"
                            .formatted(group.depth(), ".".repeat(group.depth()), written)
                    )
        );
    }

    private static Optional<String> notation(String marker) {
        if (marker.matches(DOTS)) {
            return Optional.of(marker).filter(dots -> dots.length() > DEPTH)
                .map(
                    dots -> "Ordered list marker has %d dots; at most seven ordered levels are permitted".formatted(
                        dots.length()
                    )
                );
        }
        return Optional.of(
            marker.matches("[*-]+")
                ? "Unordered lists are prohibited; use one dot per ordered nesting level"
                : "Explicit list numbers and letters are prohibited; use one dot per nesting level"
        );
    }
}

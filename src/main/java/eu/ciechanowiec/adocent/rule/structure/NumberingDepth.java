package eu.ciechanowiec.adocent.rule.structure;

import eu.ciechanowiec.adocent.api.Document;
import eu.ciechanowiec.adocent.api.Finding;
import eu.ciechanowiec.adocent.api.RuleId;
import eu.ciechanowiec.adocent.api.SourceSpan;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Requires one through seven ordered levels, with one dot per nesting level.
 *
 * <p>Raw markers expose prohibited notation, including markers the renderer swallowed into prose.
 * Parsed sibling groups establish actual nesting, so a marker cannot skip a level or use fewer dots
 * than its position requires. The two readings report at most one finding on an item.
 */
record NumberingDepth() implements BuiltInCheck {

    private static final int DEPTH = 7;

    @Override
    public RuleId id() {
        return StructureReading.rule("NumberingDepth");
    }

    @Override
    public List<Finding> findings(Document document) {
        Map<SourceSpan, Finding> found = new LinkedHashMap<>();
        new StructureReading(document).readings().stream()
            .flatMap(List::stream)
            .filter(StructureLine::markup)
            .map(NumberingDepth::finding)
            .flatMap(Optional::stream)
            .forEach(finding -> found.put(finding.span(), finding));
        new ListRuns(document).all().stream()
            .filter(run -> !run.marker().equals(expected(run.depth())))
            .flatMap(
                run -> run.items().stream().map(
                    item -> Finding.at(
                        item, "List nesting level %d requires marker '%s', not '%s'".formatted(
                            run.depth(), expected(run.depth()), run.marker()
                        )
                    )
                )
            )
            .filter(
                finding -> found.keySet().stream().noneMatch(
                    span -> LinePlace.opening(span).equals(LinePlace.opening(finding.span()))
                )
            )
            .forEach(finding -> found.put(finding.span(), finding));
        return List.copyOf(found.values());
    }

    private static String expected(int depth) {
        return ".".repeat(depth);
    }

    private static Optional<Finding> finding(StructureLine line) {
        ListMarker marker = new ListMarker(line);
        return marker.ordered()
            .filter(dots -> dots.length() > DEPTH)
            .map(
                dots -> Finding.at(
                    line.written(),
                    "Ordered list marker has %d dots; at most seven ordered levels are permitted"
                        .formatted(dots.length())
                )
            )
            .or(
                () -> marker.unordered()
                    .map(
                        _ -> Finding.at(
                            line.written(), "Unordered lists are prohibited; use one dot per ordered nesting level"
                        )
                    )
            )
            .or(
                () -> marker.explicit().map(
                    _ -> Finding.at(
                        line.written(),
                        "Explicit list numbers and letters are prohibited; use one dot per nesting level"
                    )
                )
            );
    }
}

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
 * Rejects a list marker written below the six-level ladder of the writing guideline.
 *
 * <p>The ladder is four ordered levels written with dots and two unordered levels written with
 * asterisks, and nothing nests below the second asterisk level. Material that seems to need a
 * seventh level is restructured instead: the top of the subtree becomes a subsection, or the levels
 * that carry no real hierarchy are flattened.
 */
record NumberingDepth() implements BuiltInCheck {

    private static final int DOTS = 4;

    private static final int STARS = 2;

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
        return depth <= DOTS ? ".".repeat(depth) : "*".repeat(depth - DOTS);
    }

    private static Optional<Finding> finding(StructureLine line) {
        ListMarker marker = new ListMarker(line);
        return marker.ordered()
            .filter(dots -> dots.length() > DOTS)
            .map(
                dots -> raised(
                    line, "Ordered list nested %d levels, beyond the dot ladder limit "
                        + "of `....`", dots.length()
                )
            )
            .or(
                () -> marker.unordered()
                    .filter(stars -> stars.length() > STARS)
                    .map(
                        stars -> raised(
                            line, "Unordered list nested %d levels, beyond the star "
                                + "ladder limit of `**`", stars.length()
                        )
                    )
            );
    }

    private static Finding raised(StructureLine line, String message, int levels) {
        return Finding.at(line.written(), message.formatted(levels));
    }
}

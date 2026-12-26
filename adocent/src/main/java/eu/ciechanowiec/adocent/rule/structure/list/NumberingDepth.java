package eu.ciechanowiec.adocent.rule.structure.list;

import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.facts.SourceSpan;
import eu.ciechanowiec.adocent.facts.message.StructureListMessage;
import eu.ciechanowiec.adocent.facts.parse.ListGroup;
import eu.ciechanowiec.adocent.facts.parse.ListMember;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import eu.ciechanowiec.adocent.rule.structure.reading.StructureLine;
import eu.ciechanowiec.adocent.rule.structure.reading.StructureReading;
import eu.ciechanowiec.adocent.wording.WordingCatalog;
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
        Language language = parsed.document().language();
        List<Finding> nativeItems = new ListRuns(parsed).all().stream()
            .flatMap(group -> group.items().stream().flatMap(item -> finding(group, item, language).stream()))
            .distinct().toList();
        Stream<Finding> raw = new StructureReading(parsed).readings().stream().flatMap(List::stream)
            .filter(StructureLine::markup).flatMap(line -> raw(line, language).stream())
            .filter(finding -> nativeItems.stream().noneMatch(item -> sameOpening(item.span(), finding.span())));
        return Stream.concat(nativeItems.stream(), raw).distinct().toList();
    }

    private static boolean sameOpening(SourceSpan first, SourceSpan second) {
        return first.path().equals(second.path()) && first.startLine() == second.startLine()
            && first.startColumn() == second.startColumn();
    }

    private static Optional<Finding> raw(StructureLine line, Language language) {
        return new ListMarker(line).written().flatMap(
            marker -> notation(marker, language).map(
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

    private static Optional<Finding> finding(ListGroup group, ListMember member, Language language) {
        String marker = member.item().marker();
        Optional<String> message = message(group, marker, language);
        return message.map(text -> Finding.at(member.item(), text));
    }

    private static Optional<String> message(ListGroup group, String marker, Language language) {
        WordingCatalog said = WordingCatalog.carried();
        return notation(marker, language).or(
            () -> group.depth() > DEPTH
                ? Optional.of(said.text(StructureListMessage.DEPTH_EXCEEDED, language))
                : Optional.of(marker).filter(written -> written.length() != group.depth())
                    .map(
                        written -> said.formatted(
                            StructureListMessage.LEVEL_MARKER, language, group.depth(), ".".repeat(group.depth()),
                            written
                        )
                    )
        );
    }

    private static Optional<String> notation(String marker, Language language) {
        WordingCatalog said = WordingCatalog.carried();
        if (marker.matches(DOTS)) {
            return Optional.of(marker).filter(dots -> dots.length() > DEPTH)
                .map(dots -> said.formatted(StructureListMessage.MARKER_DOTS, language, dots.length()));
        }
        return Optional.of(
            said.text(
                marker.matches("[*-]+") ? StructureListMessage.UNORDERED : StructureListMessage.EXPLICIT_NUMBER,
                language
            )
        );
    }
}

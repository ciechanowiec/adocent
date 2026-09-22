package eu.ciechanowiec.adocent.rule.structure;

import eu.ciechanowiec.adocent.api.Document;
import eu.ciechanowiec.adocent.api.Finding;
import eu.ciechanowiec.adocent.api.ParsedHeading;
import eu.ciechanowiec.adocent.api.RuleId;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import java.util.List;
import java.util.Optional;
import java.util.stream.IntStream;

/**
 * Rejects a heading repeating the content and the level of an earlier heading.
 *
 * <p>Two headings of the same level and the same content give a reader two names for two different
 * places, so a table of contents and a cross-reference stop telling them apart. The first heading
 * keeps the name and every match after it receives a finding, because the first one is the one a
 * reader already learned.
 */
record DuplicateHeading() implements BuiltInCheck {

    @Override
    public RuleId id() {
        return StructureReading.rule("DuplicateHeading");
    }

    @Override
    public List<Finding> findings(Document document) {
        List<Heading> headings = new StructureReading(document).actualHeadings();
        List<HeadingDisplay> displays = headings.stream().map(heading -> display(heading, document)).toList();
        return IntStream.range(0, headings.size())
            .filter(
                at -> IntStream.range(0, at).anyMatch(
                    earlier -> headings.get(at).level() == headings.get(earlier).level()
                        && displays.get(at).sameWording(displays.get(earlier))
                )
            )
            .mapToObj(at -> finding(headings.get(at), displays.get(at).visible())).toList();
    }

    private static HeadingDisplay display(Heading heading, Document document) {
        return new HeadingDisplay(
            document.reading().headings().stream().flatMap(List::stream)
                .filter(parsed -> parsed.position() == heading.index() + 1).map(ParsedHeading::rendered).findFirst()
                .orElseGet(() -> new HeadingWording(heading.written(), document.reading().attributes()).normalized())
        );
    }

    private static Finding finding(Heading heading, String content) {
        return new Finding(
            heading.line().span(heading.column(), heading.endColumn()),
            "Heading repeats the content and the level of an earlier heading: %s".formatted(
                content
            ),
            Optional.empty()
        );
    }
}

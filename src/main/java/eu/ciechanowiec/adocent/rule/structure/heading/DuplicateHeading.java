package eu.ciechanowiec.adocent.rule.structure.heading;

import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.facts.message.StructureHeadingMessage;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.facts.parse.ParsedHeading;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import eu.ciechanowiec.adocent.rule.structure.reading.Heading;
import eu.ciechanowiec.adocent.rule.structure.reading.StructureReading;
import eu.ciechanowiec.adocent.wording.WordingCatalog;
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
    public List<Finding> findings(ParsedDocument parsed) {
        List<Heading> headings = new StructureReading(parsed).actualHeadings();
        List<HeadingDisplay> displays = headings.stream().map(heading -> display(heading, parsed)).toList();
        return IntStream.range(0, headings.size())
            .filter(
                at -> IntStream.range(0, at).anyMatch(
                    earlier -> headings.get(at).level() == headings.get(earlier).level()
                        && displays.get(at).sameWording(displays.get(earlier))
                )
            ).mapToObj(at -> finding(headings.get(at), displays.get(at).visible(), parsed.document().language()))
            .toList();
    }

    /*
     * Every heading compared here is an actual heading, which the native tree owns, so its native
     * rendering is always there to be read.
     */
    private static HeadingDisplay display(Heading heading, ParsedDocument parsed) {
        return new HeadingDisplay(
            parsed.facts().headings().stream()
                .filter(read -> read.position() == heading.index() + 1).map(ParsedHeading::rendered).findFirst()
                .orElseThrow()
        );
    }

    private static Finding finding(Heading heading, String content, Language language) {
        return new Finding(
            heading.line().span(heading.column(), heading.endColumn()),
            WordingCatalog.carried().formatted(StructureHeadingMessage.DUPLICATE_HEADING, language, content),
            Optional.empty()
        );
    }
}

package eu.ciechanowiec.adocent.rule.structure.section;

import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.facts.message.StructureHeadingMessage;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import eu.ciechanowiec.adocent.rule.structure.reading.Heading;
import eu.ciechanowiec.adocent.rule.structure.reading.StructureReading;
import eu.ciechanowiec.adocent.wording.WordingCatalog;
import java.util.List;
import java.util.Optional;
import java.util.stream.IntStream;

/**
 * Rejects a section holding exactly one subsection.
 *
 * <p>A section has zero subsections or two or more. A lone subsection either means that its content
 * belongs in the prose of its parent or that a sibling of it is missing, so the finding is reported
 * at the lone subsection rather than at the parent that holds it.
 */
record LoneSubsection() implements BuiltInCheck {

    private static final int ONE = 1;

    @Override
    public RuleId id() {
        return StructureReading.rule("LoneSubsection");
    }

    @Override
    public List<Finding> findings(ParsedDocument parsed) {
        List<Heading> sections = new StructureReading(parsed).sections();
        return IntStream.range(0, sections.size())
            .mapToObj(at -> lone(sections, at))
            .flatMap(Optional::stream)
            .map(heading -> finding(heading, parsed.document().language()))
            .toList();
    }

    private static Optional<Heading> lone(List<Heading> sections, int parent) {
        List<Heading> children = children(sections, parent);
        return Optional.of(children).filter(found -> found.size() == ONE).map(List::getFirst);
    }

    private static List<Heading> children(List<Heading> sections, int parent) {
        int level = sections.get(parent).level();
        return sections.subList(parent + 1, sections.size()).stream()
            .takeWhile(deeper -> deeper.level() > level)
            .filter(deeper -> deeper.level() == level + 1)
            .toList();
    }

    private static Finding finding(Heading heading, Language language) {
        return Finding.at(
            heading.line().written(), WordingCatalog.carried().text(StructureHeadingMessage.LONE_SUBSECTION, language)
        );
    }
}

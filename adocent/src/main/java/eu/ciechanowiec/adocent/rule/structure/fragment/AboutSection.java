package eu.ciechanowiec.adocent.rule.structure.fragment;

import eu.ciechanowiec.adocent.config.EffectiveConfiguration;
import eu.ciechanowiec.adocent.document.bibliography.SourcesSection;
import eu.ciechanowiec.adocent.facts.Document;
import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.facts.SourceLine;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import eu.ciechanowiec.adocent.rule.structure.reading.Heading;
import eu.ciechanowiec.adocent.rule.structure.reading.StructureReading;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;

/**
 * Rejects a document that does not close with the required section about the document.
 *
 * <p>The section tells a reader what the document is written in and how to build it, so it closes
 * the document and there is one of it. What may still follow it is the bibliography, which the
 * writing guideline puts last of all the sections, so the section this rule looks for is the last
 * one a document writes other than the sources it rests on. It is found by its heading rather than
 * by its position, so a section carrying that heading anywhere but at the end is reported where it
 * stands, while a document carrying the heading nowhere is reported at its end, where the section
 * was due.
 *
 * @param configuration the effective configuration of the run, which carries the fragment
 */
record AboutSection(EffectiveConfiguration configuration) implements BuiltInCheck {

    private static final String KEY = "about";

    private static final int LEVEL = 2;

    private static final int ONE = 1;

    /*
     * A line number no line of a document carries, which stands for a document writing no
     * bibliography at all and therefore leaving every section of it in the reading.
     */
    private static final int ABSENT = -1;

    @Override
    public RuleId id() {
        return StructureReading.rule("AboutSection");
    }

    @Override
    public List<Finding> findings(ParsedDocument parsed) {
        Document document = parsed.document();
        List<String> fragment = new FragmentLines(this.configuration()).of(KEY);
        StructureReading reading = new StructureReading(parsed);
        FragmentBlock block = new FragmentBlock(document.source(), fragment);
        SourcesSection bibliography = new SourcesSection(parsed);
        return fragment.isEmpty() ? List.of() : raised(reading, block, bibliography, document.language());
    }

    /*
     * The bibliography stands below this section and above the HTML footer, so the section that
     * closes a document listing its sources is the bibliography rather than this one. Leaving the
     * bibliography heading out of the reading is what lets both sections be last, each of what it
     * is last of, without either rule reporting the other's section.
     */
    private static List<Finding> raised(
        StructureReading reading, FragmentBlock block, SourcesSection bibliography, Language language
    ) {
        int sources = bibliography.heading().map(SourceLine::number).orElse(ABSENT);
        List<Heading> sections = reading.headings().stream()
            .filter(heading -> heading.level() == LEVEL)
            .filter(heading -> heading.line().written().number() != sources)
            .toList();
        List<Heading> written = sections.stream()
            .filter(
                heading -> heading.line().written().text().stripTrailing()
                    .equals(block.lines().getFirst())
            ).toList();
        RequiredFragment required = new RequiredFragment(block, KEY, language);
        return written.isEmpty()
            ? List.of(required.missing(block.last()))
            : reported(written, closing(sections, written), required, block);
    }

    private static Optional<Heading> closing(List<Heading> sections, List<Heading> written) {
        return Optional.of(sections).filter(all -> !all.isEmpty())
            .map(List::getLast)
            .filter(written::contains);
    }

    private static List<Finding> reported(
        Collection<Heading> written, Optional<Heading> closing, RequiredFragment required,
        FragmentBlock block
    ) {
        Stream<Finding> displaced = written.stream()
            .filter(heading -> closing.filter(heading::equals).isEmpty())
            .map(
                heading -> written.size() > ONE
                    ? required.repeated(heading.line().written())
                    : required.misplaced(heading.line().written())
            );
        Stream<Finding> changes = closing.stream()
            .flatMap(heading -> required.changes(heading.index(), block.last()).stream());
        return Stream.concat(displaced, changes).toList();
    }
}

package eu.ciechanowiec.adocent.rule.citation;

import eu.ciechanowiec.adocent.config.EffectiveConfiguration;
import eu.ciechanowiec.adocent.document.BibliographyItem;
import eu.ciechanowiec.adocent.document.BibliographyItems;
import eu.ciechanowiec.adocent.document.SourcesSection;
import eu.ciechanowiec.adocent.facts.CitationBibliographyMessage;
import eu.ciechanowiec.adocent.facts.DocumentElement;
import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.MarkerWording;
import eu.ciechanowiec.adocent.facts.ParsedDocument;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.facts.SourceLine;
import eu.ciechanowiec.adocent.facts.SourceSpan;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import eu.ciechanowiec.adocent.wording.WordingCatalog;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;

/**
 * Rejects a bibliography written outside the anchor, label, and field form.
 *
 * <p>The bibliography is the identity of every source the document rests on, and the form it is
 * written in is what makes that identity readable and resolvable. The native AsciiDoc bibliography
 * renders an entry as a bracketed identifier and drops the reference label, so it is refused in
 * favor of an ordinary section marked with an anchor, whose entries are ordinary list items.
 *
 * <p>The rule reads the markup rather than the parsed tree, because most of what it objects to does
 * not survive parsing: an anchor with no heading under it is nothing, and a stray line inside the
 * section becomes a paragraph like any other.
 *
 * <p>The bibliography stands directly before the section about the document, which closes the
 * document. That section is found by the heading its configured fragment opens with, so a
 * configuration that blanks the fragment out leaves the bibliography to close the document itself.
 *
 * @param configuration the effective configuration of the run, which carries the fragments
 */
record BibliographyFormat(EffectiveConfiguration configuration) implements BuiltInCheck {

    private static final WordingCatalog WORDING = WordingCatalog.carried();

    private static final String ABOUT = "about";

    private static final Pattern LEVEL = Pattern.compile("^=+\\s+");

    @Override
    public RuleId id() {
        return CitationReading.rule("BibliographyFormat");
    }

    @Override
    public List<Finding> findings(ParsedDocument parsed) {
        BibliographySection section = new BibliographySection(parsed);
        Language language = parsed.document().language();
        String title = WORDING.text(MarkerWording.SOURCES, language);
        Optional<String> about = this.configuration().fragment(ABOUT)
            .filter(text -> !text.isBlank())
            .flatMap(text -> text.lines().findFirst())
            .map(String::stripTrailing);
        return Stream.of(
            section.forbidden().stream().map(line -> refused(line, language)),
            section.unmarked().stream().map(line -> unmarked(line, title, language)),
            marked(section, title, language),
            placed(section, about, language),
            section.foreign().stream().map(
                line -> Finding.at(line, WORDING.text(CitationBibliographyMessage.FOREIGN_LINE, language))
            ),
            entries(parsed, language),
            new SourceRecordForm(parsed).findings().stream()
        ).flatMap(found -> found)
            .toList();
    }

    private static Finding refused(DocumentElement line, Language language) {
        return Finding.at(
            line, WORDING.formatted(CitationBibliographyMessage.NATIVE_BIBLIOGRAPHY, language, SourcesSection.ANCHOR)
        );
    }

    /*
     * The anchor names the section under it, so an anchor with nothing under it names nothing, and
     * an anchor separated from its heading names whatever came between them instead.
     */
    private static Stream<Finding> marked(BibliographySection section, String title, Language language) {
        return section.anchor()
            .stream()
            .flatMap(
                anchor -> section.heading().isEmpty()
                    ? Stream.of(Finding.at(anchor, WORDING.text(CitationBibliographyMessage.HEADLESS_ANCHOR, language)))
                    : titled(section, anchor, title, language)
            );
    }

    private static Finding unmarked(DocumentElement line, String title, Language language) {
        return Finding.at(line, WORDING.formatted(CitationBibliographyMessage.UNMARKED_SECTION, language, title));
    }

    private static Stream<Finding> titled(
        BibliographySection section, SourceLine anchor, String title, Language language
    ) {
        SourceLine heading = section.heading().orElse(anchor);
        String written = BibliographySection.title(heading).orElse("");
        return Stream.concat(
            section.detached().isEmpty()
                ? Stream.empty()
                : Stream.of(Finding.at(anchor, WORDING.text(CitationBibliographyMessage.DETACHED_ANCHOR, language))),
            title.equals(written)
                ? Stream.empty()
                : Stream.of(
                    Finding.at(
                        heading, WORDING.formatted(CitationBibliographyMessage.SECTION_TITLE, language, written, title)
                    )
                )
        );
    }

    /*
     * The section about the document is the one heading allowed after the bibliography, and every
     * heading after it belongs to that section, whose own rule says whether it closes the document.
     * A bibliography written after that section is reported where it stands, and so is a section
     * written between the two.
     */
    private static Stream<Finding> placed(BibliographySection section, Optional<String> about, Language language) {
        List<SourceLine> following = section.trailing();
        Optional<String> closing = about.filter(heading -> following.stream().anyMatch(line -> heads(line, heading)));
        if (closing.isPresent()) {
            String heading = closing.orElseThrow();
            return following.stream()
                .takeWhile(line -> !heads(line, heading))
                .map(line -> moved(line, CitationBibliographyMessage.SECTION_BETWEEN, heading, language));
        }
        Stream<Finding> displaced = about
            .filter(heading -> section.earlier().stream().anyMatch(line -> heads(line, heading)))
            .flatMap(heading -> section.heading().map(line -> displaced(line, heading, language)))
            .stream();
        return Stream.concat(
            displaced,
            following.stream().map(
                line -> Finding.at(line, WORDING.text(CitationBibliographyMessage.TRAILING_SECTION, language))
            )
        );
    }

    private static boolean heads(SourceLine line, String heading) {
        return heading.equals(line.text().stripTrailing());
    }

    private static Finding displaced(DocumentElement heading, String about, Language language) {
        return moved(heading, CitationBibliographyMessage.DISPLACED_BIBLIOGRAPHY, about, language);
    }

    private static Finding moved(
        DocumentElement heading, CitationBibliographyMessage message, String about, Language language
    ) {
        return Finding.at(heading, WORDING.formatted(message, language, LEVEL.matcher(about).replaceFirst("")));
    }

    private static Stream<Finding> entries(ParsedDocument parsed, Language language) {
        List<BibliographyItem> written = new BibliographyItems(parsed).all();
        Map<String, Integer> labels = first(written);
        return IntStream.range(0, written.size()).boxed()
            .flatMap(
                index -> Stream.concat(
                    new EntryForm(written.get(index), language).findings().stream(),
                    unique(written, index, labels).stream().map(first -> repeated(written.get(index), first, language))
                )
            );
    }

    /*
     * Encounter positions distinguish repeated includes even when their original spans are equal.
     */
    private static Map<String, Integer> first(List<BibliographyItem> written) {
        return Map.copyOf(
            IntStream.range(0, written.size()).boxed()
                .filter(index -> !written.get(index).label().isBlank())
                .collect(
                    Collectors.toMap(
                        index -> written.get(index).label(),
                        index -> index,
                        (earlier, _) -> earlier
                    )
                )
        );
    }

    private static List<SourceSpan> unique(List<BibliographyItem> written, int index, Map<String, Integer> labels) {
        BibliographyItem entry = written.get(index);
        return Optional.ofNullable(labels.get(entry.label()))
            .filter(first -> first < index)
            .map(first -> written.get(first).span())
            .stream()
            .toList();
    }

    private static Finding repeated(BibliographyItem entry, SourceSpan first, Language language) {
        return Finding.at(
            entry.line(),
            WORDING.formatted(
                CitationBibliographyMessage.REPEATED_LABEL, language, entry.label(), first.path(), first.startLine()
            )
        );
    }
}

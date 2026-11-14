package eu.ciechanowiec.adocent.rule.citation;

import eu.ciechanowiec.adocent.config.EffectiveConfiguration;
import eu.ciechanowiec.adocent.document.BibliographyItem;
import eu.ciechanowiec.adocent.document.BibliographyItems;
import eu.ciechanowiec.adocent.document.SourcesSection;
import eu.ciechanowiec.adocent.facts.DocumentElement;
import eu.ciechanowiec.adocent.facts.Finding;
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

    private static final String ABOUT = "about";

    private static final Pattern LEVEL = Pattern.compile("^=+\\s+");

    @Override
    public RuleId id() {
        return CitationReading.rule("BibliographyFormat");
    }

    @Override
    public List<Finding> findings(ParsedDocument parsed) {
        BibliographySection section = new BibliographySection(parsed);
        String title = WordingCatalog.carried().text(MarkerWording.SOURCES, parsed.document().language());
        Optional<String> about = this.configuration().fragment(ABOUT)
            .filter(text -> !text.isBlank())
            .flatMap(text -> text.lines().findFirst())
            .map(String::stripTrailing);
        return Stream.of(
            section.forbidden().stream().map(BibliographyFormat::refused),
            section.unmarked().stream().map(line -> unmarked(line, title)),
            marked(section, title),
            placed(section, about),
            section.foreign().stream().map(BibliographyFormat::foreign),
            entries(parsed),
            new SourceRecordForm(parsed).findings().stream()
        ).flatMap(found -> found)
            .toList();
    }

    private static Finding refused(DocumentElement line) {
        return Finding.at(
            line,
            ("The bibliography uses the native AsciiDoc form; write it as a list under the \"%s\" anchor "
                + "with entries anchored as \"[[id,Reference Label]]\"")
                .formatted(SourcesSection.ANCHOR)
        );
    }

    /*
     * The anchor names the section under it, so an anchor with nothing under it names nothing, and
     * an anchor separated from its heading names whatever came between them instead.
     */
    private static Stream<Finding> marked(BibliographySection section, String title) {
        return section.anchor()
            .stream()
            .flatMap(
                anchor -> section.heading().isEmpty() ? Stream.of(headless(anchor)) : titled(section, anchor, title)
            );
    }

    private static Finding headless(DocumentElement anchor) {
        return Finding.at(anchor, "The bibliography anchor has no section heading under it");
    }

    private static Finding unmarked(DocumentElement line, String title) {
        return Finding.at(
            line, "The source records require a \"%s\" section with \"[[sources]]\" directly above its heading"
                .formatted(title)
        );
    }

    private static Stream<Finding> titled(BibliographySection section, SourceLine anchor, String title) {
        SourceLine heading = section.heading().orElse(anchor);
        String written = BibliographySection.title(heading).orElse("");
        return Stream.concat(
            section.detached().isEmpty()
                ? Stream.empty()
                : Stream.of(Finding.at(anchor, "The bibliography anchor is detached from its section heading")),
            title.equals(written)
                ? Stream.empty()
                : Stream.of(
                    Finding.at(
                        heading,
                        "The bibliography section is titled \"%s\" rather than \"%s\""
                            .formatted(written, title)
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
    private static Stream<Finding> placed(BibliographySection section, Optional<String> about) {
        List<SourceLine> following = section.trailing();
        Optional<String> closing = about.filter(heading -> following.stream().anyMatch(line -> heads(line, heading)));
        if (closing.isPresent()) {
            String heading = closing.orElseThrow();
            return following.stream()
                .takeWhile(line -> !heads(line, heading))
                .map(line -> between(line, heading));
        }
        Stream<Finding> displaced = about
            .filter(heading -> section.earlier().stream().anyMatch(line -> heads(line, heading)))
            .flatMap(heading -> section.heading().map(line -> displaced(line, heading)))
            .stream();
        return Stream.concat(displaced, following.stream().map(BibliographyFormat::trailing));
    }

    private static boolean heads(SourceLine line, String heading) {
        return heading.equals(line.text().stripTrailing());
    }

    private static Finding between(DocumentElement heading, String about) {
        return Finding.at(
            heading, "A section is opened between the bibliography and \"%s\"; move it before the bibliography"
                .formatted(LEVEL.matcher(about).replaceFirst(""))
        );
    }

    private static Finding displaced(DocumentElement heading, String about) {
        return Finding.at(
            heading, "The bibliography follows \"%s\"; move it directly before that section, which closes the document"
                .formatted(LEVEL.matcher(about).replaceFirst(""))
        );
    }

    private static Finding trailing(DocumentElement heading) {
        return Finding.at(heading, "A section is opened after the bibliography, which closes the document");
    }

    private static Finding foreign(DocumentElement line) {
        return Finding.at(
            line,
            "The line inside the bibliography is neither an entry item nor a field of one"
        );
    }

    private static Stream<Finding> entries(ParsedDocument parsed) {
        List<BibliographyItem> written = new BibliographyItems(parsed).all();
        Map<String, Integer> labels = first(written);
        return IntStream.range(0, written.size()).boxed()
            .flatMap(
                index -> Stream.concat(
                    new EntryForm(written.get(index)).findings().stream(),
                    unique(written, index, labels).stream()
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

    private static List<Finding> unique(List<BibliographyItem> written, int index, Map<String, Integer> labels) {
        BibliographyItem entry = written.get(index);
        return Optional.ofNullable(labels.get(entry.label()))
            .filter(first -> first < index)
            .map(first -> repeated(entry, written.get(first).span()))
            .stream()
            .toList();
    }

    private static Finding repeated(BibliographyItem entry, SourceSpan first) {
        return Finding.at(
            entry.line(), "The reference label \"%s\" is already carried by the entry at %s:%d"
                .formatted(entry.label(), first.path(), first.startLine())
        );
    }
}

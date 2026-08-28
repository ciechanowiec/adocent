package eu.ciechanowiec.adocent.rule.citation;

import eu.ciechanowiec.adocent.api.BibliographyEntry;
import eu.ciechanowiec.adocent.api.Document;
import eu.ciechanowiec.adocent.api.DocumentElement;
import eu.ciechanowiec.adocent.api.Finding;
import eu.ciechanowiec.adocent.api.RuleId;
import eu.ciechanowiec.adocent.api.SourceLine;
import eu.ciechanowiec.adocent.document.SourcesSection;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;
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
 */
record BibliographyFormat() implements BuiltInCheck {

    /*
     * The title the bibliography section is written under.
     */
    private static final String TITLE = "Sources";

    @Override
    public RuleId id() {
        return CitationReading.rule("BibliographyFormat");
    }

    @Override
    public List<Finding> findings(Document document) {
        BibliographySection section = new BibliographySection(document.source());
        return Stream.of(
            section.forbidden().stream().map(BibliographyFormat::refused),
            marked(section),
            section.trailing().stream().map(BibliographyFormat::trailing),
            section.foreign().stream().map(BibliographyFormat::foreign),
            entries(document)
        )
            .flatMap(found -> found)
            .toList();
    }

    private static Finding refused(DocumentElement line) {
        return Finding.at(
            line,
            ("The bibliography is marked with the \"%s\" anchor and its entries anchor as "
                + "\"[[id,Reference Label]]\", rather than with the native AsciiDoc bibliography")
                .formatted(SourcesSection.ANCHOR)
        );
    }

    /*
     * The anchor names the section under it, so an anchor with nothing under it names nothing, and
     * an anchor separated from its heading names whatever came between them instead.
     */
    private static Stream<Finding> marked(BibliographySection section) {
        return section.anchor()
            .stream()
            .flatMap(anchor -> section.heading().isEmpty() ? Stream.of(headless(anchor)) : titled(section, anchor));
    }

    private static Finding headless(DocumentElement anchor) {
        return Finding.at(anchor, "The bibliography anchor has no section heading under it");
    }

    private static Stream<Finding> titled(BibliographySection section, SourceLine anchor) {
        SourceLine heading = section.heading().orElse(anchor);
        String written = BibliographySection.title(heading).orElse("");
        return Stream.concat(
            section.detached().isEmpty()
                ? Stream.empty()
                : Stream.of(Finding.at(anchor, "The bibliography anchor is detached from its section heading")),
            TITLE.equals(written)
                ? Stream.empty()
                : Stream.of(
                    Finding.at(
                        heading,
                        "The bibliography section is titled \"%s\" rather than \"%s\""
                            .formatted(written, TITLE)
                    )
                )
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

    private static Stream<Finding> entries(Document document) {
        List<BibliographyEntry> written = document.markup().bibliography();
        Map<String, Integer> labels = first(written);
        return written.stream()
            .flatMap(
                entry -> Stream.concat(
                    new EntryForm(document.source(), entry).findings().stream(),
                    unique(entry, labels).stream()
                )
            );
    }

    /*
     * The line each label is first written on. An entry carrying a label that was written earlier
     * is the second entry of that label, and the entry that wrote it first is the one it repeats.
     */
    private static Map<String, Integer> first(Collection<BibliographyEntry> written) {
        return Map.copyOf(
            written.stream()
                .filter(entry -> !entry.label().isBlank())
                .collect(
                    Collectors.toMap(
                        BibliographyEntry::label,
                        entry -> entry.span().startLine(),
                        (earlier, _) -> earlier
                    )
                )
        );
    }

    private static List<Finding> unique(BibliographyEntry entry, Map<String, Integer> labels) {
        return Optional.ofNullable(labels.get(entry.label()))
            .filter(line -> line < entry.span().startLine())
            .map(
                line -> Finding.at(
                    entry,
                    "The reference label \"%s\" is already carried by the entry on line %d"
                        .formatted(entry.label(), line)
                )
            )
            .stream()
            .toList();
    }
}

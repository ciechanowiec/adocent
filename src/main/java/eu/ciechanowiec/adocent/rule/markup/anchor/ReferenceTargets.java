package eu.ciechanowiec.adocent.rule.markup.anchor;

import eu.ciechanowiec.adocent.document.inline.CrossReference;
import eu.ciechanowiec.adocent.facts.Anchor;
import eu.ciechanowiec.adocent.facts.BibliographyEntry;
import eu.ciechanowiec.adocent.facts.Document;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.facts.parse.ParsedHeading;
import eu.ciechanowiec.adocent.facts.parse.ReferenceDocument;
import eu.ciechanowiec.adocent.rule.markup.reading.MarkupReading;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;

/**
 * Resolution against native sections and explicit anchors from the input or supplied local documents.
 *
 * @param parsed  the parsed input and its native facts
 * @param current the input target facts, gathered once for this check
 */
record ReferenceTargets(ParsedDocument parsed, ReferenceDocument current) {

    ReferenceTargets(ParsedDocument parsed) {
        this(parsed, current(parsed));
    }

    /**
     * Resolves a supported reference without guessing unavailable targets or ambiguous title matches.
     *
     * @param reference the original reference occurrence
     * @return known target facts
     */
    Optional<ReferenceTarget> resolve(CrossReference reference) {
        return reference.local()
            ? resolved(reference.identifier(), this.current(), true, !reference.target().startsWith("#"))
            : this.foreign(reference.target());
    }

    private Optional<ReferenceTarget> foreign(String written) {
        String[] parts = written.split("#", -1);
        boolean unsupported = parts.length != 2 || !parts[0].endsWith(".adoc") || parts[0].contains(":");
        if (unsupported) {
            return Optional.empty();
        }
        Path path = this.input().resolveSibling(parts[0]).normalize();
        boolean sameDocument = path.equals(this.input());
        return sameDocument ? resolved(parts[1], this.current(), true, false)
            : this.parsed().facts().structure().references().documents().stream()
                .filter(target -> target.input().equals(path)).findFirst()
                .flatMap(target -> resolved(parts[1], target, false, false));
    }

    private static ReferenceDocument current(ParsedDocument parsed) {
        Document document = parsed.document();
        return new ReferenceDocument(
            document.input(), parsed.facts().headings(),
            Stream.concat(
                new MarkupAnchors(new MarkupReading(parsed).lines()).all().stream().filter(AnchorMark::resolves)
                    .map(mark -> new Anchor(mark.id(), label(document, mark.id()), mark.span())),
                document.markup().bibliography().stream().map(BibliographyEntry::anchor)
            ).toList()
        );
    }

    private static Optional<String> label(Document document, String identifier) {
        return document.markup().anchors().stream().filter(anchor -> anchor.id().equals(identifier))
            .flatMap(anchor -> anchor.referenceText().stream()).findFirst();
    }

    private static Optional<ReferenceTarget> resolved(
        String identifier, ReferenceDocument target, boolean local, boolean natural
    ) {
        Optional<ParsedHeading> heading = target.headings().stream()
            .filter(value -> value.identifier().filter(identifier::equals).isPresent()).findFirst();
        boolean explicit = target.anchors().stream().map(Anchor::id).anyMatch(identifier::equals);
        if (explicit || heading.isPresent()) {
            return Optional.of(
                new ReferenceTarget(
                    identifier, heading, explicit, local, heading.flatMap(ParsedHeading::referenceText).or(
                        () -> target.anchors().stream().filter(anchor -> anchor.id().equals(identifier))
                            .flatMap(anchor -> anchor.referenceText().stream()).findFirst()
                    )
                )
            );
        }
        return byTitle(identifier, target, local, natural);
    }

    private static Optional<ReferenceTarget> byTitle(
        String identifier, ReferenceDocument target, boolean local, boolean natural
    ) {
        List<ParsedHeading> titles = target.headings().stream()
            .filter(value -> natural && ReferenceWords.plain(value.rendered()).equals(identifier))
            .filter(value -> value.identifier().isPresent()).toList();
        return titles.size() == 1
            ? resolved(titles.getFirst().identifier().orElseThrow(), target, local, false) : Optional.empty();
    }

    private Path input() {
        return this.parsed().document().input();
    }
}

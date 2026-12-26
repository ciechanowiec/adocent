package eu.ciechanowiec.adocent.rule.markup.anchor;

import eu.ciechanowiec.adocent.document.bibliography.BibliographyItem;
import eu.ciechanowiec.adocent.document.bibliography.BibliographyItems;
import eu.ciechanowiec.adocent.document.inline.AnchorIdentifier;
import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.facts.message.MarkupAnchorMessage;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import eu.ciechanowiec.adocent.rule.markup.reading.MarkupLine;
import eu.ciechanowiec.adocent.rule.markup.reading.MarkupReading;
import eu.ciechanowiec.adocent.wording.WordingCatalog;
import java.util.List;
import java.util.Optional;
import java.util.stream.IntStream;
import java.util.stream.Stream;

/**
 * Rejects an anchor written outside the {@code [[lowercase-kebab-case]]} form.
 *
 * <p>An anchor identifier is read by an author writing a reference and by a reader looking at a
 * fragment in the address bar, so it is written one way throughout a document rather than in whatever
 * case each anchor was written in. The double-bracket anchor with a lowercase kebab-case identifier
 * is that one way: the block ID attribute form, an uppercase letter, a space, or an underscore is
 * what this rejects. Only a bibliography entry may declare a reference label.
 */
record AnchorFormat() implements BuiltInCheck {

    @Override
    public RuleId id() {
        return MarkupReading.rule("AnchorFormat");
    }

    @Override
    public List<Finding> findings(ParsedDocument parsed) {
        List<MarkupLine> lines = new MarkupReading(parsed).lines();
        List<BibliographyItem> entries = new BibliographyItems(parsed).all();
        Language language = parsed.document().language();
        return Stream.concat(
            IntStream.range(0, lines.size()).filter(position -> lines.get(position).prose()).boxed()
                .flatMap(
                    position -> MarkupAnchors.on(lines.get(position))
                        .flatMap(anchor -> checked(anchor, entries, position + 1, language).stream())
                ),
            Stream.concat(
                new ReferenceAttributes(lines).findings(language).stream(),
                new AnchorPlacement(parsed).findings().stream()
            )
        ).toList();
    }

    private static Optional<Finding> checked(
        AnchorMark anchor, List<BibliographyItem> entries, int position, Language language
    ) {
        if (malformed(anchor)) {
            return Optional.of(finding(anchor, language));
        }
        return Optional.of(anchor)
            .filter(AnchorMark::labeled)
            .filter(mark -> !bibliography(mark, entries, position))
            .map(
                mark -> new Finding(
                    mark.span(),
                    WordingCatalog.carried().formatted(MarkupAnchorMessage.LABEL_OUTSIDE_SOURCES, language, mark.id()),
                    Optional.empty()
                )
            );
    }

    private static boolean bibliography(AnchorMark anchor, List<BibliographyItem> entries, int position) {
        return entries.stream().anyMatch(
            entry -> entry.position() == position
                && entry.declaration().span().startColumn() == anchor.column()
        );
    }

    private static boolean malformed(AnchorMark anchor) {
        return anchor.noncanonicalForm() || !anchor.complete() || !new AnchorIdentifier(anchor.declared()).kebab();
    }

    private static Finding finding(AnchorMark anchor, Language language) {
        WordingCatalog catalog = WordingCatalog.carried();
        if (anchor.noncanonicalForm()) {
            MarkupAnchorMessage message = anchor.line().text().startsWith("anchor:", anchor.column() - 1)
                ? MarkupAnchorMessage.ANCHOR_MACRO
                : MarkupAnchorMessage.BLOCK_IDENTIFIER;
            return new Finding(
                anchor.span(), catalog.formatted(message, language, anchor.id(), anchor.id()), Optional.empty()
            );
        }
        return new Finding(
            anchor.span(),
            anchor.complete()
                ? catalog.formatted(MarkupAnchorMessage.IDENTIFIER_CASE, language, anchor.id())
                : catalog.text(MarkupAnchorMessage.UNCLOSED, language),
            Optional.empty()
        );
    }
}

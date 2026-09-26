package eu.ciechanowiec.adocent.rule.markup;

import eu.ciechanowiec.adocent.document.AnchorIdentifier;
import eu.ciechanowiec.adocent.document.BibliographyItem;
import eu.ciechanowiec.adocent.document.BibliographyItems;
import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.ParsedDocument;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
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
        return Stream.concat(
            IntStream.range(0, lines.size()).filter(position -> lines.get(position).prose()).boxed()
                .flatMap(
                    position -> MarkupAnchors.on(lines.get(position))
                        .flatMap(anchor -> checked(anchor, entries, position + 1).stream())
                ),
            Stream.concat(
                new ReferenceAttributes(lines).findings().stream(),
                new AnchorPlacement(parsed).findings().stream()
            )
        ).toList();
    }

    private static Optional<Finding> checked(AnchorMark anchor, List<BibliographyItem> entries, int position) {
        if (malformed(anchor)) {
            return Optional.of(finding(anchor));
        }
        return Optional.of(anchor)
            .filter(AnchorMark::labeled)
            .filter(mark -> !bibliography(mark, entries, position))
            .map(
                mark -> new Finding(
                    mark.span(),
                    "Only bibliography entries may declare reference labels; use '[[%s]]' for this anchor"
                        .formatted(mark.id()),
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

    private static Finding finding(AnchorMark anchor) {
        if (anchor.noncanonicalForm()) {
            String message = anchor.line().text().startsWith("anchor:", anchor.column() - 1)
                ? "Anchor macro '%s' uses noncanonical notation; use '[[%s]]' outside bibliography entries"
                : "Anchor '[#%s]' uses the block ID attribute form, "
                    + "where the canonical '[[%s]]' anchor form is required";
            return new Finding(
                anchor.span(), message.formatted(anchor.id(), anchor.id()), Optional.empty()
            );
        }
        return new Finding(
            anchor.span(),
            anchor.complete()
                ? "Anchor identifier '%s' stands outside the lowercase kebab-case every identifier is written in"
                    .formatted(anchor.id())
                : "Close the anchor declaration with ']]' on the same line",
            Optional.empty()
        );
    }
}

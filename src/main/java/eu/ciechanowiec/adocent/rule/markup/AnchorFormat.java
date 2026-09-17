package eu.ciechanowiec.adocent.rule.markup;

import eu.ciechanowiec.adocent.api.BibliographyEntry;
import eu.ciechanowiec.adocent.api.Document;
import eu.ciechanowiec.adocent.api.Finding;
import eu.ciechanowiec.adocent.api.RuleId;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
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

    private static final String SPACE = " ";

    private static final String UNDERSCORE = "_";

    @Override
    public RuleId id() {
        return MarkupReading.rule("AnchorFormat");
    }

    @Override
    public List<Finding> findings(Document document) {
        List<MarkupLine> lines = new MarkupReading(document).lines();
        List<BibliographyEntry> entries = document.markup().bibliography();
        return Stream.concat(
            new MarkupAnchors(lines).all().stream()
                .flatMap(anchor -> checked(anchor, entries).stream()),
            new ReferenceAttributes(lines).findings().stream()
        ).toList();
    }

    private static Optional<Finding> checked(AnchorMark anchor, List<BibliographyEntry> entries) {
        if (malformed(anchor)) {
            return Optional.of(finding(anchor));
        }
        return Optional.of(anchor)
            .filter(AnchorMark::labeled)
            .filter(mark -> !bibliography(mark, entries))
            .map(
                mark -> new Finding(
                    mark.span(),
                    "Only bibliography entries may declare reference labels; use '[[%s]]' for this anchor"
                        .formatted(mark.id()),
                    Optional.empty()
                )
            );
    }

    private static boolean bibliography(AnchorMark anchor, List<BibliographyEntry> entries) {
        String prefix = anchor.line().text().substring(0, anchor.column() - 1).strip();
        return ".".equals(prefix) && entries.stream().anyMatch(
            entry -> entry.anchor().id().equals(anchor.id())
                && entry.span().path().equals(anchor.span().path())
                && entry.span().startLine() == anchor.line().number()
        );
    }

    private static boolean malformed(AnchorMark anchor) {
        return anchor.noncanonicalForm() || malformedIdentifier(anchor.declared());
    }

    private static boolean malformedIdentifier(String declared) {
        return wrongCase(declared) || declared.contains(SPACE) || declared.contains(UNDERSCORE);
    }

    private static boolean wrongCase(String declared) {
        return !declared.equals(declared.toLowerCase(Locale.ROOT));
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
            "Anchor identifier '%s' stands outside the lowercase kebab-case every identifier is written in"
                .formatted(anchor.id()),
            Optional.empty()
        );
    }
}

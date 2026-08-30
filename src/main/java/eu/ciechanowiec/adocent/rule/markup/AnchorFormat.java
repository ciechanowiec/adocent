package eu.ciechanowiec.adocent.rule.markup;

import eu.ciechanowiec.adocent.api.Document;
import eu.ciechanowiec.adocent.api.Finding;
import eu.ciechanowiec.adocent.api.RuleId;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

/**
 * Rejects an anchor written outside the {@code [[lowercase-kebab-case]]} form.
 *
 * <p>An anchor identifier is read by an author writing a reference and by a reader looking at a
 * fragment in the address bar, so it is written one way throughout a document rather than in whatever
 * case each anchor was written in. The double-bracket anchor with a lowercase kebab-case identifier
 * is that one way: the block ID attribute form, an uppercase letter, a space, or an underscore is
 * what this rejects.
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
        return new MarkupAnchors(new MarkupReading(document).lines()).all()
            .stream()
            .filter(AnchorFormat::malformed)
            .map(AnchorFormat::finding)
            .toList();
    }

    private static boolean malformed(AnchorMark anchor) {
        return anchor.attributeForm() || malformedIdentifier(anchor.declared());
    }

    private static boolean malformedIdentifier(String declared) {
        return wrongCase(declared) || declared.contains(SPACE) || declared.contains(UNDERSCORE);
    }

    private static boolean wrongCase(String declared) {
        return !declared.equals(declared.toLowerCase(Locale.ROOT));
    }

    private static Finding finding(AnchorMark anchor) {
        if (anchor.attributeForm()) {
            return new Finding(
                anchor.span(),
                "Anchor '[#%s]' uses the block ID attribute form, where the canonical '[[%s]]' anchor form is required"
                    .formatted(anchor.id(), anchor.id()),
                Optional.empty()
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

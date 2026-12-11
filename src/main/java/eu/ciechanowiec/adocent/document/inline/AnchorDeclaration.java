package eu.ciechanowiec.adocent.document.inline;

import eu.ciechanowiec.adocent.facts.Anchor;
import eu.ciechanowiec.adocent.facts.SourceSpan;
import java.util.Optional;

/**
 * One double-bracket occurrence, including text that cannot declare a resolving anchor.
 *
 * @param identifier the identifier exactly as written
 * @param label      the raw label, absent without a comma and empty when the comma declares no value
 * @param complete   whether both closing brackets occur on this line
 * @param span       the original location of the whole occurrence
 */
public record AnchorDeclaration(String identifier, Optional<String> label, boolean complete, SourceSpan span) {

    /**
     * Distinguishes a native declaration from a recognizable malformed occurrence.
     *
     * @return whether the complete occurrence declares a native identifier and any supplied label has characters
     */
    public boolean declared() {
        return this.complete() && new AnchorIdentifier(this.identifier()).declared()
            && this.label().map(value -> !value.isEmpty()).orElse(true);
    }

    /**
     * Gives the label used by the bibliography's nonblank and literal matching checks.
     *
     * @return the trimmed label, empty for absent, empty and whitespace-only labels
     */
    public String labelText() {
        return this.label().filter(AnchorDeclaration::nonblank).map(String::strip).orElse("");
    }

    /**
     * Projects genuine declarations into the public anchor model.
     *
     * @return the anchor, or nothing for a malformed occurrence
     */
    public Optional<Anchor> anchor() {
        return Optional.of(this).filter(AnchorDeclaration::declared)
            .map(
                declaration -> new Anchor(
                    declaration.identifier(), declaration.label()
                        .filter(AnchorDeclaration::nonblank).map(String::strip), declaration.span()
                )
            );
    }

    private static boolean nonblank(CharSequence label) {
        return label.codePoints().anyMatch(
            character -> !Character.isWhitespace(character) && !Character.isSpaceChar(character)
        );
    }
}

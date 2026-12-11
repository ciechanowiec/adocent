package eu.ciechanowiec.adocent.rule.markup.anchor;

import eu.ciechanowiec.adocent.document.inline.AnchorDeclaration;
import eu.ciechanowiec.adocent.document.inline.AnchorDeclarations;
import eu.ciechanowiec.adocent.document.inline.AnchorIdentifier;
import eu.ciechanowiec.adocent.facts.SourceSpan;
import eu.ciechanowiec.adocent.rule.markup.reading.MarkupLine;
import java.util.Optional;

/**
 * One anchor as the document writes it.
 *
 * <p>The parsed tree keeps an anchor only as the identifier of the node it lands on, which is enough
 * to resolve a reference and not enough to judge the anchor: the column it was written at, whether
 * its identifier was written in the form the guideline asks for, and whether it declares the
 * reference text that the empty-bracket form of a reference renders. All three are read here, off
 * the line the anchor was written on.
 *
 * @param line     the line the anchor is written on
 * @param column   the one-based column the anchor starts at
 * @param declared the identifier exactly as the anchor declares it
 * @param labeled  whether the anchor declares a reference text after its identifier
 */
record AnchorMark(MarkupLine line, int column, String declared, boolean labeled) {

    private static final String CANONICAL_OPENING = "[[";

    /**
     * Gives the identifier the anchor declares.
     *
     * @return the declared identifier without the whitespace around it
     */
    String id() {
        return this.declared().strip();
    }

    /**
     * Says whether the anchor uses notation other than the required double brackets.
     *
     * @return whether the anchor does not open with two square brackets
     */
    boolean noncanonicalForm() {
        return !this.line().codeMasked().startsWith(CANONICAL_OPENING, this.column() - 1);
    }

    /**
     * Says whether the occurrence supplies a real target independently of naming policy.
     *
     * @return whether this complete form declares a native identifier
     */
    boolean resolves() {
        return this.noncanonicalForm() ? new AnchorIdentifier(this.declared()).declared()
            : this.declaration().filter(AnchorDeclaration::declared).isPresent();
    }

    /**
     * Keeps an unfinished double-bracket opener available to the format diagnostic.
     *
     * @return whether the written declaration closes on this line
     */
    boolean complete() {
        return this.noncanonicalForm() || this.declaration().filter(AnchorDeclaration::complete).isPresent();
    }

    private Optional<AnchorDeclaration> declaration() {
        return new AnchorDeclarations(this.line().written(), this.line().markupMasked()).all().stream()
            .filter(declaration -> declaration.span().startColumn() == this.column()).findFirst();
    }

    /**
     * Gives where the anchor was written.
     *
     * @return the span of the column the anchor starts at
     */
    SourceSpan span() {
        return this.line().at(this.column());
    }
}

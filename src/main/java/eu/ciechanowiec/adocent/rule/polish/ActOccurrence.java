package eu.ciechanowiec.adocent.rule.polish;

import eu.ciechanowiec.adocent.facts.SourceSpan;
import java.util.Optional;

/**
 * An abbreviation with its independent owner and document-order position.
 *
 * @param wording      the prose owner
 * @param token        the abbreviation at local source offsets
 * @param introduction the title and introduction syntax, when present
 * @param offset       the abbreviation's expanded document offset
 */
record ActOccurrence(
    LegalReferenceWording wording, ActToken token, Optional<ActIntroduction> introduction, int offset
) {

    boolean introduced() {
        return this.token().written().equals(this.token().canonical())
            && this.introduction().filter(ActIntroduction::direct).filter(value -> value.matches(this.token()))
                .isPresent();
    }

    SourceSpan span() {
        return this.wording().span(this.token().start(), this.token().end());
    }

    SourceSpan titleSpan() {
        int start = this.introduction().orElseThrow().start();
        return this.wording().span(start, start + 1);
    }
}

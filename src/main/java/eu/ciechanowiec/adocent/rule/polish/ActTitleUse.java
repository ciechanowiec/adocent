package eu.ciechanowiec.adocent.rule.polish;

import eu.ciechanowiec.adocent.facts.SourceSpan;

/**
 * A full act title written again after the title introduced the act's abbreviation.
 *
 * @param wording the prose owner
 * @param start   the title's first local position
 * @param end     the title's exclusive local end
 * @param offset  the title's expanded document offset
 */
record ActTitleUse(LegalReferenceWording wording, int start, int end, int offset) {

    SourceSpan span() {
        return this.wording().span(this.start(), this.end());
    }

    String written() {
        return this.wording().text().substring(this.start(), this.end());
    }
}

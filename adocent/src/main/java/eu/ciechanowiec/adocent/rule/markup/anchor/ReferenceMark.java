package eu.ciechanowiec.adocent.rule.markup.anchor;

import eu.ciechanowiec.adocent.document.inline.CrossReference;
import eu.ciechanowiec.adocent.document.inline.ReferenceText;
import eu.ciechanowiec.adocent.facts.SourceSpan;
import eu.ciechanowiec.adocent.rule.markup.reading.MarkupLine;

/**
 * A reference occurrence with its original column and unambiguous expanded source position.
 *
 * @param line       the original opening line and markup context
 * @param column     the one-based opening column
 * @param occurrence the whole supported occurrence, including wrapped display text
 * @param position   the zero-based expanded source position, distinguishing repeated includes
 */
record ReferenceMark(MarkupLine line, int column, CrossReference occurrence, int position) {

    String target() {
        return this.occurrence().identifier();
    }

    boolean macro() {
        return this.occurrence().macro();
    }

    String text() {
        return this.occurrence().text();
    }

    boolean empty() {
        return this.macro() && new ReferenceText(this.text()).supplied().isEmpty();
    }

    boolean blank() {
        return this.macro() && new ReferenceText(this.text()).blank();
    }

    SourceSpan span() {
        return this.line().at(this.column());
    }
}

package eu.ciechanowiec.adocent.rule.markup;

import eu.ciechanowiec.adocent.api.SourceSpan;

/**
 * One cross-reference as the document writes it.
 *
 * <p>AsciiDoc writes the same cross-reference two ways, and the two are not interchangeable to a
 * rule: the macro form names its target after a hash and may leave its brackets empty, while the
 * angle-bracket form names the target directly. Which form was written, and whether the brackets were
 * left empty, is what several of the reference rules are about, so both travel with the target.
 *
 * @param line   the line the reference is written on
 * @param column the one-based column the reference starts at
 * @param target the identifier the reference points at
 * @param macro  whether the reference is written as the macro form rather than the angle-bracket one
 * @param empty  whether the macro form was written with empty brackets
 */
record ReferenceMark(MarkupLine line, int column, String target, boolean macro, boolean empty) {

    /**
     * Gives where the reference was written.
     *
     * @return the span of the column the reference starts at
     */
    SourceSpan span() {
        return this.line().at(this.column());
    }
}

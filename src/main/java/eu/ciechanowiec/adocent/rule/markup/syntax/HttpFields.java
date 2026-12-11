package eu.ciechanowiec.adocent.rule.markup.syntax;

import java.util.List;

/**
 * The field lines of one header or trailer section and the offset right after its empty line.
 *
 * @param next   the offset of the byte after the empty line
 * @param fields the field lines in order
 */
record HttpFields(int next, List<HttpField> fields) {

    /**
     * Copies the field lines so that the section stays the one that was read.
     */
    HttpFields {
        fields = List.copyOf(fields);
    }
}

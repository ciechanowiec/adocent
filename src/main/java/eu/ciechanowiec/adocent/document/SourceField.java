package eu.ciechanowiec.adocent.document;

import eu.ciechanowiec.adocent.facts.SourceLine;

/**
 * One field of a bibliography entry, together with the line it is written on.
 *
 * <p>The parsed entry keeps its fields as a map, which loses both the line each of them was written
 * on and the fact that a key was written twice. A rule that reports a field has to place the finding
 * at that field and has to see a repeated key as two fields, so it reads them as this instead.
 *
 * @param key   the label in front of the field, as written
 * @param value the text after the label, stripped of the space around it
 * @param line  the proved field line, or the owning item when preprocessing obscures the field position
 */
public record SourceField(String key, String value, SourceLine line) {
}

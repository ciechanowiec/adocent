package eu.ciechanowiec.adocent.rule.source.entry;

import eu.ciechanowiec.adocent.facts.term.SourceFieldName;

/**
 * One field a bibliography entry may carry, and the shape its value takes.
 *
 * @param key   the stable identity of the field
 * @param shape the shape the value of the field is written in
 */
public record SchemaField(SourceFieldName key, FieldShape shape) {
}

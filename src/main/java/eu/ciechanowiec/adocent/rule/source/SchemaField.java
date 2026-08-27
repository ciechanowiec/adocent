package eu.ciechanowiec.adocent.rule.source;

/**
 * One field a bibliography entry may carry, and the shape its value takes.
 *
 * @param key   the label the field is written under
 * @param shape the shape the value of the field is written in
 */
record SchemaField(String key, FieldShape shape) {
}

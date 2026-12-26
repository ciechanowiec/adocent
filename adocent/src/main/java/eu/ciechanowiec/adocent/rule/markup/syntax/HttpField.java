package eu.ciechanowiec.adocent.rule.markup.syntax;

/**
 * One field line of an HTTP/1.1 header or trailer section.
 *
 * @param name  the field name, lowercased because field names are case-insensitive
 * @param value the field value without surrounding whitespace
 */
record HttpField(String name, String value) {
}

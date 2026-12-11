package eu.ciechanowiec.adocent.rule.markup.syntax;

/**
 * Why the content of one source block does not parse in its declared language.
 *
 * @param line   the zero-based line of the native content the fault is placed at
 * @param reason what the parse objects to, as a finding states it
 */
public record SyntaxFault(int line, String reason) {
}

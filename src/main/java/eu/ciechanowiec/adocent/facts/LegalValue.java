package eu.ciechanowiec.adocent.facts;

/**
 * A legal form or controlled value whose identity the bundled source catalog declares.
 *
 * @param id the stable wording identity
 */
public record LegalValue(String id) implements DocumentTerm {
}

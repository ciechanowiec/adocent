package eu.ciechanowiec.adocent.facts.parse;

/**
 * Membership evidence produced by an actual selected native syntax highlighter.
 *
 * <p>This typed fact is attached to the native source node by the application. An authored scalar
 * attribute cannot impersonate it. Membership establishes neither successful rendering nor valid code.
 *
 * @param language    the exact resolved language assessed on that node
 * @param highlighter the selected native engine whose lookup was assessed
 * @param supported   whether its actual lookup establishes a registered language rather than a fallback
 */
public record LanguageSupport(String language, String highlighter, boolean supported) {
}

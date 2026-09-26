package eu.ciechanowiec.adocent.facts;

import eu.ciechanowiec.adocent.api.Document;

/**
 * One parsed document together with the native facts only the built-in rules read.
 *
 * <p>The document is the model a custom rule reads, and the facts are what the same parse learned
 * about the native tree besides it. Both come out of one parse, so a built-in rule that reads them
 * together reads one reading of the document rather than two.
 *
 * @param document the public document model
 * @param facts    the native facts of the same parse
 */
public record ParsedDocument(Document document, NativeFacts facts) {
}

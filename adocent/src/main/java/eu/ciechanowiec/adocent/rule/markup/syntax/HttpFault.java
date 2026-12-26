package eu.ciechanowiec.adocent.rule.markup.syntax;

import eu.ciechanowiec.adocent.facts.message.MarkupSyntaxMessage;

/**
 * Why one reading of an HTTP/1.1 byte stream does not frame, and where the reading stopped.
 *
 * @param at     the offset in the byte stream of the line the fault belongs to
 * @param reason what the grammar or framing rule objects to
 */
record HttpFault(int at, MarkupSyntaxMessage reason) {
}

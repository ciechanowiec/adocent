/**
 * The parsed document every rule reads, and the findings a rule raises against it.
 *
 * <p>The document types are the model adocent parses, read-only and complete: a rule asks the model
 * what the document says and where it says it, and raises a finding against any element of it. The
 * native facts of the parse sit beside that model rather than inside it, reached through a parsed
 * document, so a rule that needs only what the document says is not handed the rest. No type here
 * names an Asciidoctor or a LanguageTool object.
 */
@NullMarked
package eu.ciechanowiec.adocent.facts;

import org.jspecify.annotations.NullMarked;

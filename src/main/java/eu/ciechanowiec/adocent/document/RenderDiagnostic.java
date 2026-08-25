package eu.ciechanowiec.adocent.document;

import eu.ciechanowiec.adocent.registry.Severity;

/**
 * One complaint raised while the sources were being read, kept for a rule to report later.
 *
 * <p>A missing included file raises one of these, and so does every warning Asciidoctor writes while
 * it parses. Reading the document does not report anything by itself: it records what went wrong at
 * the place it went wrong, and the rule that owns render diagnostics turns each record into exactly
 * one finding.
 *
 * @param severity how serious the complaint is
 * @param message  the wording of the complaint
 * @param where    the place in the sources the complaint is about
 */
public record RenderDiagnostic(Severity severity, String message, SourceSpan where) {
}

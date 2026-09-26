/**
 * The custom rule API, which is the one adocent package a custom rule of a project repository imports.
 *
 * <p>Everything here is a public contract for authors of custom rules and for nobody else. A custom
 * rule is compiled with every other adocent package hidden, so no internal type is reachable from it,
 * and no signature here names an Asciidoctor, a LanguageTool or an internal adocent type. The document
 * types are the model adocent parses, read-only and complete: a rule asks the model what the document
 * says and where it says it, and raises a finding against any element of it.
 *
 * <p>A fact of the parse that only the built-in rules read is kept outside this package, beside the
 * document rather than inside it. A type enters this package, or changes shape, only because an
 * author of a custom rule needs it, and then as a shape designed for that author rather than as an
 * internal record exposed as it is.
 */
@NullMarked
package eu.ciechanowiec.adocent.api;

import org.jspecify.annotations.NullMarked;

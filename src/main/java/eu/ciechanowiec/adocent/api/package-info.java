/**
 * The custom rule API, which is the one package a custom rule of a project repository imports.
 *
 * <p>Everything here is a permanent public contract. A custom rule is compiled against this package
 * and the Java standard library and against nothing else, so no Asciidoctor and no LanguageTool type
 * is reachable from it. The document types are the model adocent parses, read-only and complete: a
 * rule asks the model what the document says and where it says it, and raises a finding against any
 * element of it.
 */
@NullMarked
package eu.ciechanowiec.adocent.api;

import org.jspecify.annotations.NullMarked;

/**
 * The grammars that decide whether the content of a source block parses in its declared language.
 *
 * <p>JSON content is read as one RFC 8259 text and HTTP content as a stream of HTTP/1.x messages framed by
 * RFC 9112, and each reading names the fault that stops it.
 */
@NullMarked
package eu.ciechanowiec.adocent.rule.markup.syntax;

import org.jspecify.annotations.NullMarked;

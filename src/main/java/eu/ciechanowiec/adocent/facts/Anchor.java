package eu.ciechanowiec.adocent.facts;

import java.util.Optional;

/**
 * An anchor written in the sources, which a cross reference can point at.
 *
 * <p>Only anchors an author wrote are recorded. An identifier Asciidoctor generates for a heading
 * that carries no anchor is not one of these, because there is no text in the sources to point a
 * finding at.
 *
 * @param id            the identifier the anchor declares
 * @param referenceText the text a cross reference to this anchor reads as, when the anchor states one
 * @param span          the place in the sources the anchor was written at
 */
public record Anchor(String id, Optional<String> referenceText, SourceSpan span)
                    implements DocumentElement {
}

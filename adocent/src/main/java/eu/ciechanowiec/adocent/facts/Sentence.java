package eu.ciechanowiec.adocent.facts;

/**
 * One sentence of the document.
 *
 * <p>The text is the sentence as written, markup included, after attribute references have been
 * filled in. The span covers the sentence as its author wrote it, footnotes written inside it
 * included, so a finding about a sentence points at the source rather than at the filled-in copy of
 * it.
 *
 * @param text the sentence as written, markup included, with attribute references filled in
 * @param span the place in the sources the sentence was written at
 */
public record Sentence(String text, SourceSpan span) implements DocumentElement {
}

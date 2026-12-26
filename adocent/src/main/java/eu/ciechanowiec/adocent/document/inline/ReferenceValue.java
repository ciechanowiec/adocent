package eu.ciechanowiec.adocent.document.inline;

/**
 * One supplied native xref label and the raw bracket-body range that carries its wording.
 *
 * @param text  the supplied value after supported native quote/closing-bracket escapes
 * @param start the zero-based opening offset in the bracket body
 * @param end   the offset immediately after its last source character
 */
public record ReferenceValue(String text, int start, int end) {
}

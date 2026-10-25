package eu.ciechanowiec.adocent.rule.wording;

/**
 * A complete native sentence read beside the wording its author wrote in it.
 *
 * <p>The wording is the sentence with every protected passage and the words of every quotation in
 * AsciiDoc quotation marks blanked, column for column, so an offset in one is the same offset in the
 * other.
 *
 * @param sentence the sentence as written, located at its physical position
 * @param wording  the author-written wording of the same sentence
 * @param authored whether the sentence holds no protected passage
 */
public record WordedSentence(AuthoredSentence sentence, String wording, boolean authored) {
}

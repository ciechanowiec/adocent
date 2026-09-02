package eu.ciechanowiec.adocent.rule.source;

import java.util.Optional;

/**
 * The text of one archived source, and the way it was read.
 *
 * <p>Text read straight out of a source is the wording the source carries. Text recognized in a
 * picture, or in the rendered pages of a document that holds nothing but pictures, is what
 * recognition made of that wording, and recognition drops and confuses characters that a reader sees
 * perfectly well. The rules about quotes keep the two apart, so a reading says which of them it is.
 *
 * <p>A blank reading is no reading at all, because a search over nothing finds nothing, so a text
 * that holds only whitespace is kept as an absent one.
 *
 * @param text       the text, or nothing when the source holds none a search could run over
 * @param recognized whether the text was recognized rather than read
 */
record ReadText(Optional<String> text, boolean recognized) {

    ReadText {
        text = text.filter(said -> !said.isBlank());
    }

    /**
     * Keeps text read straight out of a source.
     *
     * @param text the text, or nothing when none came out
     * @return the reading
     */
    static ReadText read(Optional<String> text) {
        return new ReadText(text, false);
    }

    /**
     * Keeps text recognized in a source.
     *
     * @param text the text, or nothing when none was recognized
     * @return the reading
     */
    static ReadText recognized(Optional<String> text) {
        return new ReadText(text, true);
    }
}

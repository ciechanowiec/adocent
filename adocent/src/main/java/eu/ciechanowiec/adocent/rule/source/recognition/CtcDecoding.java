package eu.ciechanowiec.adocent.rule.source.recognition;

import eu.ciechanowiec.adocent.model.Tensor;
import java.util.ArrayList;
import java.util.List;

/**
 * The reading of a line out of what the reader answers with.
 *
 * <p>The reader answers, for every step along the line, how surely each character it knows stands
 * there, with one extra answer for no character at all. The character each step is surest of is
 * taken, a step that repeats the one before it is passed over, and a step of no character is
 * dropped, which is how a line of steps becomes a line of text. The reader numbers the characters
 * in the order its model lists them, with no character first and a space last.
 *
 * @param characters what every number the reader answers with stands for
 */
record CtcDecoding(List<String> characters) {

    private static final String BLANK = "blank";

    private static final String SPACE = " ";

    private static final int BLANK_AT = 0;

    private static final int STEPS_AXIS = 1;

    private static final int CHARACTERS_AXIS = 2;

    CtcDecoding {
        characters = List.copyOf(characters);
    }

    /**
     * Creates the decoding of a reader.
     *
     * @param listed the characters the reader's model lists, in its order
     * @return the decoding
     */
    static CtcDecoding of(List<String> listed) {
        List<String> characters = new ArrayList<>();
        characters.add(BLANK);
        characters.addAll(listed);
        characters.add(SPACE);
        return new CtcDecoding(characters);
    }

    /**
     * Decodes one line.
     *
     * @param answer what the reader answered with, one line of steps
     * @return the text of the line
     */
    String decoded(Tensor answer) {
        int steps = Math.toIntExact(answer.extent(STEPS_AXIS));
        int width = Math.toIntExact(answer.extent(CHARACTERS_AXIS));
        StringBuilder text = new StringBuilder();
        int previous = BLANK_AT;
        for (int step = 0; step < steps; step += 1) {
            int surest = surest(answer, step * width, width);
            if (surest != BLANK_AT && surest != previous) {
                text.append(this.characters().get(surest));
            }
            previous = surest;
        }
        return text.toString();
    }

    private static int surest(Tensor answer, int from, int width) {
        int surest = 0;
        for (int at = 1; at < width; at += 1) {
            if (answer.at(from + at) > answer.at(from + surest)) {
                surest = at;
            }
        }
        return surest;
    }
}

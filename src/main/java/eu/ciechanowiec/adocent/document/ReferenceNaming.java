package eu.ciechanowiec.adocent.document;

import java.util.Arrays;
import java.util.List;
import java.util.regex.MatchResult;
import java.util.regex.Pattern;
import java.util.stream.IntStream;

/**
 * One text read apart from the naming its cross-references and links are written with.
 *
 * <p>A cross-reference and a link each name a place and show the words to reach it by. The naming is
 * addressing rather than wording, and a rule handed the naming judges the address as though the author
 * had written it as prose: the article before a cross-reference is weighed against the word the naming
 * opens with instead of the word a reader sees. Only the naming is set aside here, so the words the
 * author chose to show stay where the author wrote them.
 *
 * <p>A reference showing no words of its own is left whole, because what a reader is shown of it is
 * the title of the place it names, and that title is written where that place is rather than here.
 * Setting the naming of such a reference aside would leave the sentence around it a word short.
 *
 * <p>The naming is set aside in either of two ways, because the two readers of this want opposite
 * things of it. A view that reports where wording stands wants the naming blanked, so that the text
 * keeps its length and a column of it is still the column the author wrote. A reader of prose wants
 * the naming gone, because a run of spaces where words were is itself something a grammar checker
 * objects to. An offset into the text the naming was taken out of is carried back to the text as
 * written by {@link #at(int)}, which reads an offset as the place a stretch of text opens at, and by
 * {@link #past(int)}, which reads one as the place a stretch of text has ended by. The two answer
 * differently at the edge of a naming, because a stretch ending where a naming begins ends before it
 * rather than after it.
 *
 * @param text the text to read, which is one line of the sources or one sentence of them
 */
public record ReferenceNaming(String text) {

    private static final List<Pattern> REFERENCES = List.of(
        Pattern.compile("\\b(?:xref|link|https?|ftp):[^\\s\\[]*\\[([^]]*?)\\^?]"),
        Pattern.compile("<<[^>,]*,([^>]*)>>")
    );

    /**
     * Gives the text with the naming blanked out, of the same length as the text it was read from.
     *
     * @return the text, showing of every cross-reference and link only the words it shows a reader
     */
    public String blanked() {
        boolean[] naming = this.naming();
        StringBuilder built = new StringBuilder(this.text());
        IntStream.range(0, built.length())
            .filter(at -> naming[at])
            .forEach(at -> built.setCharAt(at, ' '));
        return built.toString();
    }

    /**
     * Gives the text with the naming taken out of it, as short as the words it leaves standing.
     *
     * @return the text a reader reads, with nothing standing where a cross-reference or a link named
     */
    public String shown() {
        boolean[] naming = this.naming();
        StringBuilder built = new StringBuilder(this.text().length());
        IntStream.range(0, naming.length)
            .filter(at -> !naming[at])
            .forEach(at -> built.append(this.text().charAt(at)));
        return built.toString();
    }

    /**
     * Carries one offset into the shown text back to the text as written.
     *
     * @param offset the offset into the text {@link #shown()} gives
     * @return the offset of the same place in the text as written
     */
    public int at(int offset) {
        boolean[] naming = this.naming();
        return IntStream.range(0, naming.length)
            .filter(at -> !naming[at])
            .skip(offset)
            .findFirst()
            .orElse(naming.length);
    }

    /**
     * Carries one offset past the end of a stretch of the shown text back to the text as written.
     *
     * @param offset the offset one past the last character of a stretch of {@link #shown()}
     * @return the offset one past the same character in the text as written
     */
    public int past(int offset) {
        return offset > 0 ? this.at(offset - 1) + 1 : this.at(offset);
    }

    private boolean[] naming() {
        boolean[] naming = new boolean[this.text().length()];
        REFERENCES.forEach(
            pattern -> pattern.matcher(this.text())
                .results()
                .filter(match -> match.end(1) > match.start(1))
                .forEach(match -> name(naming, match))
        );
        return naming;
    }

    /*
     * The words shown are what stands between the naming before them and the bracket closing after
     * them, and the caret asking for a new window is written on the closing side of those words.
     */
    private static void name(boolean[] naming, MatchResult match) {
        Arrays.fill(naming, match.start(), match.start(1), true);
        Arrays.fill(naming, match.end(1), match.end(), true);
    }
}

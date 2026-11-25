package eu.ciechanowiec.adocent.rule.terminology;

import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.SourceLine;
import eu.ciechanowiec.adocent.facts.SourceSpan;
import eu.ciechanowiec.adocent.rule.markup.AnchoredName;
import java.util.List;
import java.util.Optional;
import java.util.regex.MatchResult;
import java.util.stream.IntStream;

/**
 * One use of a name the document defines at an anchor.
 *
 * @param line  the line the use is written on, masked down to author wording
 * @param name  the definition of the name
 * @param words the words of the use, in the order the line writes them
 */
record DefinedUse(SourceLine line, AnchoredName name, List<Word> words) {

    DefinedUse {
        words = List.copyOf(words);
    }

    @Override
    public List<Word> words() {
        return List.copyOf(this.words);
    }

    /**
     * Tells whether a word whose case is the author's choice is written in another case than the
     * defined form gives it.
     *
     * @param form the defined form of the name
     * @return whether the use departs from that form
     */
    boolean departs(String form) {
        List<String> defined = TermCut.WRITTEN_WORD.matcher(form).results().map(word -> word.group(1)).toList();
        return IntStream.range(0, this.words().size())
            .filter(index -> !this.words().get(index).neutral())
            .anyMatch(
                index -> !TermWord.shape(this.words().get(index).written())
                    .equals(TermWord.shape(defined.get(index)))
            );
    }

    /**
     * Tells whether the first word of the use stands where the author chose its case.
     *
     * @return whether the position of the first word leaves its case to the author
     */
    boolean chosenFirst() {
        return !this.words().getFirst().neutral();
    }

    /**
     * Gives the use as the line writes it.
     *
     * @return the written use
     */
    String written() {
        return this.line().text().substring(this.start(), this.end());
    }

    /**
     * Raises a finding about the use.
     *
     * @param message what the rule objects to
     * @return the finding, placed at the use
     */
    Finding found(String message) {
        SourceSpan span = new SourceSpan(
            this.line().path(), this.line().number(), this.start() + 1, this.line().number(), this.end()
        );
        return new Finding(span, message, Optional.empty());
    }

    /**
     * Blanks the use in a line of wording, which keeps every other character at its column.
     *
     * @param text the wording of the line the use is written on
     * @return the same wording with the use blanked
     */
    String blanked(String text) {
        return text.substring(0, this.start()) + " ".repeat(this.end() - this.start()) + text.substring(this.end());
    }

    private int start() {
        return this.words().getFirst().start();
    }

    private int end() {
        return this.words().getLast().end();
    }

    /**
     * One word of a use.
     *
     * @param written the letters of the word
     * @param start   the zero-based column the word starts at
     * @param end     the zero-based column after the word and an apostrophe with its ending
     * @param neutral whether the position of the word dictates its case
     */
    record Word(String written, int start, int end, boolean neutral) {

        /**
         * Reads one word a line writes.
         *
         * @param found the word as the word pattern of a term found it
         * @param cut   the cutting of the line, which knows where the line dictates the case of a word
         * @return the word
         */
        static Word of(MatchResult found, TermCut cut) {
            return new Word(found.group(1), found.start(1), found.end(), cut.neutral(found.start(1)));
        }
    }
}

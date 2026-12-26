package eu.ciechanowiec.adocent.rule.readability;

import java.util.List;

/**
 * The counts the mean paragraph length is taken from, for one paragraph or for several together.
 *
 * @param words      how many words the paragraphs write
 * @param paragraphs how many paragraphs there are
 */
record WordTally(long words, long paragraphs) implements Tally<WordTally> {

    /**
     * Adds the counts of several paragraphs together.
     *
     * @param parts the counts of each paragraph
     * @return the counts of all of them
     */
    static WordTally sum(List<WordTally> parts) {
        return new WordTally(
            parts.stream().mapToLong(WordTally::words).sum(),
            parts.stream().mapToLong(WordTally::paragraphs).sum()
        );
    }

    @Override
    public WordTally without(WordTally part) {
        return new WordTally(this.words() - part.words(), this.paragraphs() - part.paragraphs());
    }

    @Override
    public double value() {
        return this.empty() ? 0 : (double) this.words() / this.paragraphs();
    }

    @Override
    public boolean empty() {
        return this.words() == 0 || this.paragraphs() == 0;
    }
}

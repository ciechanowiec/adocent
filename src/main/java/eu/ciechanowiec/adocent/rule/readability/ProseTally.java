package eu.ciechanowiec.adocent.rule.readability;

import eu.ciechanowiec.adocent.document.wording.WordedSpan;
import eu.ciechanowiec.adocent.facts.Paragraph;
import java.util.List;

/**
 * The counts the readability index is taken from, for one paragraph or for several together.
 *
 * @param words     how many words the sentences write
 * @param lengthy   how many of those words run longer than six letters
 * @param sentences how many sentences there are
 */
record ProseTally(long words, long lengthy, long sentences) implements Tally<ProseTally> {

    /**
     * Counts the prose of one paragraph.
     *
     * @param paragraph the paragraph to count
     * @param wording   the author-written wording of the paragraph
     * @return the counts of the paragraph
     */
    static ProseTally of(Paragraph paragraph, WordedSpan wording) {
        List<String> words = ProseMeasure.words(paragraph.sentences(), wording);
        return new ProseTally(words.size(), ProseMeasure.lengthy(words), paragraph.sentences().size());
    }

    /**
     * Adds the counts of several paragraphs together.
     *
     * @param parts the counts of each paragraph
     * @return the counts of all of them
     */
    static ProseTally sum(List<ProseTally> parts) {
        return new ProseTally(
            parts.stream().mapToLong(ProseTally::words).sum(),
            parts.stream().mapToLong(ProseTally::lengthy).sum(),
            parts.stream().mapToLong(ProseTally::sentences).sum()
        );
    }

    @Override
    public ProseTally without(ProseTally part) {
        return new ProseTally(
            this.words() - part.words(), this.lengthy() - part.lengthy(), this.sentences() - part.sentences()
        );
    }

    @Override
    public double value() {
        return this.empty() ? 0 : ProseMeasure.index(this.words(), this.lengthy(), this.sentences());
    }

    @Override
    public boolean empty() {
        return this.words() == 0 || this.sentences() == 0;
    }
}

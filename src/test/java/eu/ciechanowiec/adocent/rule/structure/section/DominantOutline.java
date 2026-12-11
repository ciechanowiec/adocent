package eu.ciechanowiec.adocent.rule.structure.section;

import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.message.StructureHeadingMessage;
import eu.ciechanowiec.adocent.wording.WordingCatalog;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

/**
 * Outlines whose sections hold exactly the words a scenario about proportions asks for.
 *
 * <p>The prose is one word repeated, ten to a line, so the words a section holds are the words the
 * scenario wrote. Headings are numbered so that no two siblings share a title. The largest subsection
 * is always the third, and it holds two subsections of its own that split its words evenly, so no
 * single body passes the section body cap.
 *
 * @param language the document language
 * @param header   the document title line
 * @param word     the word the prose repeats
 * @param topic    the word every heading opens with
 */
record DominantOutline(Language language, String header, String word, String topic) {

    static final int RATIO = 5;

    static final int WEIGHT = 1200;

    static final int MINOR = 100;

    static final int SMALLEST = 10;

    static final String BLANK = "\n\n";

    static final String SECTION = "==";

    static final String SUBSECTION = "===";

    static final String NESTED = "====";

    static final String DEEPEST = "=====";

    private static final int PER_LINE = 10;

    /**
     * Gives the message the rule raises under the built-in ratio.
     *
     * @param words   the words of the largest subsection
     * @param sibling the words of the next largest
     * @return the message, in the language of the outline
     */
    String expected(long words, long sibling) {
        return this.expected(words, sibling, RATIO);
    }

    /**
     * Gives the message the rule raises under a given ratio.
     *
     * @param words   the words of the largest subsection
     * @param sibling the words of the next largest
     * @param ratio   the ratio in force
     * @return the message, in the language of the outline
     */
    String expected(long words, long sibling, int ratio) {
        return WordingCatalog.carried().formatted(
            StructureHeadingMessage.DOMINANT_SUBSECTION, this.language(), words, ratio, sibling
        );
    }

    /**
     * Gives a document holding one top-level section that holds the given subsections.
     *
     * @param subsections the subsections, each written as {@link #minor} or {@link #dominant} writes it
     * @return the document
     */
    String parent(String... subsections) {
        return this.document(this.heading(SECTION, 0) + BLANK + String.join(BLANK, subsections));
    }

    /**
     * Gives a document holding the given blocks after its title.
     *
     * @param blocks the blocks, separated by a blank line
     * @return the document
     */
    String document(String... blocks) {
        return this.header() + BLANK + String.join(BLANK, blocks) + "\n";
    }

    /**
     * Gives a subsection without subsections of its own.
     *
     * @param number the number in its heading
     * @param words  the words it holds, where zero writes the heading alone
     * @return the subsection
     */
    String minor(int number, int words) {
        String heading = this.heading(SUBSECTION, number);
        return words == 0 ? heading : heading + BLANK + this.words(words);
    }

    /**
     * Gives the third subsection, holding the given words split between two subsections of its own.
     *
     * @param words the words it holds
     * @return the subsection
     */
    String dominant(int words) {
        int first = words / 2;
        return String.join(
            BLANK, this.heading(SUBSECTION, 3), this.heading(NESTED, 4), this.words(first),
            this.heading(NESTED, 5), this.words(words - first)
        );
    }

    /**
     * Gives one heading.
     *
     * @param marks  the equals signs of its level
     * @param number the number after the topic
     * @return the heading line
     */
    String heading(String marks, int number) {
        return "%s %s %d".formatted(marks, this.topic(), number);
    }

    /**
     * Gives the given number of words, ten to a line.
     *
     * @param count how many words to write
     * @return the prose
     */
    String words(int count) {
        return IntStream.range(0, count)
            .mapToObj(at -> this.word() + (at % PER_LINE == PER_LINE - 1 ? "\n" : " "))
            .collect(Collectors.joining())
            .strip();
    }
}

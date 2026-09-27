package eu.ciechanowiec.adocent.rule.terminology;

import eu.ciechanowiec.adocent.facts.SourceLine;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;
import java.util.stream.IntStream;

/**
 * A run of term words one line writes, and the occurrences of terms it can hold.
 *
 * <p>A run is often longer than the term it writes. A modifier the author adds to a term joins the
 * run, and so does a verb the dictionary also reads as a noun, as in "the cache keeps copies". Every
 * stretch of at least two words of the run is therefore an occurrence of a term. No occurrence starts
 * or ends inside a hyphenated compound, because "long-term plan" doesn't write the term "long term".
 *
 * @param line  the line the run is written on, masked down to author wording
 * @param words the words of the run, at least two
 */
record TermRun(SourceLine line, List<TermWord> words) {

    private static final String HYPHEN = "-";

    private static final String JOINING = "(?:of|for|and|de|des|du|la|le|di|da|del|della|von|van|der)";

    private static final Pattern NAME_BEFORE = Pattern.compile("\\p{Lu}[\\p{L}\\p{N}]* " + JOINING + " $");

    private static final Pattern NAME_AFTER = Pattern.compile("^ " + JOINING + " \\p{Lu}");

    TermRun {
        words = List.copyOf(words);
    }

    @Override
    public List<TermWord> words() {
        return List.copyOf(this.words);
    }

    /**
     * Gives the occurrences the run holds, the longest first and, among equally long ones, the
     * earliest first.
     *
     * @return the occurrences of at least two words
     */
    List<TermSpan> spans() {
        int size = this.words().size();
        return IntStream.range(2, size + 1)
            .map(length -> size + 2 - length)
            .boxed()
            .flatMap(
                length -> IntStream.rangeClosed(0, size - length)
                    .filter(first -> this.whole(first, length))
                    .mapToObj(first -> this.span(first, length))
            )
            .toList();
    }

    /**
     * Gives the same run with the words the document inflects compared by their base names.
     *
     * @param bases the base name of each inflected form of a name the dictionary doesn't know
     * @return the run with those words compared by their base names
     */
    TermRun comparedAs(Map<String, String> bases) {
        List<TermWord> based = this.words().stream()
            .map(word -> word.comparedAs(bases.getOrDefault(word.lemma(), word.lemma())))
            .toList();
        return new TermRun(this.line(), based);
    }

    private TermSpan span(int first, int length) {
        List<TermWord> stretch = this.words().subList(first, first + length);
        return new TermSpan(this.line(), stretch, this.embedded(first, length));
    }

    /*
     * A stretch next to another capitalized word is part of a longer name, as "Cloud Storage" is part
     * of "Google Cloud Storage", so its case is the case of that name rather than of the stretch. A
     * name also continues across a short joining word, as "UCI Request" does in "UCI Request for
     * Proposal".
     */
    private boolean embedded(int first, int length) {
        int after = first + length;
        boolean before = first > 0 && this.words().get(first - 1).naming();
        boolean following = after < this.words().size() && this.words().get(after).naming();
        return before || following || this.joinedName(first, after - 1);
    }

    private boolean joinedName(int first, int last) {
        String text = this.line().text();
        TermWord opening = this.words().get(first);
        TermWord closing = this.words().get(last);
        boolean preceded = opening.capitalized() && NAME_BEFORE.matcher(text.substring(0, opening.start())).find();
        boolean followed = closing.capitalized() && NAME_AFTER.matcher(text.substring(closing.end())).find();
        return preceded || followed;
    }

    private boolean whole(int first, int length) {
        int after = first + length;
        boolean opens = first == 0 || !HYPHEN.equals(this.words().get(first).joint());
        boolean closes = after == this.words().size() || !HYPHEN.equals(this.words().get(after).joint());
        return opens && closes;
    }
}

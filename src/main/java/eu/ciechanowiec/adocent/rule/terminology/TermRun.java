package eu.ciechanowiec.adocent.rule.terminology;

import eu.ciechanowiec.adocent.facts.SourceLine;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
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

    /*
     * The short words a longer name keeps in lowercase between its capitalized words, in English and
     * in Polish, as in "the Preservation of the Ozone Layer", "Urząd do Spraw Kombatantów i Osób
     * Represjonowanych", "Centralna Ewidencja i Informacja o Działalności Gospodarczej" or "Sąd
     * Rejonowy w Gliwicach".
     */
    private static final String LINKING
        = "(?:of|for|and|the|de|des|du|la|le|di|da|del|della|von|van|der|i|oraz|do|dla|o|w|we)";

    private static final Pattern RUN_BEFORE = Pattern.compile(
        "(\\p{Lu}[\\p{L}\\p{N}]*)(?: " + LINKING + ")+ $"
    );

    private static final Pattern RUN_AFTER = Pattern.compile("^(?: " + LINKING + ")+ \\p{Lu}");

    private static final Pattern LABEL_AFTER = Pattern.compile(
        "^(?:\\s+\\p{Lu}[\\p{L}\\p{N}'\\u2019-]*){0,5}[:.](?:\\s|$)"
    );

    private static final String SKIPPED = " \t*_\"'([-=#+";

    private static final String OPENING = ".!?:|";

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
            ).toList();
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
     * Proposal", and across a sequence of the short words a name keeps in lowercase, provided the
     * capitalized word on the other side stands in the middle of a sentence, where its capital is the
     * author's choice.
     */
    private boolean embedded(int first, int length) {
        int after = first + length;
        boolean before = first > 0 && this.words().get(first - 1).naming();
        boolean following = after < this.words().size() && this.words().get(after).naming();
        boolean named = before || following || this.openedName(first, after - 1);
        return named || this.joinedName(first, after - 1) || this.linkedName(first, after - 1);
    }

    /*
     * A name can open a sentence with a word whose capital the position dictates, as "Naczelny" opens
     * "Naczelny Sąd Administracyjny orzekł", so a stretch written with capitals by choice directly after
     * such a word is still part of the longer name. A word that may also be a verb, as "Use" in "Use Plain
     * Language", opens the sentence with an instruction instead. A label of capitalized words that opens a list item
     * and ends with a colon or a period is written in title case instead, so its words form no name.
     */
    private boolean openedName(int first, int last) {
        TermWord opening = this.words().get(Math.max(0, first - 1));
        boolean opened = first > 0 && opening.capitalized() && opening.neutral() && opening.nominal();
        boolean chosen = this.words().get(first).capitalized() && !this.words().get(first).neutral();
        String rest = this.line().text().substring(this.words().get(last).end());
        return opened && chosen && !LABEL_AFTER.matcher(rest).find();
    }

    private boolean linkedName(int first, int last) {
        String text = this.line().text();
        TermWord opening = this.words().get(first);
        TermWord closing = this.words().get(last);
        Matcher preceding = RUN_BEFORE.matcher(text.substring(0, opening.start()));
        boolean preceded = opening.capitalized() && preceding.find() && continues(text, preceding.start(1));
        boolean followed = closing.capitalized() && RUN_AFTER.matcher(text.substring(closing.end())).find();
        return preceded || followed;
    }

    /**
     * Tells whether the word starting at the given column opens neither its line, a sentence, a list
     * item nor a table cell. At such an opening its capital belongs to the position rather than to a
     * name.
     *
     * @param text  the line
     * @param start the zero-based column the word starts at
     * @return whether the word continues the line, sentence, list item or cell it stands in
     */
    static boolean continues(String text, int start) {
        int before = start - 1;
        while (before >= 0 && SKIPPED.indexOf(text.charAt(before)) >= 0) {
            before--;
        }
        return before >= 0 && OPENING.indexOf(text.charAt(before)) < 0;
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

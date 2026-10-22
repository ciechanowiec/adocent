package eu.ciechanowiec.adocent.rule.terminology;

import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.SourceLine;
import eu.ciechanowiec.adocent.facts.SourceSpan;
import java.text.Normalizer;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.function.Function;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

/**
 * One occurrence of a multi-word term, read as what two occurrences of the same term are compared by.
 *
 * <p>The key is the sequence of dictionary forms, so two occurrences that differ only in inflection,
 * plural or the articles around them have the same key. What they may not differ in is what the
 * author chose: the case of a word the language leaves free, the hyphen or space joining two words
 * while grammatical possession retains the same term.
 *
 * @param line     the line the occurrence is written on, masked down to author wording
 * @param words    the words of the occurrence, at least two
 * @param embedded whether the occurrence is part of a longer capitalized name, whose case it follows
 */
record TermSpan(SourceLine line, List<TermWord> words, boolean embedded) {

    private static final String CAPITALIZED = "\\p{Lu}[\\p{L}\\p{N}'\\u2019-]*";

    private static final Pattern LABEL_BEFORE = Pattern.compile(
        "^\\s*(?:\\.+|\\*+|-)\\s+(?:" + CAPITALIZED + "\\s+){0,5}$"
    );

    private static final Pattern LABEL_AFTER = Pattern.compile("^(?:\\s+" + CAPITALIZED + "){0,5}[:.](?:\\s|$)");

    TermSpan {
        words = List.copyOf(words);
    }

    @Override
    public List<TermWord> words() {
        return List.copyOf(this.words);
    }

    /**
     * Gives the sequence of dictionary forms that identifies the term.
     *
     * @return the forms, separated by spaces
     */
    String key() {
        return this.joined(TermWord::lemma);
    }

    /**
     * Gives the dictionary forms in alphabetical order, which is the same for two word orders.
     *
     * @return the sorted forms, separated by spaces
     */
    String orderKey() {
        return this.words().stream().map(TermWord::lemma).sorted().collect(Collectors.joining(" "));
    }

    /**
     * Gives the lowercase written words with their diacritics removed.
     *
     * @return the folded words, separated by spaces
     */
    String foldKey() {
        return folded(this.lowered());
    }

    /**
     * Gives the lowercase written words.
     *
     * @return the words, separated by spaces
     */
    String lowered() {
        return this.joined(word -> word.written().toLowerCase(Locale.ROOT));
    }

    /**
     * Gives what joins each word to the previous one.
     *
     * @return a space or a hyphen for every word after the first
     */
    List<String> joints() {
        return this.words().stream().skip(1).map(TermWord::joint).toList();
    }

    /**
     * Tells whether the case of every word is the author's choice.
     *
     * @return whether no word stands where its case is dictated, nor inside a longer name
     */
    boolean cased() {
        return !this.embedded() && this.words().stream().noneMatch(TermWord::neutral);
    }

    /**
     * Tells whether the occurrence stands in a label of capitalized words that opens a list item
     * and ends with a colon or a period, as "Research Projects" does in {@code . Intramural Research
     * Projects: Plans ...}. Such a label is written in the case of a title rather than of a
     * sentence, so it says nothing about the case the document writes the term in.
     *
     * @return whether the occurrence is part of such a label
     */
    boolean labeled() {
        String text = this.line().text();
        String before = text.substring(0, this.words().getFirst().start());
        String after = text.substring(this.words().getLast().end());
        return LABEL_BEFORE.matcher(before).matches() && LABEL_AFTER.matcher(after).find();
    }

    /**
     * Tells whether the dictionary knows every word.
     *
     * @return whether every word has a dictionary reading
     */
    boolean known() {
        return this.words().stream().allMatch(TermWord::known);
    }

    /**
     * Tells whether a changed spelling lacks a dictionary-backed inflection of the chosen word.
     *
     * <p>An unchanged name needs no dictionary entry. A changed word needs a reading on both sides
     * and the same dictionary form, so unfamiliar neighbors cannot turn inflection into a typo or
     * excuse a spelling change in another unfamiliar word.
     *
     * @param chosen the occurrence with the same words after diacritics are removed
     * @return whether a difference remains after accepting case and dictionary-backed inflection
     */
    boolean misspelledOtherwise(TermSpan chosen) {
        return IntStream.range(0, this.words().size()).anyMatch(
            index -> {
                TermWord current = this.words().get(index);
                TermWord previous = chosen.words().get(index);
                boolean sameSpelling = current.written().equalsIgnoreCase(previous.written());
                boolean inflection = current.known() && previous.known() && current.lemma().equals(previous.lemma());
                return !sameSpelling && !inflection;
            }
        );
    }

    /**
     * Tells whether the occurrence is a name: two adjacent capitalized words, at least one of them
     * capitalized by choice rather than by position.
     *
     * @return whether the occurrence writes a name
     */
    boolean named() {
        return IntStream.range(1, this.words().size()).anyMatch(this::capitalizedPair);
    }

    /**
     * Tells whether a word whose case is the author's choice is written in another case than in the
     * given occurrence.
     *
     * @param chosen an occurrence of the same term with every word cased by choice
     * @return whether the two occurrences differ in case
     */
    boolean casedOtherwise(TermSpan chosen) {
        return !this.embedded() && IntStream.range(0, this.words().size())
            .filter(index -> !this.words().get(index).neutral())
            .anyMatch(index -> !this.words().get(index).shape().equals(chosen.words().get(index).shape()));
    }

    /**
     * Gives the occurrence as the line writes it.
     *
     * @return the written occurrence
     */
    String written() {
        return this.line().text().substring(this.words().getFirst().start(), this.words().getLast().end());
    }

    /**
     * Gives the place the occurrence is written at.
     *
     * @return the source span of the occurrence
     */
    SourceSpan span() {
        return new SourceSpan(
            this.line().path(), this.line().number(), this.words().getFirst().start() + 1, this.line().number(),
            this.words().getLast().end()
        );
    }

    /**
     * Tells whether two fragments share characters of the same physical source line.
     *
     * <p>Overlapping fragments reuse authored words, so they cannot establish two independently
     * chosen word orders. Identical columns on different lines or in different included files are
     * separate occurrences.
     *
     * @param other the fragment to compare
     * @return whether the source character ranges overlap
     */
    boolean overlaps(TermSpan other) {
        boolean sameLine = this.line().path().equals(other.line().path())
            && this.line().number() == other.line().number();
        boolean columnsOverlap = this.words().getFirst().start() < other.words().getLast().end()
            && other.words().getFirst().start() < this.words().getLast().end();
        return sameLine && columnsOverlap;
    }

    /**
     * Raises a finding about the occurrence.
     *
     * @param message what the rule objects to
     * @return the finding, placed at the occurrence
     */
    Finding found(String message) {
        return new Finding(this.span(), message, Optional.empty());
    }

    private boolean capitalizedPair(int index) {
        TermWord before = this.words().get(index - 1);
        TermWord after = this.words().get(index);
        boolean chosen = !before.neutral() || !after.neutral();
        return before.capitalized() && after.capitalized() && chosen;
    }

    private String joined(Function<TermWord, String> form) {
        return this.words().stream().map(form).collect(Collectors.joining(" "));
    }

    private static String folded(String text) {
        return Normalizer.normalize(text, Normalizer.Form.NFD).replaceAll("\\p{M}", "").replace('ł', 'l');
    }
}

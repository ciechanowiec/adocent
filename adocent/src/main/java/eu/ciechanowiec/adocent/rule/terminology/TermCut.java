package eu.ciechanowiec.adocent.rule.terminology;

import eu.ciechanowiec.adocent.facts.Language;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.regex.MatchResult;
import java.util.regex.Pattern;

/**
 * The cutting of one line into runs of term words.
 *
 * <p>A run is a sequence of words that the dictionary reads as nouns or adjectives, or doesn't know,
 * joined by a single space or a hyphen. Anything else between two words ends the run: punctuation, a
 * number, a function word, a stretch the author-wording view blanked out, or more than one space.
 *
 * <p>An English possessive stays inside the run as a marker after its word, and so does the word
 * {@code own} that follows one. A Polish inflectional ending written after an apostrophe belongs to
 * the name it inflects. Any other apostrophe ends the word before it.
 *
 * <p>The case of a word is the author's choice unless its position dictates it: at the start of the
 * line, a sentence, a list item, a callout or a table cell, after a colon, after a label opening a
 * list item and ending in a dash, as {@code Weather} in {@code . Heat sources -- Weather reports lag},
 * inside one of the labels of the line or anywhere on a line whose markup dictates the case of all its
 * words.
 *
 * @param line    the line being cut
 * @param text    the wording of the line with its quotations blanked out
 * @param reading the reading of words in the document's language
 * @param labels  the stretches of the line whose markup dictates their case, each in its first group
 */
record TermCut(TermLine line, String text, TermReading reading, List<MatchResult> labels) {

    /*
     * A word as a line writes it, with an apostrophe and the ending after it. The letters of the word
     * are the first group.
     */
    static final Pattern WRITTEN_WORD = Pattern.compile("(\\p{L}[\\p{L}\\p{N}]*)(?:(['\\u2019])(\\p{L}*))?");

    private static final String OWN = "own";

    private static final String SPACE = " ";

    private static final String HYPHEN = "-";

    private static final String SKIPPED = " \t*_\"'([-=#+";

    private static final String OPENING = ".!?:|";

    /*
     * What stands before a word that opens a sentence after a dash label of a list item or after the
     * marker of a callout.
     */
    private static final Pattern LABELED = Pattern.compile(
        "\\s*(?:[.*]+|-)\\s+[^.!?:;,]+?\\s(?:\\u2014|\\u2013|--)\\s+|\\s*<(?:\\d+|\\.)>\\s+"
    );

    TermCut {
        labels = List.copyOf(labels);
    }

    @Override
    public List<MatchResult> labels() {
        return List.copyOf(this.labels);
    }

    /**
     * Cuts the line.
     *
     * @return the runs of at least two term words, in the order the line writes them
     */
    List<List<TermWord>> runs() {
        List<List<TermWord>> runs = new ArrayList<>();
        List<TermWord> run = new ArrayList<>();
        for (MatchResult found : WRITTEN_WORD.matcher(this.text()).results().toList()) {
            run = this.extended(run, found, runs);
        }
        runs.add(run);
        return runs.stream().filter(cut -> cut.size() > 1).toList();
    }

    private List<TermWord> extended(List<TermWord> run, MatchResult found, List<List<TermWord>> runs) {
        String gap = run.isEmpty() ? "" : this.text().substring(run.getLast().end(), found.start());
        Optional<TermWord> owned = owned(run, found, gap);
        owned.ifPresent(word -> run.set(run.size() - 1, word));
        return owned.isPresent() ? run : appended(run, this.word(found), gap, runs);
    }

    private static Optional<TermWord> owned(List<TermWord> run, MatchResult found, String gap) {
        boolean following = !run.isEmpty() && SPACE.equals(gap);
        return Optional.of(run)
            .filter(_ -> following && OWN.equals(found.group(1)))
            .map(List::getLast)
            .filter(last -> !last.marker().isEmpty())
            .map(last -> last.marked(last.marker() + SPACE + OWN, found.end()));
    }

    private static List<TermWord> appended(
        List<TermWord> run, Optional<TermWord> word, String gap, List<List<TermWord>> runs
    ) {
        boolean joined = word.isPresent() && joins(run, gap);
        List<TermWord> continued = joined ? run : closed(run, runs);
        word.map(found -> joined ? found.joinedBy(gap) : found).ifPresent(continued::add);
        return continued;
    }

    private static List<TermWord> closed(List<TermWord> run, List<List<TermWord>> runs) {
        runs.add(run);
        return new ArrayList<>();
    }

    private static boolean joins(List<TermWord> run, String gap) {
        boolean spaced = SPACE.equals(gap);
        boolean hyphenated = HYPHEN.equals(gap) && !run.isEmpty() && run.getLast().marker().isEmpty();
        return !run.isEmpty() && (spaced || hyphenated);
    }

    private Optional<TermWord> word(MatchResult found) {
        String letters = found.group(1);
        boolean english = this.reading().language() == Language.ENGLISH;
        return Optional.ofNullable(found.group(3))
            .or(() -> Optional.of(""))
            .filter(ending -> !english || ending.isEmpty() || "s".equals(ending))
            .flatMap(_ -> this.reading().lemma(letters))
            .map(lemma -> this.word(found, lemma, english));
    }

    private TermWord word(MatchResult found, String lemma, boolean english) {
        String letters = found.group(1);
        String marker = marker(found, english);
        boolean ended = Optional.ofNullable(found.group(3)).filter(ending -> !ending.isEmpty()).isPresent();
        boolean inflected = !english && ended;
        int end = marker.isEmpty() && !inflected ? found.end(1) : found.end();
        boolean neutral = this.neutral(found.start());
        TermSense sense = this.reading().sense(letters);
        return new TermWord(letters, found.start(), end, lemma, sense, new TermSetting(neutral, "", marker));
    }

    private static String marker(MatchResult found, boolean english) {
        return english && possessive(found) ? found.group(2) + ending(found) : "";
    }

    private static boolean possessive(MatchResult found) {
        String ending = ending(found);
        boolean plural = found.group(1).toLowerCase(Locale.ROOT).endsWith("s") && ending.isEmpty();
        boolean apostrophe = Optional.ofNullable(found.group(2)).isPresent();
        return apostrophe && ("s".equals(ending) || plural);
    }

    private static String ending(MatchResult found) {
        return Optional.ofNullable(found.group(3)).orElse("");
    }

    /**
     * Tells whether the position of the word starting at the given column dictates its case.
     *
     * @param start the zero-based column the word starts at
     * @return whether the case of a word there is not the author's choice
     */
    boolean neutral(int start) {
        boolean labeled = this.labels().stream().anyMatch(label -> label.start(1) <= start && start < label.end(1));
        return this.line().dictated() || this.opening(start) || labeled;
    }

    private boolean opening(int start) {
        return LABELED.matcher(this.text().substring(0, start)).matches() || this.punctuated(start);
    }

    private boolean punctuated(int start) {
        int before = start - 1;
        while (before >= 0 && SKIPPED.indexOf(this.text().charAt(before)) >= 0) {
            before--;
        }
        return before < 0 || OPENING.indexOf(this.text().charAt(before)) >= 0;
    }
}

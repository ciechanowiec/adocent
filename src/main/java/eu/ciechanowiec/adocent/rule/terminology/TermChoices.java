package eu.ciechanowiec.adocent.rule.terminology;

import eu.ciechanowiec.adocent.facts.Language;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.BinaryOperator;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;

/**
 * The form a document chose for each of its multi-word terms.
 *
 * <p>The first occurrence of a term chooses its form. For case, only an occurrence whose every word
 * is cased by choice can choose, because a word at the start of a sentence, in a heading or in a
 * bold label opening a list item shows the case of its position rather than of the term. Among
 * those occurrences, the case the document writes most often in the middle of a sentence, outside
 * a label of capitalized words opening a list item, is the choice, so one capitalized occurrence
 * ahead of several lowercase ones is the occurrence reported. Of two equally frequent cases that
 * differ only in capitalized words the other writes in lowercase, the lowercase one wins, because a
 * capital the document writes no more often than the lowercase form is the departure from it.
 * Otherwise the earliest of equally frequent cases wins. For diacritics,
 * the first occurrence the dictionary knows every word of chooses, because the misspelled form is
 * never the choice.
 *
 * @param first   the first occurrence of each term
 * @param cased   the first occurrence of each term in its most frequent case, among occurrences with
 *                every word cased by choice
 * @param ordered the first named occurrence of each set of words, in any order
 * @param spelled the first occurrence of each spelling without diacritics
 * @param polish  whether the document is Polish
 */
record TermChoices(
    Map<String, TermSpan> first, Map<String, TermSpan> cased, Map<String, TermSpan> ordered,
    Map<String, TermSpan> spelled, boolean polish
) {

    private static final String CAPITALIZED = "C";

    private static final String LOWERCASE = "l";

    TermChoices {
        first = Map.copyOf(first);
        cased = Map.copyOf(cased);
        ordered = Map.copyOf(ordered);
        spelled = Map.copyOf(spelled);
    }

    @Override
    public Map<String, TermSpan> first() {
        return Map.copyOf(this.first);
    }

    @Override
    public Map<String, TermSpan> cased() {
        return Map.copyOf(this.cased);
    }

    @Override
    public Map<String, TermSpan> ordered() {
        return Map.copyOf(this.ordered);
    }

    @Override
    public Map<String, TermSpan> spelled() {
        return Map.copyOf(this.spelled);
    }

    /**
     * Reads the choices a document made.
     *
     * @param spans    every occurrence of a term, in the order the document writes them
     * @param language the language of the document
     * @return the choices
     */
    static TermChoices of(List<TermSpan> spans, Language language) {
        BinaryOperator<TermSpan> earlier = (chosen, _) -> chosen;
        return new TermChoices(
            chosen(spans.stream(), TermSpan::key, earlier),
            frequent(spans.stream().filter(TermSpan::cased).toList()),
            chosen(spans.stream().filter(TermSpan::named), TermSpan::orderKey, earlier),
            chosen(spans.stream(), TermSpan::foldKey, TermChoices::spelledRight),
            language == Language.POLISH
        );
    }

    /**
     * Finds the choice an occurrence departs from.
     *
     * @param span the occurrence
     * @return the occurrence that made the choice, or nothing when the occurrence follows every choice
     */
    Optional<TermSpan> departed(TermSpan span) {
        return Stream.of(this.joined(span), this.casedOtherwise(span), this.reordered(span), this.misspelled(span))
            .flatMap(Optional::stream)
            .findFirst();
    }

    private Optional<TermSpan> joined(TermSpan span) {
        return Optional.ofNullable(this.first().get(span.key()))
            .filter(chosen -> !chosen.equals(span))
            .filter(chosen -> this.joinedOtherwise(chosen, span));
    }

    /*
     * English hyphenates a compound that modifies a noun and writes the same words open as a noun, as
     * in "a long-term plan" and "in the long term" or "the link-text rule" and "the link text". The
     * joint that ends an English term is where that happens, so only the joints before it are the
     * document's choice.
     */
    private boolean joinedOtherwise(TermSpan chosen, TermSpan span) {
        int compared = this.polish() ? span.joints().size() : span.joints().size() - 1;
        boolean differs = !chosen.joints().subList(0, compared).equals(span.joints().subList(0, compared));
        return differs && headed(chosen, span);
    }

    /*
     * A dictionary reading can't tell "the home page loads", a noun and a verb, from "the home-page
     * load", a noun, so the hyphen or space before a head is compared only where both occurrences
     * write that head in the same form.
     */
    private static boolean headed(TermSpan chosen, TermSpan span) {
        return chosen.words().getLast().written().equalsIgnoreCase(span.words().getLast().written());
    }

    private Optional<TermSpan> casedOtherwise(TermSpan span) {
        return Optional.ofNullable(this.cased().get(span.key()))
            .filter(chosen -> !chosen.equals(span))
            .filter(span::casedOtherwise);
    }

    private Optional<TermSpan> reordered(TermSpan span) {
        return Optional.ofNullable(this.ordered().get(span.orderKey()))
            .filter(_ -> this.polish() && span.named())
            .filter(chosen -> !span.overlaps(chosen))
            .filter(chosen -> !chosen.key().equals(span.key()));
    }

    private Optional<TermSpan> misspelled(TermSpan span) {
        return Optional.ofNullable(this.spelled().get(span.foldKey()))
            .filter(_ -> this.polish())
            .filter(span::misspelledOtherwise)
            .filter(chosen -> !chosen.known() || !span.known());
    }

    private static TermSpan spelledRight(TermSpan chosen, TermSpan later) {
        return chosen.known() || !later.known() ? chosen : later;
    }

    /*
     * The occurrences of one term are counted by the case of their words, and the term takes the
     * earliest occurrence of the case counted most often. An occurrence in a label opening a list
     * item is written in the case of a title, so it is not counted, although it can still be the
     * occurrence reported.
     */
    private static Map<String, TermSpan> frequent(List<TermSpan> cased) {
        Map<String, Long> counts = cased.stream()
            .filter(span -> !span.labeled())
            .collect(Collectors.groupingBy(TermChoices::casing, Collectors.counting()));
        BinaryOperator<TermSpan> commoner = (chosen, later) -> commoner(counts, chosen, later);
        return chosen(cased.stream(), TermSpan::key, commoner);
    }

    private static TermSpan commoner(Map<String, Long> counts, TermSpan chosen, TermSpan later) {
        long earlier = count(counts, chosen);
        long next = count(counts, later);
        boolean oftener = next > earlier;
        boolean lowercase = next == earlier && lowered(chosen, later);
        return oftener || lowercase ? later : chosen;
    }

    /*
     * The later occurrence writes in lowercase a word the chosen one capitalizes, and every other word
     * as the chosen one does. A word in capitals is an acronym, whose lowercase spelling is no
     * likelier to be the document's choice, so it has to match.
     */
    private static boolean lowered(TermSpan chosen, TermSpan later) {
        List<String> before = chosen.words().stream().map(TermWord::shape).toList();
        List<String> after = later.words().stream().map(TermWord::shape).toList();
        boolean kept = IntStream.range(0, before.size()).allMatch(
            index -> before.get(index).equals(after.get(index)) || lowered(before.get(index), after.get(index))
        );
        return kept && !before.equals(after);
    }

    private static boolean lowered(String before, String after) {
        return CAPITALIZED.equals(before) && LOWERCASE.equals(after);
    }

    private static long count(Map<String, Long> counts, TermSpan span) {
        return counts.getOrDefault(casing(span), 0L);
    }

    private static String casing(TermSpan span) {
        return span.key() + "|" + span.words().stream().map(TermWord::shape).collect(Collectors.joining());
    }

    private static Map<String, TermSpan> chosen(
        Stream<TermSpan> spans, Function<TermSpan, String> key, BinaryOperator<TermSpan> choice
    ) {
        return spans.collect(Collectors.toMap(key, Function.identity(), choice));
    }
}

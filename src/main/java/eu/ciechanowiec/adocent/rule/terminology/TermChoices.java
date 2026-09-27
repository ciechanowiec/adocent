package eu.ciechanowiec.adocent.rule.terminology;

import eu.ciechanowiec.adocent.facts.Language;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.BinaryOperator;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * The form a document chose for each of its multi-word terms.
 *
 * <p>The first occurrence of a term chooses its form. For case, only an occurrence whose every word
 * is cased by choice can choose, because a word at the start of a sentence or in a heading shows the
 * case of its position rather than of the term. For diacritics, the first occurrence the dictionary
 * knows every word of chooses, because the misspelled form is never the choice.
 *
 * @param first   the first occurrence of each term
 * @param cased   the first occurrence of each term with every word cased by choice
 * @param ordered the first named occurrence of each set of words, in any order
 * @param spelled the first occurrence of each spelling without diacritics
 * @param polish  whether the document is Polish
 */
record TermChoices(
    Map<String, TermSpan> first, Map<String, TermSpan> cased, Map<String, TermSpan> ordered,
    Map<String, TermSpan> spelled, boolean polish
) {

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
            chosen(spans.stream().filter(TermSpan::cased), TermSpan::key, earlier),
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
            .filter(chosen -> this.joinedOtherwise(chosen, span) || possessedOtherwise(chosen, span));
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

    private static boolean possessedOtherwise(TermSpan chosen, TermSpan span) {
        return chosen.named() && !chosen.markers().equals(span.markers());
    }

    private Optional<TermSpan> casedOtherwise(TermSpan span) {
        return Optional.ofNullable(this.cased().get(span.key()))
            .filter(chosen -> !chosen.equals(span))
            .filter(span::casedOtherwise);
    }

    private Optional<TermSpan> reordered(TermSpan span) {
        return Optional.ofNullable(this.ordered().get(span.orderKey()))
            .filter(_ -> this.polish() && span.named())
            .filter(chosen -> !chosen.key().equals(span.key()));
    }

    private Optional<TermSpan> misspelled(TermSpan span) {
        return Optional.ofNullable(this.spelled().get(span.foldKey()))
            .filter(_ -> this.polish())
            .filter(chosen -> !chosen.lowered().equals(span.lowered()))
            .filter(chosen -> !chosen.known() || !span.known());
    }

    private static TermSpan spelledRight(TermSpan chosen, TermSpan later) {
        return chosen.known() || !later.known() ? chosen : later;
    }

    private static Map<String, TermSpan> chosen(
        Stream<TermSpan> spans, Function<TermSpan, String> key, BinaryOperator<TermSpan> choice
    ) {
        return spans.collect(Collectors.toMap(key, Function.identity(), choice));
    }
}

package eu.ciechanowiec.adocent.rule.terminology;

import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.message.TerminologyMessage;
import eu.ciechanowiec.adocent.rule.EarlierPlace;
import eu.ciechanowiec.adocent.rule.wording.AcronymExpansion;
import eu.ciechanowiec.adocent.rule.wording.AcronymExpansions;
import eu.ciechanowiec.adocent.rule.wording.AcronymOccurrences;
import eu.ciechanowiec.adocent.rule.wording.ExpansionScopes;
import eu.ciechanowiec.adocent.rule.wording.WordReadings;
import eu.ciechanowiec.adocent.wording.WordingCatalog;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.regex.MatchResult;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;

/**
 * The expansions that break the one established form of an acronym introduction.
 *
 * <p>Inside one scope, a top-level section or the whole document, an acronym is expanded once, in the
 * form {@code full name (ACRONYM)}, and afterwards only the acronym is written. An expansion in
 * another form, a second expansion in the same scope and the full name written again after the
 * expansion are each reported with the form the writer uses instead. An acronym that needs no
 * expansion is reported wherever it is expanded.
 *
 * <p>The full name is found again where each of its words, in the same order, has a dictionary base
 * form of the expansion's word at that place, apart from letter case and line breaks. So
 * {@code Rzecznika Praw Obywatelskich} repeats {@code Rzecznik Praw Obywatelskich (RPO)}. A word the
 * dictionary doesn't know is its own base form, so it repeats only its own spelling.
 *
 * @param wording     the author-written wording in the offset space of the expansions
 * @param expansions  the expansions of acronyms the rule checks
 * @param scopes      the scopes the document divides its introductions into
 * @param occurrences the acronym occurrences that place an offset in its source
 * @param readings    the dictionary readings of the document's language
 */
record AcronymRepetitions(
    String wording, List<AcronymExpansion> expansions, ExpansionScopes scopes, AcronymOccurrences occurrences,
    WordReadings readings
) {

    private static final WordingCatalog WORDING = WordingCatalog.carried();

    private static final Pattern SPACE = Pattern.compile(" ");

    private static final Pattern PLAIN_NAME = Pattern.compile("\\p{L}+(?:[ -]\\p{L}+)*");

    private static final Pattern NAME_WORD = Pattern.compile(
        "(?<![\\p{L}\\p{N}_-])\\p{L}+(?:-\\p{L}+)*(?![\\p{L}\\p{N}_-])"
    );

    private static final Pattern BREAKS = Pattern.compile("\\s+");

    private static final Pattern ANY = Pattern.compile("(?s).+");

    /**
     * Copies the expansions so that the findings read the expansions the rule was given.
     */
    AcronymRepetitions {
        expansions = List.copyOf(expansions);
    }

    /**
     * Gives the findings on expansions that repeat or vary the established form, and on full names
     * written again after their expansion.
     *
     * <p>An acronym better known than its expansion needs none, but the writing guideline leaves the
     * writer free to expand it where the expansion helps the reader, so such an expansion is held to
     * the same form as any other. Its full name may still be written again after it.
     *
     * @param unexpanded the acronyms that need no expansion
     * @return the findings, one for each reported expansion or full name
     */
    Stream<Finding> findings(Collection<String> unexpanded) {
        List<AcronymExpansion> written = this.written().stream().filter(AcronymRepetitions::spelled).toList();
        Stream<Finding> expanded = written.stream().map(
            expansion -> this.repeated(expansion, written).or(() -> this.varied(expansion))
        ).flatMap(Optional::stream);
        List<MatchResult> words = NAME_WORD.matcher(this.wording()).results().toList();
        Stream<Finding> named = written.stream().filter(AcronymExpansion::direct)
            .filter(expansion -> !unexpanded.contains(stem(expansion.term())))
            .flatMap(expansion -> this.renamed(expansion, written, words));
        return Stream.concat(expanded, named);
    }

    /*
     * Several readings can find one expansion, so each acronym position keeps one: the established
     * form before a variant, and the full name of the fewest words, which is the one that spells it.
     */
    List<AcronymExpansion> written() {
        Comparator<AcronymExpansion> preferred = Comparator.comparing(AcronymExpansion::direct)
            .thenComparingInt(AcronymExpansion::first);
        Map<Integer, AcronymExpansion> kept = this.expansions().stream().collect(
            Collectors.toMap(
                AcronymExpansion::offset, Function.identity(),
                (one, other) -> preferred.compare(one, other) >= 0 ? one : other
            )
        );
        return kept.values().stream().sorted(Comparator.comparingInt(AcronymExpansion::offset)).toList();
    }

    private Optional<Finding> repeated(AcronymExpansion expansion, List<AcronymExpansion> written) {
        return written.stream().filter(earlier -> earlier.offset() < expansion.offset())
            .filter(earlier -> stem(earlier.term()).equals(stem(expansion.term())))
            .filter(earlier -> this.scopes().same(earlier.offset(), expansion.offset())).findFirst().map(
                earlier -> this.finding(
                    expansion.offset(), WORDING.formatted(
                        TerminologyMessage.ACRONYM_EXPANDED_AGAIN, this.language(), expansion.term(),
                        this.place(earlier.first(), expansion.offset())
                    )
                )
            );
    }

    private Optional<Finding> varied(AcronymExpansion expansion) {
        return Optional.of(expansion).filter(candidate -> !candidate.direct()).filter(this::domestic).map(
            candidate -> this.finding(
                candidate.offset(), WORDING.formatted(
                    TerminologyMessage.ACRONYM_VARIED, this.language(), candidate.term(), candidate.established()
                )
            )
        );
    }

    /*
     * A full name in another language, as "Certificate Signing Request" after "CSR" in a Polish
     * document, often after a label such as "ang.", can't stand before the acronym in the document's
     * language, so only a name of which the dictionary reads more than half of the words is a variant.
     */
    private boolean domestic(AcronymExpansion expansion) {
        List<String> words = SPACE.splitAsStream(expansion.name()).toList();
        long read = words.stream().filter(word -> !this.readings().of(word).isEmpty()).count();
        return read * 2 > words.size();
    }

    private Stream<Finding> renamed(
        AcronymExpansion expansion, List<AcronymExpansion> written, List<MatchResult> words
    ) {
        if (!PLAIN_NAME.matcher(expansion.name()).matches()) {
            return Stream.empty();
        }
        List<String> parts = SPACE.splitAsStream(expansion.name()).toList();
        Map<String, Set<String>> forms = new HashMap<>();
        return IntStream.rangeClosed(0, words.size() - parts.size())
            .filter(first -> words.get(first).start() > expansion.offset())
            .filter(first -> this.repeats(words.subList(first, first + parts.size()), parts, forms))
            .filter(first -> fullWords(words.subList(first, first + parts.size()), expansion))
            .mapToObj(first -> this.stretch(words.get(first).start(), words.get(first + parts.size() - 1).end()))
            .filter(match -> this.scopes().same(expansion.offset(), match.start()))
            .filter(match -> written.stream().noneMatch(other -> inside(match, other)))
            .filter(match -> this.latest(expansion, written, match))
            .map(
                match -> new Finding(
                    this.occurrences().span(match), WORDING.formatted(
                        TerminologyMessage.ACRONYM_RENAMED, this.language(),
                        BREAKS.matcher(match.group()).replaceAll(" "), expansion.abbreviated(),
                        this.place(expansion.first(), match.start()), expansion.abbreviated()
                    ), Optional.empty()
                )
            );
    }

    /*
     * The dictionary may give an acronym the base form of the word it stands for, as it gives "EKG" that
     * of "elektrokardiogram", so a word that writes the acronym is never a word of its full name.
     */
    private static boolean fullWords(List<MatchResult> words, AcronymExpansion expansion) {
        String acronym = stem(expansion.term());
        return words.stream().noneMatch(word -> stem(word.group()).equalsIgnoreCase(acronym));
    }

    private boolean repeats(List<MatchResult> words, List<String> parts, Map<String, Set<String>> forms) {
        boolean joined = IntStream.range(1, words.size()).allMatch(
            at -> BREAKS.matcher(this.wording().substring(words.get(at - 1).end(), words.get(at).start())).matches()
        );
        return joined && IntStream.range(0, parts.size()).allMatch(
            at -> {
                Set<String> written = forms.computeIfAbsent(words.get(at).group(), this::baseForms);
                return forms.computeIfAbsent(parts.get(at), this::baseForms).stream().anyMatch(written::contains);
            }
        );
    }

    /*
     * A word is its own base form too, so a word the dictionary doesn't know repeats only its spelling.
     */
    private Set<String> baseForms(String word) {
        Stream<String> lemmas = this.readings().of(word).stream().map(WordReadings::lemma)
            .filter(lemma -> !lemma.isEmpty());
        return Stream.concat(Stream.of(word), lemmas).map(form -> form.toLowerCase(Locale.ROOT))
            .collect(Collectors.toUnmodifiableSet());
    }

    private MatchResult stretch(int start, int end) {
        return ANY.matcher(this.wording()).region(start, end).results().findFirst().orElseThrow();
    }

    /*
     * A full name written again answers the latest expansion of its acronym before it in the
     * established form and in its scope, so an earlier expansion leaves it to that one.
     */
    private boolean latest(AcronymExpansion expansion, List<AcronymExpansion> written, MatchResult match) {
        return written.stream().filter(AcronymExpansion::direct)
            .filter(other -> this.scopes().same(other.offset(), match.start()))
            .noneMatch(other -> between(other, expansion, match));
    }

    private static boolean between(AcronymExpansion other, AcronymExpansion expansion, MatchResult match) {
        return stem(other.term()).equals(stem(expansion.term())) && expansion.offset() < other.offset()
            && other.offset() < match.start();
    }

    /*
     * A full name that belongs to an expansion is the expansion itself, before its acronym or, in a
     * variant, in the parentheses after it.
     */
    private static boolean inside(MatchResult match, AcronymExpansion expansion) {
        int end = expansion.offset() + expansion.term().length();
        boolean before = expansion.first() <= match.start() && match.start() < end;
        boolean after = !expansion.direct() && expansion.offset() <= match.start()
            && match.start() <= end + expansion.name().length() + 2;
        return before || after;
    }

    private Finding finding(int offset, String message) {
        return new Finding(this.occurrences().span(offset), message, Optional.empty());
    }

    private String place(int there, int here) {
        return new EarlierPlace(this.occurrences().span(there), this.occurrences().span(here)).said(this.language());
    }

    private Language language() {
        return this.readings().language();
    }

    /*
     * A run of capitalized words before an acronym in parentheses is read as its expansion even when
     * the words don't spell it, as in "Budget (EUR)" in a table header, so only a full name that
     * spells the acronym, after any head word repeated in the parentheses, is reported or searched for.
     */
    private static boolean spelled(AcronymExpansion expansion) {
        long heads = expansion.abbreviated().chars().filter(character -> character == ' ').count();
        String name = SPACE.splitAsStream(expansion.name()).skip(heads).collect(Collectors.joining(" "));
        return AcronymExpansions.matches(name, stem(expansion.term()).replace("-", ""));
    }

    private static String stem(String term) {
        return term.replaceFirst("s$", "");
    }

    /**
     * Tells whether an expansion expands the acronym of a use, a plural ending of either aside.
     *
     * @param expansion the expansion
     * @param use       the acronym as written
     * @return whether both write the same acronym
     */
    static boolean same(AcronymExpansion expansion, MatchResult use) {
        return stem(expansion.term()).equals(stem(use.group()));
    }
}

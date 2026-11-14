package eu.ciechanowiec.adocent.rule.terminology;

import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.TerminologyMessage;
import eu.ciechanowiec.adocent.rule.EarlierPlace;
import eu.ciechanowiec.adocent.rule.wording.AcronymExpansion;
import eu.ciechanowiec.adocent.rule.wording.AcronymExpansions;
import eu.ciechanowiec.adocent.rule.wording.AcronymOccurrences;
import eu.ciechanowiec.adocent.rule.wording.ExpansionScopes;
import eu.ciechanowiec.adocent.rule.wording.WordReadings;
import eu.ciechanowiec.adocent.wording.WordingCatalog;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.regex.MatchResult;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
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
 * <p>The full name is found again only where it is written exactly as in the expansion, apart from
 * letter case and line breaks. An inflected full name, as in a Polish document, is a different form
 * that no reliable reading identifies with the expansion.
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

    /**
     * Copies the expansions so that the findings read the expansions the rule was given.
     */
    AcronymRepetitions {
        expansions = List.copyOf(expansions);
    }

    /**
     * Gives the findings on expansions that need none, repeat or vary the established form, and on
     * full names written again after their expansion.
     *
     * @param unexpanded the acronyms that are never expanded
     * @return the findings, one for each reported expansion or full name
     */
    Stream<Finding> findings(Collection<String> unexpanded) {
        List<AcronymExpansion> written = this.written().stream().filter(AcronymRepetitions::spelled).toList();
        Stream<Finding> expanded = written.stream().map(
            expansion -> this.needless(expansion, unexpanded).or(() -> this.repeated(expansion, written))
                .or(() -> this.varied(expansion))
        ).flatMap(Optional::stream);
        Stream<Finding> named = written.stream().filter(AcronymExpansion::direct)
            .filter(expansion -> !unexpanded.contains(stem(expansion.term())))
            .flatMap(expansion -> this.renamed(expansion, written));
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

    private Optional<Finding> needless(AcronymExpansion expansion, Collection<String> unexpanded) {
        return Optional.of(expansion).filter(candidate -> unexpanded.contains(stem(candidate.term())))
            .map(
                candidate -> this.finding(
                    candidate.offset(), WORDING.formatted(
                        TerminologyMessage.ACRONYM_NEEDLESS, this.language(), candidate.term(), candidate.term()
                    )
                )
            );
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

    private Stream<Finding> renamed(AcronymExpansion expansion, List<AcronymExpansion> written) {
        if (!PLAIN_NAME.matcher(expansion.name()).matches()) {
            return Stream.empty();
        }
        String words = SPACE.splitAsStream(expansion.name()).map(Pattern::quote)
            .collect(Collectors.joining("\\s+"));
        Pattern name = Pattern.compile(
            "(?<![\\p{L}\\p{N}_-])" + words + "(?![\\p{L}\\p{N}_-])", Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE
        );
        return name.matcher(this.wording()).results()
            .filter(match -> match.start() > expansion.offset())
            .filter(match -> this.scopes().same(expansion.offset(), match.start()))
            .filter(match -> written.stream().noneMatch(other -> inside(match, other)))
            .map(
                match -> new Finding(
                    this.occurrences().span(match), WORDING.formatted(
                        TerminologyMessage.ACRONYM_RENAMED, this.language(), match.group(), expansion.abbreviated(),
                        this.place(expansion.first(), match.start()), expansion.abbreviated()
                    ), Optional.empty()
                )
            );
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

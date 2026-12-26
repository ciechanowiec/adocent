package eu.ciechanowiec.adocent.rule.polish;

import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.message.CommonMessage;
import eu.ciechanowiec.adocent.notation.EstablishedAct;
import eu.ciechanowiec.adocent.notation.LegalReferenceGrammar;
import eu.ciechanowiec.adocent.notation.PolishLegalNotation;
import eu.ciechanowiec.adocent.rule.wording.WordReadings;
import eu.ciechanowiec.adocent.wording.WordingCatalog;
import java.util.Locale;
import java.util.Optional;
import java.util.regex.MatchResult;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * Established act names closing a statutory reference, as "Konstytucji" in "art. 94 Konstytucji".
 *
 * <p>A name that inflects keeps its grammatical case and its capital. A rejected variant writes words
 * after the name, as "RP" in "Konstytucji RP", and receives the name alone.
 *
 * @param wording  one independent prose owner
 * @param language the language of the checked text
 */
record EstablishedNames(LegalReferenceWording wording, Language language) {

    private static final String NAME = "name";

    private static final Pattern WORD = Pattern.compile("(?U)\\G\\s+(?<name>\\p{L}+)(?![\\p{L}\\p{N}_])");

    /**
     * Finds the established name directly after a reference, in any grammatical case and letter case.
     *
     * @param text the prose owner's wording
     * @param end  the exclusive end of the reference
     * @return the name's word, when it names an established act
     */
    static Optional<MatchResult> after(String text, int end) {
        return WORD.matcher(text).region(end, text.length()).results().findFirst()
            .filter(word -> named(word.group(NAME)).isPresent());
    }

    /**
     * Blanks each established name directly after a reference, whose case and capital this rule settles,
     * so a heading case check leaves the capital of {@code Konstytucji} in {@code Art. 30 Konstytucji}.
     *
     * @param text the wording to read
     * @return the same wording with those names replaced by spaces of equal length
     */
    static String masked(String text) {
        StringBuilder result = new StringBuilder(text);
        new LegalReferenceGrammar(text).units().stream().map(unit -> after(text, unit.match().end()))
            .flatMap(Optional::stream).forEach(
                word -> result.replace(word.start(NAME), word.end(NAME), " ".repeat(word.group(NAME).length()))
            );
        return result.toString();
    }

    /**
     * Reports a lowercase name and the words a rejected variant writes after the name.
     *
     * @return findings that give the name in the author's grammatical case
     */
    Stream<Finding> qualified() {
        String text = this.wording().text();
        return new LegalReferenceGrammar(text).units().stream().map(unit -> after(text, unit.match().end()))
            .flatMap(Optional::stream).distinct()
            .filter(word -> named(word.group(NAME)).filter(act -> !act.introduced()).isPresent())
            .flatMap(word -> this.finding(word).stream());
    }

    private Optional<Finding> finding(MatchResult word) {
        String written = word.group(NAME);
        EstablishedAct act = named(written).orElseThrow();
        String name = written.substring(0, 1).toUpperCase(Locale.ROOT) + written.substring(1);
        String text = this.wording().text();
        Optional<MatchResult> qualifier = act.rejectedQualifiers().stream().flatMap(
            words -> Pattern.compile(
                "(?U)\\G\\s+" + Pattern.quote(words).replace(" ", "\\E\\s+\\Q") + "(?![\\p{L}\\p{N}_])"
            ).matcher(text).region(word.end(NAME), text.length()).results()
        ).findFirst();
        int end = qualifier.map(MatchResult::end).orElse(word.end(NAME));
        String phrase = text.substring(word.start(NAME), end);
        return phrase.equals(name) ? Optional.empty() : Optional.of(
            new Finding(
                this.wording().span(word.start(NAME), end),
                WordingCatalog.carried().formatted(
                    CommonMessage.WRITE_INSTEAD, this.language(), name, phrase.replaceAll("(?U)\\s+", " ")
                ), Optional.of(name)
            )
        );
    }

    /*
     * A name the dictionary inflects is read through its lemma. A name introduced after its title, such
     * as "RODO", is read through its letters, whose other spellings the abbreviation rule reports.
     */
    private static Optional<EstablishedAct> named(String written) {
        WordReadings readings = new WordReadings(Language.POLISH);
        return PolishLegalNotation.establishedActs().stream().filter(
            act -> act.introduced() ? act.spelledBy(written) : readings.of(written).stream()
                .anyMatch(reading -> WordReadings.lemma(reading).equalsIgnoreCase(act.name()))
        ).findFirst();
    }
}

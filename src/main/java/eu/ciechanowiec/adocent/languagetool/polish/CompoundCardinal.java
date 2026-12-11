package eu.ciechanowiec.adocent.languagetool.polish;

import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.languagetool.token.MarkedTokens;
import eu.ciechanowiec.adocent.languagetool.token.PatternTokens;
import eu.ciechanowiec.adocent.rule.wording.WordReadings;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import lombok.experimental.UtilityClass;
import org.languagetool.AnalyzedTokenReadings;
import org.languagetool.rules.RuleMatch;

/**
 * A dictionary-backed tens numeral followed by the invariant final unit of a compound count.
 *
 * <p>The upstream rule treats {@code jeden} as a nominative adjective governed by the tens word.
 * A complete count instead governs a plural genitive noun, directly or through a partitive phrase.
 * The numeral's dictionary reading and productive tens endings establish its form. An unsupported
 * continuation keeps the finding rather than accepting an incorrect noun after the compound.
 */
@UtilityClass
final class CompoundCardinal {

    private static final String RULE = "NIEZGODNOSC_PRZYPADKU_PO_LICZEBNIKU[1]";

    private static final Pattern TENS = Pattern.compile(".*(?:dzieścia|dzieści|dziesiąt)$");

    private static final Pattern FIELDS = Pattern.compile(":");

    private static final Pattern VALUES = Pattern.compile("\\.");

    private static final int GENDER = 3;

    /**
     * Keeps the match unless the two words belong to a complete, correctly governed compound count.
     *
     * @param match the upstream finding before source coordinates are restored
     * @return whether the finding remains applicable
     */
    static boolean keeps(RuleMatch match) {
        return !RULE.equals(match.getRule().getFullId()) || !compound(match);
    }

    private static boolean compound(RuleMatch match) {
        List<AnalyzedTokenReadings> words = PatternTokens.of(match);
        return tensAndOne(words)
            && counted(MarkedTokens.after(match, words.getLast()), genders(words.getFirst()));
    }

    private static boolean tensAndOne(List<AnalyzedTokenReadings> words) {
        return words.size() == 2 && tens(words.getFirst()) && "jeden".equalsIgnoreCase(words.getLast().getToken());
    }

    private static boolean tens(AnalyzedTokenReadings token) {
        return new WordReadings(Language.POLISH).of(token.getToken()).stream()
            .filter(reading -> WordReadings.tagged(reading, "num:"))
            .anyMatch(reading -> TENS.matcher(WordReadings.lemma(reading)).matches());
    }

    private static boolean counted(List<AnalyzedTokenReadings> after, Set<String> genders) {
        if (after.isEmpty()) {
            return false;
        }
        String first = after.getFirst().getToken();
        boolean partitive = "z".equalsIgnoreCase(first) || "spośród".equalsIgnoreCase(first);
        List<AnalyzedTokenReadings> nouns = partitive ? after.stream().skip(1)
            .dropWhile(CompoundCardinal::genitiveCount).toList() : after;
        List<AnalyzedTokenReadings> modifiers = nouns.stream().takeWhile(CompoundCardinal::genitiveModifier).toList();
        return nouns.stream().skip(modifiers.size()).findFirst()
            .filter(token -> genitiveNoun(token, genders)).isPresent();
    }

    private static boolean genitiveCount(AnalyzedTokenReadings token) {
        return token.getToken().matches("[0-9]+") || new WordReadings(Language.POLISH).of(token.getToken()).stream()
            .anyMatch(reading -> WordReadings.tagged(reading, "num:pl:gen"));
    }

    private static boolean genitiveModifier(AnalyzedTokenReadings token) {
        return PolishForm.of(token.getToken()).stream().filter(PolishForm::modifier)
            .anyMatch(form -> form.numbers().contains("pl") && form.cases().contains("gen"));
    }

    private static boolean genitiveNoun(AnalyzedTokenReadings token, Set<String> genders) {
        return PolishForm.of(token.getToken()).stream().filter(PolishForm::noun)
            .filter(form -> form.numbers().contains("pl") && form.cases().contains("gen"))
            .anyMatch(form -> !Collections.disjoint(form.genders(), genders));
    }

    private static Set<String> genders(AnalyzedTokenReadings token) {
        return new WordReadings(Language.POLISH).of(token.getToken()).stream()
            .filter(reading -> WordReadings.tagged(reading, "num:"))
            .flatMap(reading -> Optional.ofNullable(reading.getPOSTag()).stream())
            .flatMap(tag -> FIELDS.splitAsStream(tag).skip(GENDER).limit(1))
            .flatMap(VALUES::splitAsStream).collect(Collectors.toUnmodifiableSet());
    }
}

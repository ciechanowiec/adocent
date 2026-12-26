package eu.ciechanowiec.adocent.languagetool.polish;

import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.languagetool.token.MarkedTokens;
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
 * A plural relative pronoun whose case is governed by its own preposition.
 *
 * <p>The immediate antecedent and the pronoun agree in number and gender, not necessarily in case.
 * Full dictionary readings recover an oblique pronoun reading lost during disambiguation. The
 * antecedent must retain a plural nominative or accusative reading in context, so a rare genitive
 * plural homograph cannot vouch for a singular subject or object. Other cases, incompatible gender,
 * intervening wording or an unsupported preposition keep the finding.
 */
@UtilityClass
final class PrepositionalRelative {

    private static final String RULE = "ZDANIE_PODRZEDNE_Z_KTORY_LUB_JAKI";

    private static final int INTRODUCTION = 3;

    private static final Pattern FIELDS = Pattern.compile(":");

    /**
     * Keeps a match unless a nearby plural noun agrees with a governed relative pronoun.
     *
     * @param match the upstream finding before source coordinates are restored
     * @return whether the finding remains applicable
     */
    static boolean keeps(RuleMatch match) {
        return !RULE.equals(match.getRule().getId()) || !agreed(match);
    }

    private static boolean agreed(RuleMatch match) {
        List<AnalyzedTokenReadings> marked = MarkedTokens.of(match);
        return marked.size() == 1 && antecedent(match, marked.getFirst());
    }

    private static boolean antecedent(RuleMatch match, AnalyzedTokenReadings pronoun) {
        List<AnalyzedTokenReadings> before = MarkedTokens.before(match, pronoun);
        if (before.size() < INTRODUCTION) {
            return false;
        }
        List<AnalyzedTokenReadings> introduction = before.subList(before.size() - INTRODUCTION, before.size());
        return ",".equals(introduction.get(1).getToken())
            && compatible(introduction.getFirst(), introduction.getLast(), pronoun);
    }

    private static boolean compatible(
        AnalyzedTokenReadings antecedent, AnalyzedTokenReadings preposition, AnalyzedTokenReadings pronoun
    ) {
        Set<String> cases = governed(preposition.getToken());
        List<PolishForm> relatives = PolishForm.of(pronoun.getToken()).stream().filter(PolishForm::modifier)
            .filter(form -> form.numbers().contains("pl"))
            .filter(form -> !Collections.disjoint(form.cases(), cases)).toList();
        return PolishForm.analyzed(antecedent).stream().filter(PolishForm::noun)
            .filter(PrepositionalRelative::directPlural)
            .anyMatch(
                noun -> relatives.stream().anyMatch(
                    relative -> !Collections.disjoint(noun.genders(), relative.genders())
                )
            );
    }

    private static boolean directPlural(PolishForm form) {
        boolean direct = form.cases().contains("nom") || form.cases().contains("acc");
        return form.numbers().contains("pl") && direct;
    }

    private static Set<String> governed(String preposition) {
        return new WordReadings(Language.POLISH).of(preposition).stream()
            .filter(reading -> WordReadings.tagged(reading, "prep:"))
            .flatMap(reading -> Optional.ofNullable(reading.getPOSTag()).stream())
            .map(tag -> FIELDS.splitAsStream(tag).skip(1).findFirst().orElseThrow())
            .collect(Collectors.toUnmodifiableSet());
    }
}

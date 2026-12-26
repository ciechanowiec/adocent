package eu.ciechanowiec.adocent.rule.polish;

import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.host.FailedRunException;
import eu.ciechanowiec.adocent.rule.wording.WordReadings;
import java.io.IOException;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import lombok.experimental.UtilityClass;
import org.languagetool.AnalyzedToken;
import org.languagetool.Languages;
import org.languagetool.synthesis.Synthesizer;

/**
 * Dictionary-backed nominatives retain a defined name's grammatical number and gender.
 */
@UtilityClass
final class DefinitionInflections {

    private static final String CAPITAL = "capital";

    private static final String LOWER = "lower";

    private static final Pattern CASE = Pattern.compile(":((?:nom|gen|dat|acc|inst|loc|voc)(?:\\.[a-z]+)*):");

    static boolean differsInCase(String first, String word) {
        List<String> initial = cases(first);
        return initial.size() != 1 || !cases(word).contains(initial.getFirst());
    }

    static boolean alreadyNominative(String word) {
        List<String> cases = cases(word);
        return cases.isEmpty() || cases.contains("nom");
    }

    private static List<String> cases(String word) {
        return nominal(word).stream().map(token -> Optional.ofNullable(token.getPOSTag()).orElseThrow())
            .flatMap(tag -> CASE.matcher(tag).results())
            .flatMap(match -> Arrays.stream(match.group(1).split("\\."))).distinct().toList();
    }

    static Optional<String> nominative(String word) {
        if (!CAPITAL.equals(casing(word)) && !LOWER.equals(casing(word))) {
            return Optional.of(word);
        }
        List<AnalyzedToken> readings = nominal(word);
        List<List<String>> alternatives = readings.stream().map(DefinitionInflections::nominatives).toList();
        List<String> forms = alternatives.stream().flatMap(List::stream).distinct().toList();
        boolean certain = forms.size() == 1 && alternatives.stream().noneMatch(List::isEmpty);
        return certain ? Optional.of(capitalized(forms.getFirst(), word)) : Optional.empty();
    }

    private static String capitalized(String base, String written) {
        return Character.isUpperCase(written.codePointAt(0))
            ? base.substring(0, 1).toUpperCase(Locale.ROOT) + base.substring(1) : base;
    }

    static List<String> lemmas(String word) {
        List<AnalyzedToken> readings = nominal(word);
        List<AnalyzedToken> nouns = readings.stream().filter(token -> WordReadings.tagged(token, "subst:")).toList();
        List<String> lemmas = (nouns.isEmpty() ? readings : nouns).stream().map(WordReadings::lemma)
            .filter(lemma -> !lemma.isEmpty()).distinct().toList();
        return lemmas.isEmpty() ? List.of(word.toLowerCase(Locale.ROOT)) : lemmas;
    }

    static String casing(String word) {
        if (word.equals(word.toLowerCase(Locale.ROOT))) {
            return LOWER;
        }
        String mixed = word.substring(1).equals(word.substring(1).toLowerCase(Locale.ROOT)) ? CAPITAL : word;
        return word.equals(word.toUpperCase(Locale.ROOT)) ? "upper" : mixed;
    }

    private static List<AnalyzedToken> nominal(String word) {
        return new WordReadings(Language.POLISH).of(word).stream()
            .filter(token -> WordReadings.tagged(token, "subst:") || WordReadings.tagged(token, "adj:"))
            .toList();
    }

    private static List<String> nominatives(AnalyzedToken token) {
        String original = Optional.ofNullable(token.getPOSTag()).orElseThrow();
        String tag = Arrays.stream(original.split(":")).map(Pattern::quote)
            .collect(Collectors.joining(":"));
        String grammaticalCase = CASE.matcher(original).results().map(match -> match.group(1))
            .findFirst().orElseThrow();
        tag = tag.replace(Pattern.quote(grammaticalCase), "(?:[a-z]{1,}\\.)*nom(?:\\.[a-z]{1,})*");
        Synthesizer synthesizer = Optional.ofNullable(Languages.getLanguageForShortCode("pl").getSynthesizer())
            .orElseThrow(() -> new FailedRunException("The Polish dictionary supplies no inflection synthesizer"));
        try {
            return Arrays.asList(synthesizer.synthesize(token, tag, true));
        } catch (IOException exception) {
            throw new FailedRunException("Cannot read the nominative form of a defined name", exception);
        }
    }
}

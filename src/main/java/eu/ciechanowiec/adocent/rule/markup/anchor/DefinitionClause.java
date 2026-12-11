package eu.ciechanowiec.adocent.rule.markup.anchor;

import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.host.FailedRunException;
import eu.ciechanowiec.adocent.lexicon.NounTag;
import java.io.IOException;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.languagetool.AnalyzedTokenReadings;
import org.languagetool.Languages;

/**
 * The demonstrated nominal complements of explicit anchored term introductions.
 *
 * @param language the language of the introducing clause
 */
record DefinitionClause(Language language) {

    private static final String PROPER_NOUN = "NNP";

    private static final Pattern ENGLISH = Pattern.compile("^\\s+is\\s+(?:a|an|the)\\s+");

    private static final Pattern POLISH = Pattern.compile("^\\s+(?:to|jest)\\s+");

    private static final Pattern WORDS = Pattern.compile("^[\\p{L}\\p{M}-]+(?:\\s+[\\p{L}\\p{M}-]+)*");

    boolean nominal(String after) {
        Matcher copula = (this.language() == Language.ENGLISH ? ENGLISH : POLISH).matcher(after);
        if (!copula.find()) {
            return false;
        }
        Matcher words = WORDS.matcher(after.substring(copula.end()));
        return words.find() && this.head(words.group());
    }

    private boolean head(String phrase) {
        return this.tags(List.of(phrase.toLowerCase(Locale.ROOT).split("\\s+"))).stream()
            .takeWhile(this::nominalPart).anyMatch(this::noun);
    }

    private boolean noun(AnalyzedTokenReadings word) {
        String prefix = new NounTag(this.language()).prefix();
        return word.hasPosTagStartingWith(prefix) && !word.hasPosTagStartingWith(PROPER_NOUN);
    }

    private boolean nominalPart(AnalyzedTokenReadings word) {
        List<String> modifiers = this.language() == Language.ENGLISH ? List.of("JJ", "VBG", "VBN")
            : List.of("adj:", "ppas:", "pact:");
        return this.noun(word) || modifiers.stream().anyMatch(word::hasPosTagStartingWith);
    }

    private List<AnalyzedTokenReadings> tags(List<String> words) {
        try {
            return Languages.getLanguageForShortCode(this.language().label()).getTagger().tag(words);
        } catch (IOException exception) {
            throw new FailedRunException("Cannot read an explicit definition's nominal complement", exception);
        }
    }
}

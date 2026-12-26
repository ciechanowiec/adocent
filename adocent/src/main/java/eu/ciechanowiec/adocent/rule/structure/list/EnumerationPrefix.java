package eu.ciechanowiec.adocent.rule.structure.list;

import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.rule.wording.WordReadings;
import eu.ciechanowiec.adocent.vocabulary.Vocabulary;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.regex.MatchResult;
import java.util.regex.Pattern;

/**
 * Explicit enumeration predicates whose prepositions do not establish a temporal exemption.
 *
 * @param language   the dictionary used to recognize inflected predicates
 * @param vocabulary names whose words do not supply an enumeration predicate
 */
record EnumerationPrefix(Language language, Vocabulary vocabulary) {

    private static final Map<String, String> PREDICATES = Map.of(
        "through", "go", "of", "consist", "przez", "przechodzić", "się z", "składać"
    );

    private static final Pattern ENGLISH = Pattern.compile(
        "(?iu)([\\p{L}\\p{M}]+)\\s+(through|of)\\s+$"
    );

    private static final Pattern POLISH = Pattern.compile(
        "(?iu)([\\p{L}\\p{M}]+)\\s+(przez|się\\s+z)\\s+$"
    );

    /**
     * Recognizes an adjacent authored go-through or consist-of predicate in either language.
     *
     * @param sentence aligned original and protected wording
     * @param end      the opening offset of the forward-pointing phrase
     * @return whether the predicate explicitly enumerates the introduced steps or phases
     */
    boolean matches(IntroductionWording sentence, int end) {
        Pattern pattern = this.language() == Language.ENGLISH ? ENGLISH : POLISH;
        return pattern.matcher(sentence.raw().substring(0, end)).results()
            .filter(match -> sentence.visible(match.start(), end))
            .filter(match -> this.vocabulary().outsideName(sentence.raw(), match.start(), match.end(2)))
            .anyMatch(this::predicate);
    }

    private boolean predicate(MatchResult match) {
        String preposition = match.group(2).toLowerCase(Locale.ROOT).replaceAll("\\s+", " ");
        String lemma = Optional.ofNullable(PREDICATES.get(preposition)).orElseThrow();
        String tag = this.language() == Language.ENGLISH ? "VB" : "verb:";
        return new WordReadings(this.language()).reads(match.group(1), tag, lemma);
    }
}

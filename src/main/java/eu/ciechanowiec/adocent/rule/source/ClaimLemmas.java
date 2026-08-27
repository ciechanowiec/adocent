package eu.ciechanowiec.adocent.rule.source;

import eu.ciechanowiec.adocent.api.Language;
import eu.ciechanowiec.adocent.host.FailedRunException;
import eu.ciechanowiec.adocent.languagetool.LanguageToolEngine;
import java.io.IOException;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import org.languagetool.AnalyzedSentence;
import org.languagetool.AnalyzedToken;
import org.languagetool.AnalyzedTokenReadings;

/**
 * Whether a claim says of itself that its source is a draft.
 *
 * <p>The question is asked of the dictionary forms of the words rather than of the words, because
 * the acknowledgement is a thing the claim says and not a string it contains: an English claim can
 * say it with any form of one word, and a Polish claim with any form of one word or of a two-word
 * phrase whose halves inflect together. Reading the forms is what lets a claim acknowledge the
 * standing in the wording its own sentence needs.
 *
 * @param language the language the claim is written in
 */
record ClaimLemmas(Language language) {

    private static final String DRAFT = "draft";

    private static final String SKETCH = "szkic";

    private static final String VERSION = "wersja";

    private static final String WORKING = "roboczy";

    /**
     * Says whether a claim acknowledges that what it rests on is a draft.
     *
     * @param claim the text the footnote marker covers
     * @return whether the claim carries the acknowledgement its language is written with
     */
    boolean acknowledged(String claim) {
        List<Set<String>> readings = this.readings(claim);
        return switch (this.language()) {
            case ENGLISH -> readings.stream().anyMatch(token -> token.contains(DRAFT));
            case POLISH -> readings.stream().anyMatch(token -> token.contains(SKETCH))
                || phrased(readings);
        };
    }

    private static boolean phrased(List<Set<String>> readings) {
        return IntStream.range(0, Math.max(0, readings.size() - 1))
            .anyMatch(
                index -> readings.get(index).contains(VERSION) && readings.get(index + 1).contains(WORKING)
            );
    }

    private List<Set<String>> readings(String claim) {
        return this.analyzed(claim)
            .stream()
            .flatMap(sentence -> Stream.of(sentence.getTokensWithoutWhitespace()))
            .map(ClaimLemmas::lemmas)
            .toList();
    }

    private static Set<String> lemmas(AnalyzedTokenReadings token) {
        return token.getReadings()
            .stream()
            .map(AnalyzedToken::getLemma)
            .filter(Objects::nonNull)
            .map(lemma -> lemma.toLowerCase(Locale.ROOT))
            .collect(Collectors.toSet());
    }

    private List<AnalyzedSentence> analyzed(String claim) {
        try {
            return new LanguageToolEngine().startedFor(this.language()).analyzeText(claim);
        } catch (IOException exception) {
            throw new FailedRunException("LanguageTool cannot read the claim \"%s\"".formatted(claim), exception);
        }
    }
}

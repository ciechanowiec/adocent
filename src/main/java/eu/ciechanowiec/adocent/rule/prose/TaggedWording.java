package eu.ciechanowiec.adocent.rule.prose;

import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.host.FailedRunException;
import eu.ciechanowiec.adocent.languagetool.LanguageToolEngines;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import org.languagetool.AnalyzedSentence;
import org.languagetool.AnalyzedTokenReadings;
import org.languagetool.JLanguageTool;

/**
 * The words of a piece of wording, each with the parts of speech the grammar engine reads it as.
 *
 * <p>The engine tags and narrows a sentence once per call, and two rules reading the same sentence
 * would pay for that twice, so a wording once tagged is remembered for the rest of the process. The
 * reading is made outside the remembering, so that two threads tagging two wordings never wait on
 * each other, and two threads that raced over one wording are answered with the same tokens. The
 * engine may split the wording into several sentences. Their grammatical readings retain that order.
 */
record TaggedWording() {

    private static final Map<String, List<TaggedToken>> TAGGED = new ConcurrentHashMap<>();

    /**
     * Reads the tokens of one wording.
     *
     * @param wording the wording, as the author wrote it with the excluded contexts masked
     * @return the tokens in the order they are written, without the engine's sentence markers
     */
    List<TaggedToken> tokens(String wording) {
        return Optional.ofNullable(TAGGED.get(wording)).orElseGet(() -> this.remembered(wording));
    }

    private List<TaggedToken> remembered(String wording) {
        List<TaggedToken> tagged = this.tagged(wording);
        return Optional.ofNullable(TAGGED.putIfAbsent(wording, tagged)).orElse(tagged);
    }

    private List<TaggedToken> tagged(String wording) {
        List<TaggedToken> tokens = new ArrayList<>();
        for (AnalyzedSentence sentence : this.analyzed(wording)) {
            added(tokens, sentence);
        }
        return List.copyOf(tokens);
    }

    private static void added(List<TaggedToken> tokens, AnalyzedSentence sentence) {
        for (AnalyzedTokenReadings readings : sentence.getTokensWithoutWhitespace()) {
            if (!readings.isSentenceStart()) {
                tokens.add(TaggedToken.of(readings));
            }
        }
    }

    private List<AnalyzedSentence> analyzed(String wording) {
        return new LanguageToolEngines().with(Language.ENGLISH, engine -> analyzed(engine, wording));
    }

    private static List<AnalyzedSentence> analyzed(JLanguageTool engine, String wording) {
        try {
            return engine.analyzeText(wording);
        } catch (IOException exception) {
            throw new FailedRunException(
                "LanguageTool cannot read the wording \"%s\"".formatted(wording), exception
            );
        }
    }
}

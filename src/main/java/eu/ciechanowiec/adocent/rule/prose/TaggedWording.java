package eu.ciechanowiec.adocent.rule.prose;

import eu.ciechanowiec.adocent.api.Language;
import eu.ciechanowiec.adocent.host.FailedRunException;
import eu.ciechanowiec.adocent.languagetool.LanguageToolEngine;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.languagetool.AnalyzedSentence;
import org.languagetool.AnalyzedTokenReadings;

/**
 * The words of a piece of wording, each with the parts of speech the grammar engine reads it as.
 *
 * <p>The engine tags and narrows a sentence once per call, and two rules reading the same sentence
 * would pay for that twice, so a wording once tagged is remembered for the rest of the process. The
 * engine may split one sentence of the document into several of its own, and the offsets of the
 * later ones are carried on from the earlier ones, so every token addresses the wording it was
 * read from.
 *
 * @param language the language the engine reads the wording in
 */
record TaggedWording(Language language) {

    private static final Map<String, List<TaggedToken>> TAGGED = new ConcurrentHashMap<>();

    private static final char SEPARATOR = '\n';

    /**
     * Reads the tokens of one wording.
     *
     * @param wording the wording, as the author wrote it with the excluded contexts masked
     * @return the tokens in the order they are written, without the engine's sentence markers
     */
    List<TaggedToken> tokens(String wording) {
        return TAGGED.computeIfAbsent(this.language().label() + SEPARATOR + wording, _ -> this.tagged(wording));
    }

    private List<TaggedToken> tagged(String wording) {
        List<TaggedToken> tokens = new ArrayList<>();
        int offset = 0;
        for (AnalyzedSentence sentence : this.analyzed(wording)) {
            added(tokens, sentence, offset);
            offset += sentence.getText().length();
        }
        return List.copyOf(tokens);
    }

    private static void added(List<TaggedToken> tokens, AnalyzedSentence sentence, int offset) {
        for (AnalyzedTokenReadings readings : sentence.getTokensWithoutWhitespace()) {
            if (!readings.isSentenceStart()) {
                tokens.add(TaggedToken.of(readings, offset));
            }
        }
    }

    private List<AnalyzedSentence> analyzed(String wording) {
        try {
            return new LanguageToolEngine().startedFor(this.language()).analyzeText(wording);
        } catch (IOException exception) {
            throw new FailedRunException(
                "LanguageTool cannot read the wording \"%s\"".formatted(wording), exception
            );
        }
    }
}

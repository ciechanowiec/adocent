package eu.ciechanowiec.adocent.rule.prose.grammar;

import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.host.FailedRunException;
import eu.ciechanowiec.adocent.languagetool.LanguageToolEngines;
import eu.ciechanowiec.adocent.memory.BoundedMemory;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import lombok.experimental.UtilityClass;
import org.languagetool.AnalyzedSentence;
import org.languagetool.AnalyzedTokenReadings;
import org.languagetool.JLanguageTool;

/**
 * The words of a piece of wording, each with the parts of speech the grammar engine reads it as.
 *
 * <p>The engine tags and narrows a sentence once per call, and two rules reading the same sentence
 * would pay for that twice, so the wordings tagged most recently are remembered. Two threads tagging
 * two wordings never wait on each other's reading, and a thread asking about a wording another thread
 * is tagging waits for those tokens rather than tagging it again. The engine may split the wording into several
 * sentences. Their grammatical readings retain that order.
 */
@UtilityClass
public final class TaggedWording {

    /*
     * Room for every wording of the longest documents, which the rules reading parts of speech tag
     * one after another, while a preview open for a day cannot gather wordings without end.
     */
    private static final int WORDINGS = 16_384;

    private static final BoundedMemory<String, List<TaggedToken>> TAGGED = new BoundedMemory<>(WORDINGS);

    /**
     * Reads the tokens of one wording.
     *
     * @param wording the wording, as the author wrote it with the excluded contexts masked
     * @return the tokens in the order they are written, without the engine's sentence markers
     */
    public static List<TaggedToken> tokens(String wording) {
        return TAGGED.recalled(wording, TaggedWording::tagged);
    }

    private static List<TaggedToken> tagged(String wording) {
        List<TaggedToken> tokens = new ArrayList<>();
        for (AnalyzedSentence sentence : analyzed(wording)) {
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

    private static List<AnalyzedSentence> analyzed(String wording) {
        return LanguageToolEngines.with(Language.ENGLISH, engine -> analyzed(engine, wording));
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

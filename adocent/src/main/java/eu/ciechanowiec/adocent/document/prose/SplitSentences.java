package eu.ciechanowiec.adocent.document.prose;

import eu.ciechanowiec.adocent.facts.Sentence;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The sentences one reading of a document has already split its prose into.
 *
 * <p>The reading builds the paragraph of one stretch of prose more than once: a list item is built
 * when the structure is read, again when the items of its list are grouped, and twice more when the
 * paragraphs and list items of the body are gathered. Splitting is the slowest part of building a
 * paragraph, and the sentences of a stretch depend on nothing but the stretch, the attributes and the
 * language, so each stretch is split once and its sentences are handed to every later build.
 *
 * <p>The memory lives as long as the reading that made it, so it holds no more stretches than one
 * document has, and nothing one document split is ever handed to another.
 */
final class SplitSentences {

    private final Map<Sentences, List<Sentence>> split;

    /**
     * Creates the memory of a reading that has split nothing yet.
     */
    SplitSentences() {
        this.split = new ConcurrentHashMap<>();
    }

    /**
     * Gives the sentences of one stretch of prose, splitting it only when it was not split before.
     *
     * @param sentences the splitting of the stretch
     * @return the sentences, in the order they are written
     */
    List<Sentence> of(Sentences sentences) {
        return this.split.computeIfAbsent(sentences, Sentences::all);
    }
}

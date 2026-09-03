package eu.ciechanowiec.adocent.rule.prose;

import eu.ciechanowiec.adocent.api.Sentence;

/**
 * One sentence of a document with the direction the embedding model reads it in.
 *
 * @param sentence  the sentence as the parse found it
 * @param embedding its direction
 */
record EmbeddedSentence(Sentence sentence, SentenceEmbedding embedding) {

    /**
     * Tells whether another sentence points close enough to the same way to say the same thing.
     *
     * @param other     the other sentence
     * @param closeness the least cosine that counts as the same thing
     * @return whether the two sentences are that close
     */
    boolean restates(EmbeddedSentence other, double closeness) {
        return this.embedding().cosine(other.embedding()) >= closeness;
    }
}

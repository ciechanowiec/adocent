package eu.ciechanowiec.adocent.vocabulary;

import java.util.Set;

/**
 * The set of spellings one document's spelling rule accepts.
 *
 * <p>The vocabulary is a set of spellings rather than of entries, because a bracketed first letter
 * is two spellings written once. Asking it about a word is therefore an exact lookup, and a word
 * that differs in case from an entry that did not offer that case is not in the vocabulary.
 *
 * @param accepted every spelling the assembled vocabulary accepts
 */
public record Vocabulary(Set<String> accepted) {

    /**
     * Copies the spellings so that the vocabulary stays the vocabulary it was assembled as.
     */
    public Vocabulary {
        accepted = Set.copyOf(accepted);
    }

    @Override
    public Set<String> accepted() {
        return Set.copyOf(this.accepted);
    }

    /**
     * Says whether the vocabulary accepts a word.
     *
     * @param word the word a spelling rule objected to
     * @return whether the vocabulary accepts that spelling
     */
    public boolean accepts(String word) {
        return this.accepted().contains(word);
    }
}

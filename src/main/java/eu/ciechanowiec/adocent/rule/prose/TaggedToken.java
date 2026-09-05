package eu.ciechanowiec.adocent.rule.prose;

import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import org.languagetool.AnalyzedToken;
import org.languagetool.AnalyzedTokenReadings;

/**
 * One word of a sentence with the parts of speech and the base forms the grammar engine reads it as.
 *
 * <p>The engine reads a word as every part of speech the word can be and narrows the readings by
 * the words around it, so a token carries a set of tags rather than one. A rule asks whether any
 * reading has a tag starting with a prefix, because the engine writes finer tags than the rule
 * distinguishes: a noun is tagged {@code NN}, {@code NNS} or {@code NN:UN}, and a rule about nouns
 * means all three.
 *
 * @param surface the word as written
 * @param start   the offset of the first character in the wording the sentence was read from
 * @param end     the offset past the last character in that wording
 * @param tags    the part-of-speech tags of every reading
 * @param lemmas  the base forms of every reading, in lower case
 */
record TaggedToken(String surface, int start, int end, Set<String> tags, Set<String> lemmas) {

    private static final Set<String> DEMONSTRATIVES = Set.of("this", "that", "these", "those");

    private static final List<String> DETERMINER = List.of("DT", "WDT");

    TaggedToken {
        tags = Set.copyOf(tags);
        lemmas = Set.copyOf(lemmas);
    }

    /**
     * Reads one token the engine analyzed.
     *
     * @param readings the token with its readings
     * @param offset   where the sentence the token stands in starts in the wording
     * @return the token
     */
    static TaggedToken of(AnalyzedTokenReadings readings, int offset) {
        return new TaggedToken(
            readings.getToken(),
            offset + readings.getStartPos(),
            offset + readings.getEndPos(),
            readings.getReadings().stream().map(AnalyzedToken::getPOSTag).filter(Objects::nonNull)
                .collect(Collectors.toSet()),
            readings.getReadings().stream().map(AnalyzedToken::getLemma).filter(Objects::nonNull)
                .map(lemma -> lemma.toLowerCase(Locale.ROOT)).collect(Collectors.toSet())
        );
    }

    /**
     * Tells whether any reading has a tag starting with a prefix.
     *
     * @param prefix the start of a tag, such as {@code VB} for every form of a verb
     * @return whether such a reading exists
     */
    boolean tagged(String prefix) {
        return this.tags().stream().anyMatch(tag -> tag.startsWith(prefix));
    }

    /**
     * Tells whether the word is a demonstrative used as a determiner.
     *
     * <p>The four demonstratives are also written as other parts of speech, and a that opening a
     * clause it subordinates points at nothing the reader has to resolve. The tag settles which of
     * the two the word is, so the two rules about an opening demonstrative ask this one question.
     *
     * @return whether it is
     */
    boolean demonstrative() {
        return DEMONSTRATIVES.contains(this.surface().toLowerCase(Locale.ROOT))
            && DETERMINER.stream().anyMatch(this::tagged);
    }

    /**
     * Tells whether any reading has one of the base forms.
     *
     * @param wanted the base forms, in lower case
     * @return whether such a reading exists
     */
    boolean lemmaAmong(Set<String> wanted) {
        return !Collections.disjoint(this.lemmas(), wanted);
    }

    /**
     * Tells whether the word is one word, whatever its case.
     *
     * @param word the word to compare with
     * @return whether the surface is that word
     */
    boolean spelled(String word) {
        return this.surface().equalsIgnoreCase(word);
    }

    /**
     * Tells whether the whole word matches a shape.
     *
     * @param shape the shape
     * @return whether the surface matches it
     */
    boolean shaped(Pattern shape) {
        return shape.matcher(this.surface()).matches();
    }
}

package eu.ciechanowiec.adocent.rule.prose.grammar;

import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;
import org.languagetool.AnalyzedToken;
import org.languagetool.AnalyzedTokenReadings;

/**
 * The grammatical readings of one word, narrowed by the engine's sentence context.
 *
 * <p>A word can retain several readings. Prefix queries let a noun check accept the engine's
 * singular, plural and uncountable noun tags without treating those tags as semantic roles.
 *
 * @param tags the part-of-speech tags of every retained reading
 */
public record TaggedToken(Set<String> tags) {

    public TaggedToken {
        tags = Set.copyOf(tags);
    }

    /**
     * Reads the grammatical tags the engine assigned to a word.
     *
     * @param readings the analyzed word
     * @return its retained grammatical readings
     */
    static TaggedToken of(AnalyzedTokenReadings readings) {
        return new TaggedToken(
            readings.getReadings().stream().map(AnalyzedToken::getPOSTag).filter(Objects::nonNull)
                .collect(Collectors.toSet())
        );
    }

    /**
     * Tells whether any reading has a tag starting with a prefix.
     *
     * @param prefix the start of a tag, such as VB for every form of a verb
     * @return whether such a reading exists
     */
    public boolean tagged(String prefix) {
        return this.tags().stream().anyMatch(tag -> tag.startsWith(prefix));
    }
}

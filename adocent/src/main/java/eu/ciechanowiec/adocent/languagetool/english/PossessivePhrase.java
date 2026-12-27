package eu.ciechanowiec.adocent.languagetool.english;

import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import org.languagetool.AnalyzedToken;
import org.languagetool.AnalyzedTokenReadings;

/**
 * The words after {@code its}, read as the noun phrase a possessive opens.
 *
 * <p>Modifiers may precede the head: a past participle or an adjective of any degree, as in {@code its
 * named notice zone} and {@code its lower right side}, or a hyphenated compound, as in {@code its
 * content-language segment}. The tagger reads such a compound as no word at all, and the chunker then
 * often opens a verb phrase at the modifier. An adverb may grade the first modifier, so the phrase is read
 * without it as well.
 *
 * <p>A phrase followed directly by a finite verb is that verb's subject, as in {@code Its recorded shelf
 * matches the reader}, because {@code it is recorded shelf matches} would hold two finite verbs and
 * nothing joining them. A modifier with no common noun after it, as in {@code and its directly finished},
 * or a phrase that ends where a predicate could, as in {@code Its hard work.}, leaves the contraction
 * possible.
 *
 * @param words    the words after {@code its}, up to the end of the sentence
 * @param governed whether the word before {@code its} takes a noun phrase
 */
record PossessivePhrase(List<AnalyzedTokenReadings> words, boolean governed) {

    private static final String ADVERB = "RB";

    private static final String ADJECTIVE = "JJ";

    /*
     * The tagger reads each of these as an adverb alone before a noun that can also be a verb, as in its
     * left section holds the books. An adverb cannot modify that noun, so the word is the adjective, unless
     * left is the participle of a contraction, as in its left marks on the wall.
     */
    private static final Set<String> PLACES = Set.of("left", "right", "first");

    private static final Set<String> FINITE = Set.of("VBZ", "VBD", "VBP", "MD");

    private static final String LESS = "less";

    private static final Pattern COMPOUND = Pattern.compile("\\p{L}+(?:-\\p{L}+)+");

    PossessivePhrase {
        words = List.copyOf(words);
    }

    /**
     * Says whether the words can only be a noun phrase.
     *
     * @return whether a contraction is ruled out
     */
    boolean proven() {
        List<AnalyzedTokenReadings> graded = this.words.stream()
            .dropWhile(word -> word.hasPosTagStartingWith(ADVERB) && !word.hasPosTag("VBN")).toList();
        return this.placed() || headed(graded, this.governed) || headed(this.words, this.governed && this.compared());
    }

    /*
     * A comparative can have the reading of an adverb too, as later does, and it still modifies the head
     * after a preposition. An adverb with the reading of an adjective, such as just or almost, need not.
     */
    private boolean compared() {
        return this.words.stream().limit(1)
            .anyMatch(word -> word.hasPosTag("JJR") && !LESS.equalsIgnoreCase(word.getToken()));
    }

    private boolean placed() {
        boolean place = this.words.size() > 1 && countable(this.words.get(1))
            && PLACES.contains(this.words.getFirst().getToken().toLowerCase(Locale.ROOT));
        boolean proven = this.governed || acting(this.words.stream().skip(2).toList());
        return place && proven;
    }

    /*
     * Whether the first word is the verb of the phrase before it. The tagger can read such a verb as a
     * plural noun alone, as shows in its first part shows the shelves. What follows then tells the object
     * of the verb from the end of a noun phrase, as in its left side effects in the build.
     */
    private static boolean acting(List<AnalyzedTokenReadings> rest) {
        boolean plural = rest.stream().limit(1).anyMatch(word -> word.hasPosTag("NNS"));
        boolean finite = rest.stream().limit(1).filter(word -> !word.hasPosTagStartingWith(ADJECTIVE))
            .anyMatch(PossessivePhrase::finite);
        boolean object = rest.stream().skip(1).limit(1)
            .anyMatch(word -> Stream.of("IN", ADVERB, "PCT").noneMatch(word::hasPosTag));
        return plural ? object : finite;
    }

    private static boolean finite(AnalyzedTokenReadings word) {
        return tags(word).anyMatch(FINITE::contains);
    }

    private static boolean countable(AnalyzedTokenReadings word) {
        return !word.hasPosTagStartingWith(ADVERB) && Stream.of("NN", "NNS", "NN:UN").anyMatch(word::hasPosTag);
    }

    private static boolean headed(List<AnalyzedTokenReadings> phrase, boolean taken) {
        long modifiers = phrase.stream().takeWhile(PossessivePhrase::modifying).count();
        return IntStream.range(1, phrase.size()).limit(modifiers).filter(head -> common(phrase.get(head)))
            .anyMatch(head -> heading(phrase.get(head), phrase.subList(head + 1, phrase.size()), taken));
    }

    private static boolean heading(AnalyzedTokenReadings head, List<AnalyzedTokenReadings> rest, boolean taken) {
        boolean object = taken && !adverbial(head);
        return object || predicated(rest);
    }

    /*
     * A word such as now or enough is a noun as well as an adverb, and as an adverb it follows a
     * contraction, as in and its higher now.
     */
    private static boolean adverbial(AnalyzedTokenReadings head) {
        return head.hasPosTag("NN:U") && head.hasPosTagStartingWith(ADVERB);
    }

    private static boolean modifying(AnalyzedTokenReadings word) {
        return word.hasPosTag("VBN") || word.hasPosTagStartingWith(ADJECTIVE) || COMPOUND.matcher(word.getToken())
            .matches();
    }

    /*
     * A proper noun after a participle names what the participle reports, as in it's called Atlas,
     * so only a common noun heads the phrase.
     */
    private static boolean common(AnalyzedTokenReadings word) {
        return tags(word).anyMatch(tag -> tag.startsWith("NN") && !tag.startsWith("NNP"));
    }

    /*
     * The head may be a compound of several nouns, so the verb can follow any of them, as long as
     * only nouns stand between the head and the verb.
     */
    private static boolean predicated(List<AnalyzedTokenReadings> rest) {
        List<AnalyzedTokenReadings> beyond = rest.stream().dropWhile(PossessivePhrase::common).toList();
        return Stream.of(rest, beyond).filter(words -> !words.isEmpty())
            .anyMatch(words -> finite(words.getFirst()));
    }

    private static Stream<String> tags(AnalyzedTokenReadings word) {
        return word.getReadings().stream().map(AnalyzedToken::getPOSTag).filter(Objects::nonNull);
    }
}

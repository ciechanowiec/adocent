package eu.ciechanowiec.adocent.rule.prose;

import eu.ciechanowiec.adocent.api.Document;
import eu.ciechanowiec.adocent.api.Finding;
import eu.ciechanowiec.adocent.api.RuleId;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.IntStream;
import java.util.stream.Stream;

/**
 * Rejects a light verb carrying a noun built from the verb the sentence means.
 *
 * <p>A sentence that performs the resolution of something means to resolve it, and the noun holds
 * the action while the verb in front of it holds nothing. The pattern is read from the parts of
 * speech the grammar engine gives the words: a form of one of the light verbs, then at most three
 * determiners, adjectives or nouns, then a noun with a suffix that builds nouns from verbs, then
 * one of the three words that hand such a noun its object, as in the resolution of, a decision
 * about, and support for.
 */
record BuriedVerb() implements BuiltInCheck {

    private static final Set<String> LIGHT = Set.of(
        "perform", "make", "provide", "conduct", "undertake", "achieve", "execute"
    );

    private static final String VERB = "VB";

    private static final String NOUN = "NN";

    private static final List<String> BETWEEN = List.of("DT", "JJ", "PRP$", "NN");

    private static final Pattern NOMINAL = Pattern.compile("(?i)^[a-z]+(?:tion|sion|ment|ance|ence|ysis)s?$");

    private static final Set<String> HANDING = Set.of("of", "about", "for");

    private static final int REACH = 3;

    @Override
    public RuleId id() {
        return ProseReading.rule("BuriedVerb");
    }

    @Override
    public List<Finding> findings(Document document) {
        return TaggedSentence.of(document).stream().flatMap(BuriedVerb::on).toList();
    }

    private static Stream<Finding> on(TaggedSentence sentence) {
        return IntStream.range(0, sentence.tokens().size())
            .filter(index -> light(sentence.tokens().get(index)))
            .mapToObj(index -> buried(sentence, index))
            .flatMap(Optional::stream);
    }

    private static boolean light(TaggedToken token) {
        return token.tagged(VERB) && token.lemmaAmong(LIGHT);
    }

    private static Optional<Finding> buried(TaggedSentence sentence, int verb) {
        return IntStream.rangeClosed(verb + 1, verb + REACH)
            .filter(noun -> filled(sentence, verb, noun) && nominal(sentence, noun))
            .boxed()
            .findFirst()
            .map(noun -> found(sentence, verb, noun + 1));
    }

    private static boolean filled(TaggedSentence sentence, int verb, int noun) {
        return IntStream.range(verb + 1, noun)
            .allMatch(
                index -> sentence.at(index)
                    .filter(token -> BETWEEN.stream().anyMatch(token::tagged))
                    .isPresent()
            );
    }

    private static boolean nominal(TaggedSentence sentence, int noun) {
        boolean shaped = sentence.at(noun)
            .filter(token -> token.tagged(NOUN))
            .filter(token -> token.shaped(NOMINAL))
            .isPresent();
        return shaped && sentence.at(noun + 1).filter(BuriedVerb::handing).isPresent();
    }

    private static boolean handing(TaggedToken token) {
        return HANDING.contains(token.surface().toLowerCase(Locale.ROOT));
    }

    private static Finding found(TaggedSentence sentence, int verb, int of) {
        TaggedToken from = sentence.tokens().get(verb);
        TaggedToken until = sentence.tokens().get(of);
        return sentence.found(
            from,
            until,
            "'%s' buries the verb in a noun; write the verb the noun is built from".formatted(
                sentence.quoted(from, until)
            )
        );
    }
}

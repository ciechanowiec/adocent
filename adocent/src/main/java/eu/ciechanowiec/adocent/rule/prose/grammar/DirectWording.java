package eu.ciechanowiec.adocent.rule.prose.grammar;

import eu.ciechanowiec.adocent.lexicon.ActionWording;
import eu.ciechanowiec.adocent.lexicon.LexicalCorpus;
import eu.ciechanowiec.adocent.lexicon.VerbForms;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.regex.MatchResult;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * Closed grammatical constructions whose ordinary action has a direct wording.
 *
 * <p>The verb and action noun form a pair. A suffix cannot establish that a noun denotes an action,
 * and an unfinished predicate can hide a causative complement. Determined common-noun objects and
 * complete boundaries exclude technical bare terms, modifiers and additional predicate tails.
 *
 * @param wording the complete original sentence
 */
public record DirectWording(String wording) {

    private static final String ALTERNATIVE = "|";

    private static final String DETERMINER = "(?:the|a|an|this|that|these|those|my|your|our|their|his|her)";

    private static final String OBJECT = DETERMINER + "\\s+\\p{L}+";

    private static final Set<String> PRONOUNS = Set.of("i", "you", "we", "they", "he", "she", "it");

    private static final String SUBJECT_GROUP = "subject";

    private static final String SUBJECT = "(?<subject>(?:I|you|we|they|he|she|it|" + OBJECT + "))";

    private static final List<ActionWording> CONSTRUCTIONS = new LexicalCorpus("english/action-constructions")
        .actions();

    private static final String ACTION = "(?:" + CONSTRUCTIONS.stream()
        .map(DirectWording::action).collect(Collectors.joining(ALTERNATIVE)) + ")\\s+" + OBJECT;

    private static final Pattern ACTIONS = sentence("(?<actions>" + ACTION + "(?:\\s+and\\s+" + ACTION + ")*)");

    private static final Pattern PHRASE = pattern(
        "(?<phrase>(?:" + CONSTRUCTIONS.stream().map(construction -> verb(construction.verb()))
            .distinct().collect(Collectors.joining(ALTERNATIVE)) + ")\\s+(?:" + CONSTRUCTIONS.stream().map(
                construction -> Pattern.quote(construction.noun().article())
            ).distinct().collect(Collectors.joining(ALTERNATIVE)) + ")\\s+(?<noun>"
            + CONSTRUCTIONS.stream().map(construction -> Pattern.quote(construction.noun().word()))
                .collect(Collectors.joining(ALTERNATIVE)) + ")\\s+(?:" + CONSTRUCTIONS.stream().map(
                    construction -> Pattern.quote(construction.noun().preposition())
                ).distinct().collect(Collectors.joining(ALTERNATIVE)) + "))\\s+(?<object>" + OBJECT + ")"
    );

    private static final VerbForms COMMENCEMENT_FORMS = new LexicalCorpus("english/commencement").verbForms();

    private static final Pattern COMMENCEMENT = sentence(
        "(?<verb>" + verb(COMMENCEMENT_FORMS) + ")\\s+(?<object>" + OBJECT + ")"
    );

    private static final Pattern COMMENCE = pattern(
        "\\b(?:" + new LexicalCorpus("english/commencement").replacements().stream()
            .map(entry -> Pattern.quote(entry.pattern())).collect(Collectors.joining(ALTERNATIVE)) + ")\\b"
    );

    private static final Pattern HEREIN = pattern(
        "\\s*(?<subject>" + OBJECT + ")\\s+(?:(?:is|are|was|were)(?:\\s+not)?|isn't|aren't|wasn't|weren't)"
            + "\\s+(?:outlined|listed)\\s+(?<word>herein)[.!]\\s*"
    );

    /**
     * Reads every supported action in a complete simple or coordinated predicate.
     *
     * @return original matches, or no classification for an unsupported sentence
     */
    List<MatchResult> actions() {
        Matcher sentence = ACTIONS.matcher(this.wording());
        if (!sentence.matches() || !subject(sentence.group(SUBJECT_GROUP))) {
            return List.of();
        }
        List<MatchResult> phrases = PHRASE.matcher(this.wording()).results().toList();
        return phrases.stream().allMatch(phrase -> common(phrase.group("object"))) ? phrases : List.of();
    }

    /**
     * Locates commence only when the complete construction supplies a direct object.
     *
     * @return the original verb, with its inflection and offsets
     */
    public Optional<MatchResult> commencement() {
        Matcher sentence = COMMENCEMENT.matcher(this.wording());
        return sentence.matches() && subject(sentence.group(SUBJECT_GROUP)) && common(sentence.group("object"))
            ? COMMENCE.matcher(this.wording()).region(sentence.start("verb"), sentence.end("verb")).results()
                .findFirst()
            : Optional.empty();
    }

    /**
     * Reads herein as the scope adverb of a complete passive writing construction.
     *
     * @return the original clause without choosing what the scope refers to
     */
    public Optional<MatchResult> herein() {
        Matcher sentence = HEREIN.matcher(this.wording());
        return sentence.matches() && common(sentence.group(SUBJECT_GROUP)) ? Optional.of(sentence.toMatchResult())
            : Optional.empty();
    }

    private static boolean subject(String subject) {
        return PRONOUNS.contains(subject.toLowerCase(Locale.ROOT)) || common(subject);
    }

    private static boolean common(String phrase) {
        List<TaggedToken> tokens = TaggedWording.tokens(phrase);
        return tokens.getLast().tagged("NN") && !tokens.getLast().tagged("NNP");
    }

    private static String action(ActionWording construction) {
        return verb(construction.verb()) + "\\s+" + Pattern.quote(construction.noun().article()) + "\\s+"
            + Pattern.quote(construction.noun().word()) + "\\s+" + Pattern.quote(construction.noun().preposition());
    }

    private static String verb(VerbForms forms) {
        String base = Pattern.quote(forms.base());
        String present = Pattern.quote(forms.present());
        String past = Pattern.quote(forms.past());
        String progressive = Pattern.quote(forms.progressive());
        return "(?:" + base + "|" + present + "|" + past
            + "|(?:will|can|may|must|should|could|would|don't|doesn't|didn't|won't|can't|couldn't|"
            + "shouldn't|wouldn't|mustn't)\\s+"
            + base + "|(?:am|is|are|was|were|isn't|aren't|wasn't|weren't)\\s+" + progressive
            + "|(?:has|have|had|hasn't|haven't|hadn't)\\s+" + past + ")";
    }

    private static Pattern sentence(String predicate) {
        return pattern("\\s*" + SUBJECT + "\\s+" + predicate + "[.!]\\s*");
    }

    private static Pattern pattern(String expression) {
        return Pattern.compile(expression, Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CHARACTER_CLASS);
    }
}

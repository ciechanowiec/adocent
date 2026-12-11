package eu.ciechanowiec.adocent.rule.structure.heading;

import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.host.FailedRunException;
import eu.ciechanowiec.adocent.lexicon.NounTag;
import eu.ciechanowiec.adocent.vocabulary.Vocabulary;
import java.io.IOException;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.regex.MatchResult;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.languagetool.AnalyzedTokenReadings;
import org.languagetool.Languages;

/**
 * A bounded copular clause with a dictionary-established ordinary noun-phrase subject.
 *
 * <p>Unknown or proper-name heads, relative clauses and ambiguous noun/verb predicates establish
 * no violation. This recognizes a finite subset. It does not certify all other headings as noun phrases.
 *
 * @param language   the document language
 * @param vocabulary exact project names preserved by wording rules
 */
record HeadingClause(Language language, Vocabulary vocabulary) {

    private static final Pattern COPULA = Pattern.compile(
        "(?iuU)\\b(is|are|was|were|jest|są)\\b"
    );

    private static final Pattern SUBJECT = Pattern.compile("[\\p{L}\\p{M}' -]+\\s+");

    private static final Pattern EMPHASIS = Pattern.compile(
        "(?<![\\p{L}\\p{N}_*])([*_]{1,2})([\\p{L}\\p{M} ?!-]+)\\1(?![\\p{L}\\p{N}_*])"
    );

    private static final int EMPHASIZED_WORDS = 2;

    /*
     * A heading that opens with a subordinating word and goes on with a subject states a condition or
     * a moment, such as If You Win Your Case, rather than naming a topic. When is left to the check of
     * question-style openings, which reports every heading it opens.
     */
    private static final Pattern ENGLISH_SUBORDINATE = Pattern.compile(
        "(?iu)^\\s*(if|unless|before|after|once|while)\\s+(.+)$"
    );

    private static final Pattern POLISH_SUBORDINATE = Pattern.compile("(?iu)^\\s*(jeśli|gdy|zanim)\\s+(.+)$");

    private static final Pattern PRONOUN = Pattern.compile(
        "(?iu)(?:i|you|we|they|he|she|it)(?:['\\u2019](?:re|ve|ll|d|s|m))?"
    );

    private static final Pattern DETERMINER = Pattern.compile(
        "(?iu)the|a|an|your|my|our|their|his|her|its|this|that|these|those"
    );

    private static final Pattern WORD = Pattern.compile("[\\p{L}\\p{M}'\\u2019]+");

    private static final List<String> ENGLISH_FINITE = List.of("VBZ", "VBD", "MD");

    private static final List<String> POLISH_FINITE = List.of("verb:fin", "verb:praet", "verb:bedzie", "verb:pot");

    /**
     * Finds the first unambiguous copula after a simple ordinary noun phrase.
     *
     * @param text the unprotected author wording of the heading
     * @return the predicate's source offset, when the bounded clause is established
     */
    Optional<Integer> predicate(String text) {
        String prose = unformatted(text);
        return COPULA.matcher(prose).results()
            .filter(match -> !match.group().equals(match.group().toUpperCase(Locale.ROOT)))
            .filter(match -> this.vocabulary().outsideName(text, match.start(), match.end()))
            .filter(match -> !prose.substring(match.end()).isBlank())
            .filter(match -> this.subject(prose.substring(0, match.start())))
            .filter(match -> this.copula(match.group()))
            .map(MatchResult::start).findFirst();
    }

    /**
     * Finds a subordinating word that opens the heading and a clause, with its subject, after it.
     *
     * <p>English requires a subject pronoun, or a determiner whose noun phrase is followed by a finite
     * verb, so After an Earthquake stays a topic. Polish drops the pronoun, so the clause is
     * established by a finite verb anywhere after Jeśli, Gdy or Zanim.
     *
     * @param text the unprotected author wording of the heading
     * @return the subordinating word, with its source offset, when the clause is established
     */
    Optional<MatchResult> subordinate(String text) {
        String prose = unformatted(text);
        boolean english = this.language() == Language.ENGLISH;
        return Optional.of((english ? ENGLISH_SUBORDINATE : POLISH_SUBORDINATE).matcher(prose))
            .filter(Matcher::find)
            .map(Matcher::toMatchResult)
            .filter(match -> this.vocabulary().outsideName(text, match.start(1), match.end(1)))
            .filter(match -> this.clause(WORD.matcher(match.group(2)).results().map(MatchResult::group).toList()));
    }

    private boolean clause(List<String> words) {
        if (this.language() != Language.ENGLISH) {
            return this.finite(words, POLISH_FINITE);
        }
        return pronounSubject(words) || this.determinedSubject(words);
    }

    private static boolean pronounSubject(List<String> words) {
        return words.size() > 1 && PRONOUN.matcher(words.getFirst()).matches();
    }

    private boolean determinedSubject(List<String> words) {
        return words.size() > 2 && DETERMINER.matcher(words.getFirst()).matches()
            && this.finite(words.subList(2, words.size()), ENGLISH_FINITE);
    }

    private boolean finite(List<String> words, List<String> tags) {
        return !words.isEmpty() && this.tags(words.stream().map(word -> word.toLowerCase(Locale.ROOT)).toList())
            .stream().anyMatch(read -> tags.stream().anyMatch(read::hasPosTagStartingWith));
    }

    /**
     * Removes ordinary paired emphasis while retaining the original character offsets.
     *
     * @param text the authored heading text
     * @return wording with emphasis delimiters blanked
     */
    static String unformatted(String text) {
        StringBuilder prose = new StringBuilder(text);
        EMPHASIS.matcher(text).results().forEach(
            match -> {
                prose.replace(match.start(), match.start(EMPHASIZED_WORDS), " ".repeat(match.group(1).length()));
                prose.replace(match.end(EMPHASIZED_WORDS), match.end(), " ".repeat(match.group(1).length()));
            }
        );
        return prose.toString();
    }

    private boolean copula(String word) {
        return this.tags(List.of(word.toLowerCase(Locale.ROOT))).stream()
            .anyMatch(read -> read.hasPosTagStartingWith(this.language() == Language.ENGLISH ? "VB" : "verb:fin:"));
    }

    private boolean subject(String text) {
        if (!SUBJECT.matcher(text).matches()) {
            return false;
        }
        List<AnalyzedTokenReadings> words = this.tags(List.of(text.strip().split("\\s+")));
        return this.headed(words) && words.stream().skip(1).noneMatch(this::opener);
    }

    private boolean headed(List<AnalyzedTokenReadings> words) {
        return !words.isEmpty() && this.noun(words.getLast()) && words.stream().allMatch(this::nominal);
    }

    /*
     * A word that may open a clause, such as that, opens one when it follows the head of the subject,
     * as in No Claims That a Task Is Easy, where the copula belongs to the clause describing the claim.
     * Opening the subject, as in That Task Is Easy, it stays a determiner.
     */
    private boolean opener(AnalyzedTokenReadings word) {
        return this.language() == Language.ENGLISH && word.hasPosTagStartingWith("W");
    }

    private boolean noun(AnalyzedTokenReadings word) {
        return word.hasPosTagStartingWith(new NounTag(this.language()).prefix())
            && !word.hasPosTagStartingWith("NNP")
            && word.getReadings().stream().noneMatch(
                reading -> Optional.ofNullable(reading.getLemma())
                    .filter(lemma -> !lemma.isEmpty()).filter(lemma -> Character.isUpperCase(lemma.codePointAt(0)))
                    .isPresent()
            );
    }

    private boolean nominal(AnalyzedTokenReadings word) {
        List<String> tags = this.language() == Language.ENGLISH ? List.of("JJ", "DT", "PRP$", "VBN", "VBG")
            : List.of("adj:", "pact:", "ppas:");
        return this.noun(word) || tags.stream().anyMatch(word::hasPosTagStartingWith);
    }

    private List<AnalyzedTokenReadings> tags(List<String> words) {
        try {
            return Languages.getLanguageForShortCode(this.language().label()).getTagger().tag(words);
        } catch (IOException exception) {
            throw new FailedRunException("Cannot read the heading's noun-phrase subject", exception);
        }
    }
}

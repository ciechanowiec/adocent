package eu.ciechanowiec.adocent.rule.polish;

import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.facts.message.PolishMessage;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import eu.ciechanowiec.adocent.rule.wording.AuthoredSentence;
import eu.ciechanowiec.adocent.rule.wording.WordReadings;
import eu.ciechanowiec.adocent.wording.WordingCatalog;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.regex.MatchResult;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * A comma after a Polish opening phrase that has no verb.
 *
 * <p>Polish separates clauses with commas, not a phrase that opens a sentence, so {@code W przypadku
 * płatności elektronicznych, wydrukuj ...} carries a comma that doesn't belong there. The same opening
 * words can end in a clause of their own, as in {@code W przypadku, gdy ...} or {@code Dzięki temu,
 * że ...}, and then the comma is required. The check therefore reads only the first comma of a
 * sentence that opens with one of the listed phrases, and only when the dictionary gives every word
 * before it a reading and none of them a verb form. Verb, imperative, predicative and adverbial
 * participle readings count as verb forms, and so do {@code to} and {@code jest}, which can stand
 * for a predicate. A conjunction such as {@code lub} isn't read as the imperative it is spelled like.
 *
 * <p>A comma that opens an inserted clause or apposition stays unreported: the next word opens a
 * clause, as {@code który}, {@code czyli} or {@code gdzie} do, a preposition precedes such a word,
 * the words up to the next comma have no verb, as an apposition or a further list member has, or a
 * conjunction such as {@code lub} follows before the first verb and the word after the comma shares a
 * case with the word before it, as the last members of a list do. A comma inside a parenthesis that
 * the phrase leaves open is also unreported.
 */
record OpeningPhraseComma() implements BuiltInCheck {

    private static final WordReadings READINGS = new WordReadings(Language.POLISH);

    private static final Pattern OPENING = Pattern.compile(
        "(?iu)^\\s*(?<opening>w\\s+przypadku|w\\s+zależności\\s+od|dzięki|z\\s+uwagi\\s+na|ze\\s+względu\\s+na"
            + "|w\\s+razie|na\\s+podstawie)(?<phrase>\\s[^,]*?\\p{L}[^,]*),"
    );

    private static final Pattern WORD = Pattern.compile("[\\p{L}\\p{M}]+|\\p{N}+");

    private static final Pattern DIGITS = Pattern.compile("\\p{N}+");

    private static final List<String> VERB_FORMS = List.of("verb:", "pred", "pcon:", "pant:");

    private static final Set<String> PREDICATES = Set.of("to", "jest");

    private static final Set<String> CLAUSE_WORDS = Set.of(
        "że", "iż", "gdy", "gdyby", "kiedy", "jeśli", "jeżeli", "czy", "czyli", "co", "jak", "gdzie", "ile",
        "aby", "żeby", "by", "dlaczego", "skąd", "dokąd", "dopóki", "zanim", "ponieważ", "bo", "choć", "chociaż"
    );

    private static final Set<String> CONJUNCTIONS = Set.of("i", "oraz", "lub", "albo", "ani", "bądź");

    private static final Set<String> RELATIVE_LEMMAS = Set.of("który", "jaki", "kto", "co", "czyj");

    private static final List<String> DECLINED = List.of("subst:", "depr:", "adj:", "ppas:", "pact:", "ger:", "num:");

    private static final Pattern FIELDS = Pattern.compile(":");

    private static final Pattern CASES = Pattern.compile("\\.");

    private static final int CASE = 2;

    private static final String COMPLEMENTIZER = "comp";

    private static final String PREPOSITION = "prep:";

    @Override
    public RuleId id() {
        return PolishChecks.rule("OpeningPhraseComma");
    }

    @Override
    public List<Finding> findings(ParsedDocument parsed) {
        Language language = parsed.document().language();
        return AuthoredSentence.of(parsed).stream().flatMap(sentence -> in(sentence, language)).toList();
    }

    private static Stream<Finding> in(AuthoredSentence sentence, Language language) {
        Matcher match = OPENING.matcher(sentence.text());
        if (!match.find()) {
            return Stream.empty();
        }
        int comma = match.end() - 1;
        String opening = sentence.text().substring(match.start("opening"), comma).strip();
        String rest = sentence.text().substring(match.end());
        return Optional.of(match.group("phrase")).filter(OpeningPhraseComma::verbless)
            .filter(phrase -> !unclosed(phrase)).filter(phrase -> !inserted(phrase, rest)).stream().map(
                _ -> sentence.found(
                    comma, comma + 1,
                    WordingCatalog.carried().formatted(PolishMessage.OPENING_COMMA, language, opening)
                )
            );
    }

    private static boolean verbless(String phrase) {
        return words(phrase).noneMatch(word -> verb(word) || unknown(word) || clauseWord(word));
    }

    private static boolean unclosed(String phrase) {
        return phrase.chars().filter(character -> character == '(').count()
            > phrase.chars().filter(character -> character == ')').count();
    }

    private static boolean inserted(String phrase, String rest) {
        return opensClause(words(rest).limit(2).toList()) || closedWithoutVerb(rest) || listed(phrase, rest);
    }

    private static boolean listed(String phrase, String rest) {
        boolean joined = words(rest).takeWhile(word -> !verb(word))
            .anyMatch(word -> CONJUNCTIONS.contains(word.toLowerCase(Locale.ROOT)));
        Set<String> before = words(phrase).reduce((_, last) -> last).map(OpeningPhraseComma::cases)
            .orElse(Set.of());
        Set<String> after = words(rest).findFirst().map(OpeningPhraseComma::cases).orElse(Set.of());
        return joined && after.stream().anyMatch(before::contains);
    }

    private static Set<String> cases(String word) {
        return READINGS.of(word).stream().flatMap(token -> Optional.ofNullable(token.getPOSTag()).stream())
            .filter(tag -> DECLINED.stream().anyMatch(tag::startsWith)).map(FIELDS::split)
            .filter(fields -> fields.length > CASE).flatMap(fields -> CASES.splitAsStream(fields[CASE]))
            .collect(Collectors.toUnmodifiableSet());
    }

    private static boolean opensClause(List<String> following) {
        boolean direct = following.stream().limit(1).anyMatch(OpeningPhraseComma::opener);
        boolean prepositional = following.size() > 1 && preposition(following.getFirst())
            && opener(following.get(1));
        return direct || prepositional;
    }

    private static boolean closedWithoutVerb(String rest) {
        int stretchEnd = rest.indexOf(',');
        return stretchEnd >= 0 && words(rest.substring(0, stretchEnd)).noneMatch(OpeningPhraseComma::verb);
    }

    private static boolean preposition(String word) {
        return READINGS.of(word).stream().anyMatch(token -> WordReadings.tagged(token, PREPOSITION));
    }

    private static boolean opener(String word) {
        return CLAUSE_WORDS.contains(word.toLowerCase(Locale.ROOT)) || clauseWord(word)
            || READINGS.of(word).stream().anyMatch(token -> RELATIVE_LEMMAS.contains(WordReadings.lemma(token)));
    }

    private static boolean clauseWord(String word) {
        return "gdy".equalsIgnoreCase(word)
            || READINGS.of(word).stream().anyMatch(token -> WordReadings.tagged(token, COMPLEMENTIZER));
    }

    private static boolean verb(String word) {
        String lowercase = word.toLowerCase(Locale.ROOT);
        boolean conjunction = CONJUNCTIONS.contains(lowercase);
        boolean predicate = PREDICATES.contains(lowercase) || READINGS.of(word).stream().anyMatch(
            token -> VERB_FORMS.stream().anyMatch(prefix -> WordReadings.tagged(token, prefix))
        );
        return predicate && !conjunction;
    }

    private static boolean unknown(String word) {
        return !DIGITS.matcher(word).matches() && READINGS.of(word).isEmpty();
    }

    private static Stream<String> words(String text) {
        return WORD.matcher(text).results().map(MatchResult::group);
    }
}

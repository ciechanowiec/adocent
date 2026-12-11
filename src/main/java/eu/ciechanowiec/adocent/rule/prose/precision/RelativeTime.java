package eu.ciechanowiec.adocent.rule.prose.precision;

import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.facts.message.ProseSentenceMessage;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import eu.ciechanowiec.adocent.rule.prose.corpus.ProseCorpus;
import eu.ciechanowiec.adocent.rule.prose.corpus.TokenSweep;
import eu.ciechanowiec.adocent.rule.prose.reading.ProseLine;
import eu.ciechanowiec.adocent.rule.prose.reading.ProseReading;
import eu.ciechanowiec.adocent.rule.wording.Bilingual;
import eu.ciechanowiec.adocent.wording.WordingCatalog;
import java.util.List;
import java.util.Locale;
import java.util.regex.MatchResult;
import java.util.regex.Pattern;

/**
 * Rejects a time word whose meaning depends on the day the document was written.
 *
 * <p>A fact stated as holding currently, recently or in the future holds for a reader only on the day
 * of writing, and a reader a year later cannot tell whether it still does. A date says when the fact
 * held, so the reader can judge it.
 *
 * <p>A time word near a word addressing the reader, such as you or a Polish verb in the second
 * person, describes the moment the reader acts rather than the day of writing, so it is not
 * reported. Neither is a time word inside a quotation, which is the wording of someone else.
 */
record RelativeTime() implements BuiltInCheck {

    /*
     * How many words on each side of a time word are read for one addressing the reader.
     */
    private static final int REACH = 4;

    private static final Pattern WORD = Pattern.compile("[\\p{L}\\p{N}]+(?:['\\u2019]\\p{L}+)*");

    private static final Bilingual<Pattern> ADDRESSED = new Bilingual<>(
        Pattern.compile("you|your|you're|you\\u2019re|yours|users?|reader"),
        Pattern.compile(
            "\\p{L}+(?:asz|esz|isz|ysz)|należy|ty|twój|twoja|twoje|ciebie|tobie|użytkowni[kc]\\p{L}*"
        )
    );

    private static final Bilingual<TokenSweep> SWEEP = Bilingual.of(
        language -> new TokenSweep(
            ProseCorpus.words(ProseCorpus.of("relative-time", language)),
            WordingCatalog.carried().text(ProseSentenceMessage.RELATIVE_TIME, language),
            (line, match) -> line.unquoted(match) && !addressed(line, match, address(language))
        )
    );

    @Override
    public RuleId id() {
        return ProseReading.rule("RelativeTime");
    }

    @Override
    public List<Finding> findings(ParsedDocument parsed) {
        return SWEEP.in(parsed).found(parsed);
    }

    private static Pattern address(Language language) {
        return language == Language.POLISH ? ADDRESSED.polish() : ADDRESSED.english();
    }

    /*
     * The words are read from the prose of the line, so a word hidden by markup, such as one in a
     * monospaced span, neither addresses the reader nor counts towards the reach.
     */
    private static boolean addressed(ProseLine line, MatchResult match, Pattern address) {
        String text = line.unmarked();
        List<String> before = WORD.matcher(text.substring(0, match.start())).results()
            .map(MatchResult::group).toList();
        List<String> after = WORD.matcher(text.substring(match.end())).results()
            .map(MatchResult::group).limit(REACH).toList();
        return before.subList(Math.max(0, before.size() - REACH), before.size()).stream()
            .anyMatch(word -> reader(word, address))
            || after.stream().anyMatch(word -> reader(word, address));
    }

    private static boolean reader(String word, Pattern address) {
        return address.matcher(word.toLowerCase(Locale.ROOT)).matches();
    }
}

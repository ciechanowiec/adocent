package eu.ciechanowiec.adocent.rule.convention;

import eu.ciechanowiec.adocent.document.AuthorWording;
import eu.ciechanowiec.adocent.document.LanguageMarks;
import eu.ciechanowiec.adocent.document.ParagraphLanguages;
import eu.ciechanowiec.adocent.facts.Document;
import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.ParsedDocument;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import eu.ciechanowiec.adocent.rule.wording.DateNotation;
import eu.ciechanowiec.adocent.rule.wording.WordedLine;
import eu.ciechanowiec.adocent.vocabulary.Vocabulary;
import java.util.List;
import java.util.Set;
import java.util.regex.MatchResult;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * Requires named-month dates in the document's language.
 *
 * <p>A Polish full date or month and year closes its year with the marker r., as in 31 sierpnia
 * 2028 r., and the word roku in its place is reported as well. A year alone stays as written.
 *
 * @param vocabulary the exact names whose date strings are preserved
 */
record DateFormat(Vocabulary vocabulary) implements BuiltInCheck {

    private static final Pattern QUOTED = Pattern.compile("\"[^\"\n]+\"");

    /**
     * Reads dates without project vocabulary names.
     */
    DateFormat() {
        this(new Vocabulary(Set.of()));
    }

    @Override
    public RuleId id() {
        return ConventionChecks.rule("DateFormat");
    }

    @Override
    public List<Finding> findings(ParsedDocument parsed) {
        Document document = parsed.document();
        DateWording wording = new DateWording(parsed);
        List<Finding> found = wording.findings(
            this.vocabulary(), text -> DateNotation.defects(text, document.language()), said(document.language())
        );
        Stream<Finding> markers = document.language() == Language.POLISH ? Stream.of(
            wording.findings(
                this.vocabulary(), text -> unquoted(text, DateNotation.unmarked(text)), DateFormat::unmarked
            ),
            wording.findings(this.vocabulary(), text -> unquoted(text, DateNotation.worded(text)), DateFormat::worded)
        ).flatMap(List::stream) : Stream.empty();
        return Stream.of(found.stream(), markers, marked(parsed)).flatMap(findings -> findings).toList();
    }

    /**
     * Names the form of a Polish date whose year no marker closes.
     *
     * @param date the date as written
     * @return the explanation naming the date with its marker
     */
    static String unmarked(String date) {
        return "Write '%s r.': a Polish date closes its year with 'r.'".formatted(date);
    }

    /**
     * Names the form of a Polish date whose year the word roku closes.
     *
     * @param date the date as written, without the word
     * @return the explanation naming the date with its marker
     */
    static String worded(String date) {
        return "Write '%1$s r.' instead of '%1$s roku'".formatted(date);
    }

    /*
     * Wording an author marked as written in a language is read with the date notation of that
     * language, since the notation of the document doesn't read it.
     */
    private static Stream<Finding> marked(ParsedDocument parsed) {
        AuthorWording wording = new AuthorWording(parsed);
        LanguageMarks marks = new LanguageMarks(parsed.document().source());
        Set<Integer> routed = parsed.wording().isPresent() ? new ParagraphLanguages(parsed).routedLines() : Set.of();
        return Stream.of(Language.values()).flatMap(
            language -> marks.in(language.label(), wording::inline, routed).stream()
                .map(WordedLine::new)
                .flatMap(
                    line -> Stream.concat(
                        DateNotation.defects(line.wording(), language).stream()
                            .map(match -> line.found(match, said(language).formatted(line.matched(match)))),
                        language == Language.POLISH ? Stream.concat(
                            unquoted(line.wording(), DateNotation.unmarked(line.wording())).stream()
                                .map(match -> line.found(match, unmarked(line.matched(match)))),
                            unquoted(line.wording(), DateNotation.worded(line.wording())).stream()
                                .map(match -> line.found(match, worded(line.matched(match))))
                        ) : Stream.empty()
                    )
                )
        );
    }

    /*
     * A date inside quotation marks is someone else's wording, so its marker stays as quoted.
     */
    private static List<MatchResult> unquoted(String text, List<MatchResult> dates) {
        List<MatchResult> quotes = QUOTED.matcher(text).results().toList();
        return dates.stream().filter(
            date -> quotes.stream().noneMatch(quote -> quote.start() < date.start() && date.end() < quote.end())
        ).toList();
    }

    private static String said(Language language) {
        return ("'%%s' uses a date form outside the %s convention; "
            + "use '%s', '%s', or a four-digit year as appropriate")
            .formatted(
                language == Language.POLISH ? "Polish" : "English",
                DateNotation.fullExample(language), DateNotation.monthExample(language)
            );
    }
}

package eu.ciechanowiec.adocent.rule.convention;

import eu.ciechanowiec.adocent.document.language.ParagraphLanguages;
import eu.ciechanowiec.adocent.document.wording.AuthorWording;
import eu.ciechanowiec.adocent.document.wording.LanguageMarks;
import eu.ciechanowiec.adocent.facts.Document;
import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.facts.message.ConventionDateMessage;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import eu.ciechanowiec.adocent.rule.wording.DateNotation;
import eu.ciechanowiec.adocent.rule.wording.DateScan;
import eu.ciechanowiec.adocent.rule.wording.WordedLine;
import eu.ciechanowiec.adocent.vocabulary.Vocabulary;
import eu.ciechanowiec.adocent.wording.WordingCatalog;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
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
        Language language = document.language();
        DateWording wording = new DateWording(parsed);
        Map<String, DateScan> scans = new HashMap<>();
        Function<String, DateScan> scanned
            = text -> scans.computeIfAbsent(text, read -> DateScan.of(read, language));
        List<Finding> found = wording.findings(
            this.vocabulary(), text -> scanned.apply(text).defects(), date -> said(date, language, language)
        );
        Stream<Finding> markers = language == Language.POLISH ? Stream.of(
            wording.findings(
                this.vocabulary(), text -> unquoted(text, scanned.apply(text).unmarked()),
                date -> unmarked(date, language)
            ),
            wording.findings(
                this.vocabulary(), text -> unquoted(text, scanned.apply(text).worded()), date -> worded(date, language)
            )
        ).flatMap(List::stream) : Stream.empty();
        return Stream.of(found.stream(), markers, marked(parsed)).flatMap(findings -> findings).toList();
    }

    /**
     * Names the form of a Polish date whose year no marker closes.
     *
     * @param date     the date as written
     * @param language the language of the document the finding is worded for
     * @return the explanation naming the date with its marker
     */
    static String unmarked(String date, Language language) {
        return WordingCatalog.carried().formatted(ConventionDateMessage.UNMARKED_YEAR, language, date);
    }

    /**
     * Names the form of a Polish date whose year the word roku closes.
     *
     * @param date     the date as written, without the word
     * @param language the language of the document the finding is worded for
     * @return the explanation naming the date with its marker
     */
    static String worded(String date, Language language) {
        return WordingCatalog.carried().formatted(ConventionDateMessage.WORDED_YEAR, language, date);
    }

    /*
     * Wording an author marked as written in a language is read with the date notation of that
     * language, since the notation of the document doesn't read it. A delimited quote keeps the dates
     * of its source.
     */
    private static Stream<Finding> marked(ParsedDocument parsed) {
        Language wording = parsed.document().language();
        AuthorWording author = new AuthorWording(parsed);
        LanguageMarks marks = new LanguageMarks(parsed.document().source()).withoutQuotes();
        Set<Integer> routed = parsed.wording().isPresent() ? new ParagraphLanguages(parsed).routedLines() : Set.of();
        return Stream.of(Language.values()).flatMap(
            language -> marks.in(language.label(), author::inline, routed).stream()
                .map(WordedLine::new)
                .flatMap(line -> marked(line, language, wording))
        );
    }

    private static Stream<Finding> marked(WordedLine line, Language language, Language wording) {
        DateScan scan = DateScan.of(line.wording(), language);
        return Stream.of(
            scan.defects().stream().map(match -> line.found(match, said(line.matched(match), language, wording))),
            unquoted(line.wording(), scan.unmarked()).stream()
                .map(match -> line.found(match, unmarked(line.matched(match), wording))),
            unquoted(line.wording(), scan.worded()).stream()
                .map(match -> line.found(match, worded(line.matched(match), wording)))
        ).flatMap(found -> found);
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

    /*
     * The convention is the one of the language the date is written in, and the wording is the one of
     * the document, which differ where an author marks a passage as written in the other language.
     */
    private static String said(String date, Language convention, Language wording) {
        return WordingCatalog.carried().formatted(
            convention == Language.POLISH ? ConventionDateMessage.POLISH_DATE_FORM
                : ConventionDateMessage.ENGLISH_DATE_FORM,
            wording, date, DateNotation.fullExample(convention), DateNotation.monthExample(convention)
        );
    }
}

package eu.ciechanowiec.adocent.rule.english;

import eu.ciechanowiec.adocent.document.wording.AuthorWording;
import eu.ciechanowiec.adocent.facts.DocumentSource;
import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.facts.SourceLine;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.host.FailedRunException;
import eu.ciechanowiec.adocent.lexicon.LexicalCorpus;
import eu.ciechanowiec.adocent.lexicon.LexicalReplacement;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import eu.ciechanowiec.adocent.rule.wording.WordedLine;
import eu.ciechanowiec.adocent.rule.wording.WordingCase;
import eu.ciechanowiec.adocent.rule.wording.WordingCorpus;
import eu.ciechanowiec.adocent.vocabulary.TermText;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.regex.MatchResult;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * Keeps a contraction where a reader speaks one and a positive form whole at a clause boundary.
 *
 * <p>The corpus is matched however the phrase is cased, because a phrase that opens a sentence is
 * the same phrase that stands inside one. A negative contraction may close a clause, while a
 * positive subject-auxiliary contraction cannot stand there without its complement: {@code It
 * isn't.} is spoken English and {@code It's.} is not. A comma is treated as the same boundary by the
 * writing contract, including where it interrupts rather than closes a clause, so the rule gives
 * that house style one answer without trying to parse the sentence around it.
 *
 * <p>The expanded forms are matched in one walk. At {@code it is not}, that walk takes {@code it is}
 * and resumes after it, so the author receives the one repair {@code it's not} rather than a second,
 * overlapping repair of {@code is not} to {@code isn't}.
 *
 * <p>An object pronoun cannot contract with the predicate after its subject. When that reading
 * removes an {@code it is} candidate, matching resumes inside the skipped pair so that
 * {@code the file under it is not ready} still receives the repair {@code isn't}. A relative
 * {@code that is} after its noun is skipped the same way, so {@code data that is not needed} still
 * receives {@code isn't}.
 *
 * <p>A written-out {@code have} contracts with its subject only as the auxiliary of a perfect tense,
 * as in {@code we have checked}. Where {@code have} states an obligation or possession, as in
 * {@code we have to check} or {@code we have an index}, {@link PerfectTense} finds no participle
 * after it and the pair is skipped the same way, so {@code have not} after it is still read.
 *
 * <p>An expanded form stays unreported where the full form is meant: under emphasis of its own, in
 * a prohibition or a requirement, in a heading, and in that relative clause. {@link WrittenOut}
 * reads those places. A positive contraction before punctuation is reported in all of them.
 *
 * <p>A positive expanded form at the end of its clause stays unreported too, because it has no
 * spoken contraction there. {@link ClauseEnd} reads that boundary past the inline markup closing on
 * the form, so {@code xref:#id[keeps it as it is].} reads as the sentence it shows. A positive
 * contraction keeps its own, narrower test, and is reported only right before a comma, period,
 * question mark or exclamation mark: a parenthesis may interrupt it before its complement, as in
 * {@code it's (mostly) ready}.
 */
record Contractions() implements BuiltInCheck {

    private static final String BOUNDARIES = ",.?!";

    private static final String PRONOUN_COPULA = "it is";

    private static final List<Form> FORMS = new LexicalCorpus("english/contractions")
        .contractions()
        .stream()
        .map(Form::of)
        .toList();

    private static final Pattern EXPANDED = WordingCorpus.anyOf(
        FORMS.stream().map(Form::expanded).toList(), WordingCase.ANY
    );

    private static final Pattern POSITIVE_AT_BOUNDARY = WordingCorpus.anyOf(
        FORMS.stream()
            .filter(Form::positive)
            .map(form -> Pattern.quote(form.contracted()) + "(?=[%s])".formatted(BOUNDARIES))
            .toList(),
        WordingCase.ANY
    );

    @Override
    public RuleId id() {
        return EnglishChecks.rule("Contractions");
    }

    /*
     * The forms are matched in wording whose valid italic delimiters stand as spaces. An underscore
     * opening italics is markup rather than part of the word it touches, so _It is not ready._ is read
     * as the sentence it shows. Italic delimiters never span a line, so blanking them line by line
     * reads the same text as blanking the whole document, and every column stays where it was written.
     */
    @Override
    public List<Finding> findings(ParsedDocument parsed) {
        DocumentSource masked = new AuthorWording(parsed).masked();
        String written = parsed.document().source().text();
        Reading reading = new Reading(
            ObjectIt.of(written, masked.text()), WrittenOut.of(parsed, masked),
            PerfectTense.of(written, masked.text()), ClauseEnd.of(written, masked.text())
        );
        List<Finding> found = new ArrayList<>();
        int offset = 0;
        int position = 1;
        for (SourceLine line : masked.lines()) {
            if (!line.text().isBlank()) {
                found.addAll(on(new Place(worded(line), position, offset), reading).toList());
            }
            offset += line.text().length() + 1;
            position += 1;
        }
        return List.copyOf(found);
    }

    private static WordedLine worded(SourceLine line) {
        return new WordedLine(new SourceLine(line.path(), line.number(), new TermText(line.text()).unmarked()));
    }

    private static Stream<Finding> on(Place place, Reading reading) {
        return Stream.concat(expanded(place, reading), contracted(place.line()))
            .sorted(Comparator.comparingInt(finding -> finding.span().startColumn()));
    }

    private static Stream<Finding> expanded(Place place, Reading reading) {
        WordedLine line = place.line();
        List<Finding> findings = new ArrayList<>();
        Matcher matches = EXPANDED.matcher(line.wording());
        while (matches.find()) {
            MatchResult match = matches.toMatchResult();
            if (pairedElsewhere(place, match, reading)) {
                matches.region(match.start() + 1, line.wording().length());
            } else if (reported(place, match, reading)) {
                findings.add(expandedFinding(line, match));
            }
        }
        return findings.stream();
    }

    private static boolean reported(Place place, MatchResult match, Reading reading) {
        WordedLine line = place.line();
        return objected(place, match, reading)
            && !reading.kept().kept(place.position(), line.masked(), place.offset(), match);
    }

    /*
     * A pronoun governed by the phrase before it and a relative pronoun after its noun both belong
     * to that phrase rather than contracting with the verb, and a have outside a perfect tense is a
     * lexical verb rather than an auxiliary, so matching resumes inside the skipped pair: the verb
     * may still contract with the negation that follows it.
     */
    private static boolean pairedElsewhere(Place place, MatchResult match, Reading reading) {
        String matched = place.line().matched(match);
        int start = place.offset() + match.start();
        boolean governed = PRONOUN_COPULA.equalsIgnoreCase(matched) && reading.objects().at(start);
        boolean lexical = formOf(matched).auxiliaryHave() && !reading.perfect().after(place.offset() + match.end());
        return governed || lexical || reading.kept().relative(matched, start);
    }

    private static Finding expandedFinding(WordedLine line, MatchResult match) {
        String found = line.matched(match);
        String due = formOf(found).contracted();
        return line.found(
            match, "'%s' writes out in full what a reader speaks as '%s'".formatted(found, due)
        );
    }

    private static boolean objected(Place place, MatchResult match, Reading reading) {
        Form form = formOf(place.line().matched(match));
        return !form.positive() || !reading.ends().after(place.offset() + match.end());
    }

    private static Stream<Finding> contracted(WordedLine line) {
        return POSITIVE_AT_BOUNDARY.matcher(line.wording())
            .results()
            .map(
                match -> {
                    String found = line.matched(match);
                    String due = expandedOf(found);
                    return line.found(
                        match,
                        "'%s' contracts a positive form immediately before punctuation; write '%s' in full there"
                            .formatted(found, due)
                    );
                }
            );
    }

    private static Form formOf(String expanded) {
        return FORMS.stream()
            .filter(form -> form.matchesExpanded(expanded))
            .findFirst()
            .orElseThrow(
                () -> new FailedRunException(
                    "No contraction entry carries the expanded form '%s'".formatted(expanded)
                )
            );
    }

    private static String expandedOf(String contracted) {
        return FORMS.stream()
            .filter(form -> form.positive() && form.contracted().equalsIgnoreCase(contracted))
            .findFirst()
            .map(Form::expanded)
            .orElseThrow(
                () -> new FailedRunException(
                    "No positive contraction entry carries '%s'".formatted(contracted)
                )
            );
    }

    private record Place(WordedLine line, int position, int offset) {
    }

    private record Reading(ObjectIt objects, WrittenOut kept, PerfectTense perfect, ClauseEnd ends) {
    }

    private record Form(String expanded, Pattern expandedPattern, String contracted) {

        static Form of(LexicalReplacement entry) {
            return new Form(
                entry.pattern(), Pattern.compile(WordingCase.ANY.flagged(entry.pattern())), entry.replacement()
            );
        }

        boolean matchesExpanded(String wording) {
            return this.expandedPattern().matcher(wording).matches();
        }

        boolean positive() {
            return !this.contracted().endsWith("n't");
        }

        boolean auxiliaryHave() {
            return this.contracted().endsWith("'ve");
        }
    }
}

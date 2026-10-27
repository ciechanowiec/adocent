package eu.ciechanowiec.adocent.rule.terminology;

import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.ParsedDocument;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.facts.SourceLine;
import eu.ciechanowiec.adocent.facts.SourceSpan;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import eu.ciechanowiec.adocent.rule.polish.DefinedTerms;
import eu.ciechanowiec.adocent.rule.wording.NamedWording;
import eu.ciechanowiec.adocent.rule.wording.WordedLine;
import eu.ciechanowiec.adocent.rule.wording.Wording;
import eu.ciechanowiec.adocent.vocabulary.Vocabulary;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;

/**
 * Objects to one multi-word term or one word written in different forms in one document.
 *
 * <p>Two occurrences are the same term when their words have the same dictionary forms in the same
 * order, so inflection, plural and the articles around a term never make it another term. The form
 * the first occurrence chose is then the form of the term: the hyphen or space between two words,
 * the diacritics of a Polish word and, for a name, the order a Polish name puts its words in. The
 * case of every word whose case the language leaves to the author is the case the document writes
 * most often in the middle of a sentence, and lowercase when it writes a capital no more often than
 * lowercase. Every other occurrence written otherwise is reported
 * once, at the longest occurrence its run writes.
 *
 * <p>A single word or a two-word spelling written in two forms that differ only in how the word is
 * joined or in a foreign accent is one word as well, outside headings, and the form the document
 * writes more often is its form, as {@link WordForms} reads it. Where a term already reports an
 * occurrence, that finding stands alone. Complete names declared in the project vocabulary retain
 * their exact spelling.
 *
 * @param vocabulary the project's exact declared names
 */
record TermForm(Vocabulary vocabulary) implements BuiltInCheck {

    private static final Pattern DICTATED = Pattern.compile("^(?:=+\\s|\\.[^\\s.]).*");

    private static final String TABLE = "|===";

    private static final String CELL = "|";

    private static final Pattern EXAMPLE_DELIMITER = Pattern.compile("^={4,}$");

    /*
     * A Polish name the dictionary doesn't know is inflected by an ending written straight after it,
     * as in "SiteGroundu". These are the endings such a form adds to the name.
     */
    private static final Set<String> ENDINGS = Set.of("u", "a", "em", "ie", "owi", "ów", "y", "ach", "ami", "om");

    @Override
    public RuleId id() {
        return TerminologyChecks.rule("TermForm");
    }

    @Override
    public List<Finding> findings(ParsedDocument parsed) {
        Language language = parsed.document().language();
        TermReading reading = new TermReading(language);
        List<WordedLine> lines = lines(parsed);
        List<TermRun> runs = runs(parsed, lines, reading);
        List<TermRun> based = language == Language.POLISH ? based(runs) : runs;
        List<List<TermSpan>> spans = based.stream().map(TermRun::spans).toList();
        TermChoices choices = TermChoices.of(spans.stream().flatMap(List::stream).toList(), language);
        List<Finding> terms = spans.stream()
            .flatMap(run -> run.stream().flatMap(span -> departure(span, choices).stream()).limit(1))
            .toList();
        List<SourceLine> worded = lines.stream()
            .map(WordedLine::masked)
            .filter(line -> !DICTATED.matcher(line.text().strip()).matches())
            .toList();
        List<Finding> words = new WordForms(reading).findings(worded).stream()
            .filter(word -> terms.stream().noneMatch(term -> overlap(term.span(), word.span())))
            .toList();
        NamedWording names = new NamedWording(parsed.document(), this.vocabulary());
        return Stream.concat(terms.stream(), words.stream())
            .filter(finding -> names.outside(finding.span()))
            .toList();
    }

    private static boolean overlap(SourceSpan first, SourceSpan second) {
        boolean sameLine = first.path().equals(second.path()) && first.startLine() == second.startLine();
        return sameLine && first.startColumn() <= second.endColumn() && second.startColumn() <= first.endColumn();
    }

    private static Optional<Finding> departure(TermSpan span, TermChoices choices) {
        return choices.departed(span).map(
            chosen -> span.found(
                "'%s' conflicts with the document's form '%s'".formatted(span.written(), chosen.written())
            )
        );
    }

    private static List<WordedLine> lines(ParsedDocument parsed) {
        Set<String> examples = examples(parsed.document().source().lines());
        DefinedTerms defined = DefinedTerms.of(parsed);
        return new Wording(parsed).lines().stream()
            .filter(line -> !examples.contains(place(line.masked())))
            .map(
                line -> new WordedLine(
                    new SourceLine(
                        line.masked().path(), line.masked().number(), defined.masked(line.wording())
                    )
                )
            )
            .toList();
    }

    private static List<TermRun> runs(ParsedDocument parsed, List<WordedLine> lines, TermReading reading) {
        Map<String, String> written = parsed.document().source().lines().stream()
            .collect(Collectors.toMap(TermForm::place, SourceLine::text, (first, _) -> first));
        return IntStream.range(0, lines.size())
            .boxed()
            .flatMap(index -> runs(lines, index, written, reading).stream())
            .toList();
    }

    private static List<TermRun> runs(
        List<WordedLine> lines, int index, Map<String, String> written, TermReading reading
    ) {
        SourceLine line = lines.get(index).masked();
        TermLine terms = new TermLine(line.text(), written.getOrDefault(place(line), ""), dictated(lines, index));
        return terms.runs(reading).stream().map(words -> new TermRun(line, words)).toList();
    }

    /*
     * The heading row of a table is written in the case of a heading, and a table's first row is its
     * heading row often enough that its case is not read as a choice.
     */
    private static boolean dictated(List<WordedLine> lines, int index) {
        String wording = lines.get(index).wording().strip();
        boolean heading = DICTATED.matcher(wording).matches();
        boolean cell = wording.startsWith(CELL) && !wording.startsWith(TABLE);
        boolean header = cell && opensTable(lines, index);
        return heading || header;
    }

    private static boolean opensTable(List<WordedLine> lines, int index) {
        long delimiters = lines.subList(0, index).stream().filter(TermForm::delimits).count();
        return index > 0 && delimits(lines.get(index - 1)) && delimiters % 2 == 1;
    }

    private static boolean delimits(WordedLine line) {
        return line.wording().strip().startsWith(TABLE);
    }

    private static List<TermRun> based(List<TermRun> runs) {
        Set<String> unknown = runs.stream()
            .flatMap(run -> run.words().stream())
            .filter(word -> !word.known() && word.capitalized())
            .map(TermWord::lemma)
            .collect(Collectors.toSet());
        Map<String, String> bases = unknown.stream()
            .flatMap(form -> unknown.stream().filter(base -> inflects(form, base)).map(base -> Map.entry(form, base)))
            .collect(Collectors.toMap(Map.Entry::getKey, Map.Entry::getValue, (first, _) -> first));
        return runs.stream().map(run -> run.comparedAs(bases)).toList();
    }

    /*
     * An example block displays sample text, and a sample is written in the terms of what it
     * illustrates rather than in the terms of the document around it, as when a bad example shows the
     * form a good example corrects.
     */
    private static Set<String> examples(List<SourceLine> source) {
        Set<String> inside = new HashSet<>();
        String open = "";
        for (SourceLine line : source) {
            open = visited(line, open, inside);
        }
        return inside;
    }

    private static String visited(SourceLine line, String open, Set<String> inside) {
        boolean delimits = EXAMPLE_DELIMITER.matcher(line.text()).matches();
        if (!delimits && !open.isEmpty()) {
            inside.add(place(line));
        }
        return delimits ? toggled(open, line.text()) : open;
    }

    private static String toggled(String open, String delimiter) {
        boolean closes = open.equals(delimiter);
        String opened = open.isEmpty() ? delimiter : open;
        return closes ? "" : opened;
    }

    private static boolean inflects(String form, String base) {
        boolean longer = form.length() > base.length() && form.startsWith(base);
        return longer && ENDINGS.contains(form.substring(base.length()));
    }

    private static String place(SourceLine line) {
        return line.path() + ":" + line.number();
    }
}

package eu.ciechanowiec.adocent.rule.terminology;

import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.ParsedDocument;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.facts.SourceLine;
import eu.ciechanowiec.adocent.facts.SourceSpan;
import eu.ciechanowiec.adocent.facts.TerminologyMessage;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import eu.ciechanowiec.adocent.rule.markup.AnchoredName;
import eu.ciechanowiec.adocent.rule.wording.NamedWording;
import eu.ciechanowiec.adocent.rule.wording.WordedLine;
import eu.ciechanowiec.adocent.vocabulary.Vocabulary;
import eu.ciechanowiec.adocent.wording.WordingCatalog;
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
 * order, so inflection, plural and the articles around a term never make it another term, while the
 * same words in another order write another phrase. The form the first occurrence chose is then the
 * form of the term: the hyphen or space between two words and the diacritics of a Polish word. The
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
 * <p>A name the document defines at an anchor takes its form from its definition rather than from
 * how often each form occurs, as {@link DefinedNames} reads it. Its uses are compared with that
 * definition alone, so their words take part in no other term, and a word inside one defined name is
 * never a form of another.
 *
 * @param vocabulary the project's exact declared names
 */
record TermForm(Vocabulary vocabulary) implements BuiltInCheck {

    private static final Pattern DICTATED = Pattern.compile("^(?:=+\\s|\\.[^\\s.]).*");

    private static final String TABLE = "|===";

    private static final String CELL = "|";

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
        List<WordedLine> lines = new TermLines(parsed).all();
        Map<String, String> written = parsed.document().source().lines().stream()
            .collect(Collectors.toMap(TermLines::place, SourceLine::text, (first, _) -> first));
        DefinedNames defined = DefinedNames.of(AnchoredName.of(parsed, this.vocabulary()), reading);
        List<DefinedUse> uses = uses(lines, written, defined, reading);
        Map<AnchoredName, String> forms = defined.forms(uses);
        List<Finding> definitions = uses.stream()
            .flatMap(use -> departure(use, forms, language).stream())
            .toList();
        List<String> owned = owned(lines, uses);
        List<TermRun> runs = IntStream.range(0, lines.size()).boxed().flatMap(
            index -> {
                SourceLine line = withText(lines.get(index).masked(), owned.get(index));
                return line(lines, index, written, owned.get(index)).runs(reading).stream()
                    .map(words -> new TermRun(line, words));
            }
        ).toList();
        List<TermRun> based = language == Language.POLISH ? based(runs) : runs;
        List<List<TermSpan>> spans = based.stream().map(TermRun::spans).toList();
        TermChoices choices = TermChoices.of(spans.stream().flatMap(List::stream).toList(), language);
        List<Finding> terms = spans.stream()
            .flatMap(run -> run.stream().flatMap(span -> departure(span, choices, language).stream()).limit(1))
            .toList();
        List<SourceLine> worded = IntStream.range(0, lines.size())
            .filter(index -> !DICTATED.matcher(lines.get(index).wording().strip()).matches())
            .mapToObj(index -> withText(lines.get(index).masked(), owned.get(index)))
            .toList();
        List<Finding> words = new WordForms(reading).findings(worded).stream()
            .filter(word -> terms.stream().noneMatch(term -> overlap(term.span(), word.span())))
            .toList();
        NamedWording names = new NamedWording(parsed.document(), this.vocabulary());
        return Stream.of(definitions, terms, words).flatMap(List::stream)
            .filter(finding -> names.outside(finding.span()))
            .toList();
    }

    private static boolean overlap(SourceSpan first, SourceSpan second) {
        boolean sameLine = first.path().equals(second.path()) && first.startLine() == second.startLine();
        return sameLine && first.startColumn() <= second.endColumn() && second.startColumn() <= first.endColumn();
    }

    private static Optional<Finding> departure(TermSpan span, TermChoices choices, Language language) {
        return choices.departed(span).map(chosen -> span.found(variant(language, span.written(), chosen.written())));
    }

    private static Optional<Finding> departure(DefinedUse use, Map<AnchoredName, String> forms, Language language) {
        String form = forms.getOrDefault(use.name(), use.name().name());
        return Optional.of(use).filter(departing -> departing.departs(form))
            .map(departing -> departing.found(variant(language, departing.written(), form)));
    }

    private static String variant(Language language, String written, String chosen) {
        return WordingCatalog.carried().formatted(TerminologyMessage.TERM_VARIANT, language, written, chosen);
    }

    private static List<DefinedUse> uses(
        List<WordedLine> lines, Map<String, String> written, DefinedNames defined, TermReading reading
    ) {
        return IntStream.range(0, lines.size()).boxed().flatMap(
            index -> {
                WordedLine line = lines.get(index);
                return defined.uses(line.masked(), line(lines, index, written, line.wording()).cut(reading)).stream();
            }
        ).toList();
    }

    /*
     * A defined name is compared with its definition alone, so its uses are blanked out of the wording
     * that other terms and single words are compared in, the way a capitalized Polish short name is.
     */
    private static List<String> owned(List<WordedLine> lines, List<DefinedUse> uses) {
        Map<String, List<DefinedUse>> placed = uses.stream()
            .collect(Collectors.groupingBy(use -> TermLines.place(use.line())));
        return lines.stream().map(
            line -> placed.getOrDefault(TermLines.place(line.masked()), List.of()).stream()
                .reduce(line.wording(), (text, use) -> use.blanked(text), (first, _) -> first)
        ).toList();
    }

    private static SourceLine withText(SourceLine line, String text) {
        return new SourceLine(line.path(), line.number(), text);
    }

    /*
     * Whether the markup of a line dictates the case of its words is read from the line as its author
     * wrote it, before the uses of defined names are blanked out of it.
     */
    private static TermLine line(List<WordedLine> lines, int index, Map<String, String> written, String wording) {
        String place = TermLines.place(lines.get(index).masked());
        return new TermLine(wording, written.getOrDefault(place, ""), dictated(lines, index));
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

    private static boolean inflects(String form, String base) {
        boolean longer = form.length() > base.length() && form.startsWith(base);
        return longer && ENDINGS.contains(form.substring(base.length()));
    }
}

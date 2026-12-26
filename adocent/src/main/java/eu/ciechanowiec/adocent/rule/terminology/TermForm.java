package eu.ciechanowiec.adocent.rule.terminology;

import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.facts.SourceSpan;
import eu.ciechanowiec.adocent.facts.message.TerminologyMessage;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import eu.ciechanowiec.adocent.rule.wording.NamedWording;
import eu.ciechanowiec.adocent.vocabulary.Vocabulary;
import eu.ciechanowiec.adocent.wording.WordingCatalog;
import java.util.List;
import java.util.Optional;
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

    @Override
    public RuleId id() {
        return TerminologyChecks.rule("TermForm");
    }

    @Override
    public List<Finding> findings(ParsedDocument parsed) {
        Language language = parsed.document().language();
        TermReading reading = new TermReading(language);
        TermSource source = TermSource.of(parsed);
        DefinedForms defined = DefinedForms.of(parsed, this.vocabulary(), source, reading);
        List<String> owned = defined.owned(source.lines());
        List<Finding> terms = terms(source.runs(reading, owned, language), language);
        List<Finding> words = words(new WordForms(reading), source, owned, terms);
        return this.outsideNames(parsed, Stream.of(defined.findings(language), terms, words));
    }

    /**
     * Words the message about a term or a defined name written in another form.
     *
     * @param language the language of the document
     * @param written  the form the document writes
     * @param chosen   the form the term takes
     * @return the message
     */
    static String variant(Language language, String written, String chosen) {
        return WordingCatalog.carried().formatted(TerminologyMessage.TERM_VARIANT, language, written, chosen);
    }

    /*
     * Each run reports one occurrence at most, the longest it writes.
     */
    private static List<Finding> terms(List<TermRun> runs, Language language) {
        List<List<TermSpan>> spans = runs.stream().map(TermRun::spans).toList();
        TermChoices choices = TermChoices.of(spans.stream().flatMap(List::stream).toList(), language);
        return spans.stream()
            .flatMap(run -> run.stream().flatMap(span -> departure(span, choices, language).stream()).limit(1))
            .toList();
    }

    /*
     * Where a term already reports an occurrence, that finding stands alone.
     */
    private static List<Finding> words(WordForms forms, TermSource source, List<String> owned, List<Finding> terms) {
        return forms.findings(source.worded(owned)).stream()
            .filter(word -> terms.stream().noneMatch(term -> overlap(term.span(), word.span())))
            .toList();
    }

    private List<Finding> outsideNames(ParsedDocument parsed, Stream<List<Finding>> found) {
        NamedWording names = new NamedWording(parsed.document(), this.vocabulary());
        return found.flatMap(List::stream)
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
}

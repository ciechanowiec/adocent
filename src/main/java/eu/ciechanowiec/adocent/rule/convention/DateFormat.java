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
import java.util.stream.Stream;

/**
 * Requires named-month dates in the document's language.
 *
 * @param vocabulary the exact names whose date strings are preserved
 */
record DateFormat(Vocabulary vocabulary) implements BuiltInCheck {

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
        List<Finding> found = new DateWording(parsed).findings(
            this.vocabulary(), text -> DateNotation.defects(text, document.language()), said(document.language())
        );
        return Stream.concat(found.stream(), marked(parsed)).toList();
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
                    line -> DateNotation.defects(line.wording(), language).stream()
                        .map(match -> line.found(match, said(language).formatted(line.matched(match))))
                )
        );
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

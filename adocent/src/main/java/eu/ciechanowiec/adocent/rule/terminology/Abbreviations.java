package eu.ciechanowiec.adocent.rule.terminology;

import eu.ciechanowiec.adocent.facts.DocumentSource;
import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.facts.SourceSpan;
import eu.ciechanowiec.adocent.facts.message.TerminologyMessage;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import eu.ciechanowiec.adocent.rule.wording.Bilingual;
import eu.ciechanowiec.adocent.rule.wording.SwappedWording;
import eu.ciechanowiec.adocent.rule.wording.WordingCase;
import eu.ciechanowiec.adocent.vocabulary.Vocabulary;
import eu.ciechanowiec.adocent.wording.WordingCatalog;
import java.util.List;
import java.util.regex.Pattern;

/**
 * Objects to a word shortened in prose where the whole word belongs.
 *
 * <p>The corpus is matched however the shortened word is cased, because a shortening is the same
 * shortening wherever a sentence puts it.
 *
 * <p>A short form may also be part of a term a field writes that way, such as {@code init} in
 * {@code init container}. A short form inside a multiword term of the project vocabulary is left
 * alone, in the case the vocabulary writes, and also where the last word of the term takes an ending,
 * as in {@code init containers}.
 *
 * @param vocabulary the project's declared spellings
 */
record Abbreviations(Vocabulary vocabulary) implements BuiltInCheck {

    private static final Bilingual<SwappedWording> SWEEP = Bilingual.of(
        language -> SwappedWording.of(
            "terminology/abbreviations-%s".formatted(language.label()),
            WordingCase.ANY_SCRIPT
        )
    );

    @Override
    public RuleId id() {
        return TerminologyChecks.rule("Abbreviations");
    }

    @Override
    public List<Finding> findings(ParsedDocument parsed) {
        DocumentSource source = parsed.document().source();
        List<Pattern> terms = this.vocabulary().names().stream()
            .map(name -> Pattern.compile("(?<![\\p{L}\\p{N}])" + Pattern.quote(name) + "\\p{L}*"))
            .toList();
        return SWEEP.in(parsed)
            .found(
                parsed, WordingCatalog.carried().text(TerminologyMessage.SHORTENED_WORD, parsed.document().language())
            ).stream()
            .filter(finding -> !termed(finding.span(), source, terms)).toList();
    }

    private static boolean termed(SourceSpan span, DocumentSource source, List<Pattern> terms) {
        int from = span.startColumn() - 1;
        int until = span.endColumn();
        return source.written(span).filter(
            text -> terms.stream()
                .flatMap(term -> term.matcher(text).results())
                .anyMatch(term -> term.start() <= from && until <= term.end())
        ).isPresent();
    }
}

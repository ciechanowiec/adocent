package eu.ciechanowiec.adocent.rule.prose.fluff;

import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.facts.SourceSpan;
import eu.ciechanowiec.adocent.facts.message.ProseMessage;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import eu.ciechanowiec.adocent.rule.prose.precision.Uncomparables;
import eu.ciechanowiec.adocent.rule.prose.reading.ProseReading;
import eu.ciechanowiec.adocent.rule.wording.Bilingual;
import eu.ciechanowiec.adocent.wording.WordingCatalog;
import java.util.List;

/**
 * Rejects a vague word that weakens a claim without stating its limits.
 *
 * <p>An intensifier such as very or bardzo grades the word after it without saying by how much, and
 * a word such as really or naprawdę adds emphasis that carries no information. Either the claim holds
 * and the word is noise, or the claim has limits the sentence must state.
 *
 * <p>A degree word is reported only directly before a word the dictionary reads as an adjective or an
 * adverb, which keeps out the very first, quite a few and dość kontekstu. The degree word the absolute
 * adjective check already reports on, as in very unique, is left to that check, so the writer reads
 * one finding about it.
 */
record WeakeningWords() implements BuiltInCheck {

    private static final Bilingual<WeakeningReading> READINGS = new Bilingual<>(
        WeakeningReading.english(), WeakeningReading.polish()
    );

    private static final Uncomparables GRADED = new Uncomparables();

    @Override
    public RuleId id() {
        return ProseReading.rule("WeakeningWords");
    }

    @Override
    public List<Finding> findings(ParsedDocument parsed) {
        WeakeningReading reading = READINGS.in(parsed);
        List<SourceSpan> graded = GRADED.findings(parsed).stream().map(Finding::span).toList();
        String message = WordingCatalog.carried().text(ProseMessage.WEAKENING, parsed.document().language());
        return new ProseReading(parsed).lines().stream()
            .flatMap(line -> reading.found(line, message))
            .filter(finding -> graded.stream().noneMatch(span -> within(finding.span(), span)))
            .toList();
    }

    /*
     * Both findings cover one word or phrase of one line, so the line and the columns decide.
     */
    private static boolean within(SourceSpan inner, SourceSpan outer) {
        return sameLine(inner, outer) && inner.startColumn() >= outer.startColumn()
            && inner.endColumn() <= outer.endColumn();
    }

    private static boolean sameLine(SourceSpan inner, SourceSpan outer) {
        return inner.path().equals(outer.path()) && inner.startLine() == outer.startLine();
    }
}

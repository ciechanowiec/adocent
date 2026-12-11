package eu.ciechanowiec.adocent.rule.source;

import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.facts.message.SourceMessage;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import eu.ciechanowiec.adocent.rule.source.entry.SourceReading;
import eu.ciechanowiec.adocent.rule.source.quote.QuoteCheck;
import eu.ciechanowiec.adocent.rule.source.quote.QuoteOmissions;
import eu.ciechanowiec.adocent.wording.WordingCatalog;
import java.util.List;
import java.util.Optional;

/**
 * Rejects a quote that is not in the text of the source it was taken from.
 *
 * <p>The quote is what binds a claim to its source, and it is checked against the archived copy the
 * reader opens rather than against the source as it stands today. A quote the archived copy does not
 * carry is therefore not a source that moved: it is support that was never there or that the entry
 * has since been pointed away from, and either way the claim now rests on nothing the reader can
 * find. A quote that leaves wording out marks each omission with {@code [...]}. A quote the archived
 * copy carries only once another mark, such as three bare periods, is read as an omission is reported
 * too, with the one marker named, because that mark can be wording of the source itself.
 *
 * @param evidence the quotes of a document searched for in their sources, gathered once each
 */
record QuoteFound(ProjectEvidence evidence) implements BuiltInCheck {

    @Override
    public RuleId id() {
        return SourceReading.rule("QuoteFound");
    }

    @Override
    public List<Finding> findings(ParsedDocument parsed) {
        return this.evidence()
            .quotes(parsed)
            .stream()
            .flatMap(check -> wording(check, parsed.document().language()).map(check::found).stream())
            .toList();
    }

    private static Optional<String> wording(QuoteCheck check, Language language) {
        WordingCatalog said = WordingCatalog.carried();
        return switch (check.outcome()) {
            case MISSING -> Optional.of(said.formatted(SourceMessage.QUOTE_MISSING, language, check.path()));
            case MISMARKED -> check.item().quote().flatMap(quote -> new QuoteOmissions(quote).variant())
                .map(variant -> said.formatted(SourceMessage.QUOTE_MISMARKED, language, check.path(), variant));
            case VERIFIED, UNREADABLE, UNRECOGNIZED -> Optional.empty();
        };
    }
}

package eu.ciechanowiec.adocent.rule.terminology;

import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.SourceSpan;
import eu.ciechanowiec.adocent.facts.message.TerminologyMessage;
import eu.ciechanowiec.adocent.rule.EarlierPlace;
import eu.ciechanowiec.adocent.rule.wording.AcronymExpansion;
import eu.ciechanowiec.adocent.rule.wording.AcronymOccurrences;
import eu.ciechanowiec.adocent.wording.WordingCatalog;
import java.util.Comparator;
import java.util.List;
import java.util.regex.MatchResult;

/**
 * The wording of the finding on an acronym used without its expansion.
 *
 * <p>An expansion written before the use but outside its top-level section is named in the form the
 * writer repeats, so the writer doesn't search for an expansion that is missing.
 *
 * @param written     the expansions the document writes, one for each acronym position
 * @param occurrences the acronym occurrences that place an offset in its source
 * @param language    the language of the checked text
 */
record MissingExpansionMessage(List<AcronymExpansion> written, AcronymOccurrences occurrences, Language language) {

    /**
     * Copies the expansions so that the message names the expansions it was given.
     */
    MissingExpansionMessage {
        written = List.copyOf(written);
    }

    /**
     * Words the finding on one use.
     *
     * @param use the acronym used without its expansion
     * @return the message, which names an earlier expansion outside the scope of the use if there is one
     */
    String of(MatchResult use) {
        SourceSpan here = this.occurrences().span(use);
        return this.written().stream()
            .filter(expansion -> AcronymRepetitions.same(expansion, use) && expansion.offset() <= use.start())
            .max(Comparator.comparingInt(AcronymExpansion::first))
            .map(
                expansion -> WordingCatalog.carried().formatted(
                    TerminologyMessage.ACRONYM_OTHER_SECTION, this.language(), use.group(),
                    new EarlierPlace(this.occurrences().span(expansion.first()), here).said(this.language()),
                    expansion.established()
                )
            ).orElseGet(
                () -> WordingCatalog.carried().formatted(
                    TerminologyMessage.ACRONYM_UNEXPANDED, this.language(), use.group(), use.group()
                )
            );
    }
}

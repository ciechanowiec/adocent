package eu.ciechanowiec.adocent.rule.citation;

import eu.ciechanowiec.adocent.document.bibliography.EntryBlock;
import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.message.CitationEntryMessage;
import eu.ciechanowiec.adocent.wording.WordingCatalog;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.stream.Stream;

/**
 * Physical field requirements shared by declared entries and explicit orphan records.
 *
 * @param block the actual field record
 */
record SourceFieldForm(EntryBlock block, Language language) {

    private static final WordingCatalog WORDING = WordingCatalog.carried();

    /**
     * Reports repeated keys and proven physical layout violations.
     *
     * @return structural field findings at their original positions or known owner
     */
    List<Finding> findings() {
        Collection<String> seen = new HashSet<>();
        return Stream.concat(
            this.block().fields().stream().filter(field -> !seen.add(field.identity()))
                .map(
                    field -> Finding.at(
                        field.line(), WORDING.formatted(CitationEntryMessage.FIELD_TWICE, this.language(), field.key())
                    )
                ),
            this.block().divided().stream().map(
                line -> Finding.at(
                    line, WORDING.text(CitationEntryMessage.FIELD_LINE, this.language())
                )
            )
        ).toList();
    }
}

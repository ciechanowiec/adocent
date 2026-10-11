package eu.ciechanowiec.adocent.rule.citation;

import eu.ciechanowiec.adocent.document.EntryBlock;
import eu.ciechanowiec.adocent.facts.Finding;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.stream.Stream;

/**
 * Physical field requirements shared by declared entries and explicit orphan records.
 *
 * @param block the actual field record
 */
record SourceFieldForm(EntryBlock block) {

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
                        field.line(), "The field \"%s\" is written twice in one entry"
                            .formatted(field.key())
                    )
                ),
            this.block().divided().stream().map(
                line -> Finding.at(
                    line, "Each source field and its value must occupy one physical source line "
                        + "without shared or attached content"
                )
            )
        ).toList();
    }
}

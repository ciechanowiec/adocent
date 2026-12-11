package eu.ciechanowiec.adocent.rule.diagram.drawio;

import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.message.DiagramDrawioMessage;
import eu.ciechanowiec.adocent.facts.message.FindingWording;
import eu.ciechanowiec.adocent.wording.WordingCatalog;
import java.util.List;
import java.util.Optional;

/**
 * One proven source defect, before it is attached to each original image occurrence.
 *
 * @param rule      the structural rule name
 * @param page      page ID or one-based page index, absent when the source was not read far enough to name it
 * @param detail    the identity of the predicate and repair, without diagram labels
 * @param arguments the stable identifiers the detail names, and the identity of a reason it names
 */
record DrawioIssue(String rule, Optional<String> page, DiagramDrawioMessage detail, List<Object> arguments) {

    DrawioIssue {
        arguments = List.copyOf(arguments);
    }

    String message(String asset, Language language) {
        WordingCatalog wording = WordingCatalog.carried();
        String named = this.page().orElseGet(() -> wording.text(DiagramDrawioMessage.UNKNOWN_PAGE, language));
        Object[] filled = this.arguments().stream().map(
            argument -> argument instanceof FindingWording reason ? wording.text(reason, language) : argument
        ).toArray();
        return wording.formatted(
            DiagramDrawioMessage.SOURCE, language, asset, named, wording.formatted(this.detail(), language, filled)
        );
    }
}

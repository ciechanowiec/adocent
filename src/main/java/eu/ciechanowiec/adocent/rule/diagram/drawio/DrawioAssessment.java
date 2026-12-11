package eu.ciechanowiec.adocent.rule.diagram.drawio;

import eu.ciechanowiec.adocent.facts.message.DiagramDrawioMessage;
import java.util.List;
import java.util.Optional;

/**
 * An assessment's coverage and proven defects. Operational failures are propagated separately.
 *
 * @param supported whether every identified model was in the supported encoding and cell subset
 * @param issues    the defects established in supported pages
 */
record DrawioAssessment(boolean supported, List<DrawioIssue> issues) {

    DrawioAssessment {
        issues = List.copyOf(issues);
    }

    static DrawioAssessment malformed(Optional<String> page, DrawioMalformedException exception) {
        return new DrawioAssessment(
            true, List.of(
                new DrawioIssue("DrawioParse", page, DiagramDrawioMessage.MALFORMED, List.of(exception.reason()))
            )
        );
    }
}

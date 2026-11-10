package eu.ciechanowiec.adocent.rule.diagram.drawio;

import java.util.List;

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

    static DrawioAssessment malformed(String page, DrawioMalformedException exception) {
        return new DrawioAssessment(
            true, List.of(
                new DrawioIssue(
                    "DrawioParse", page, exception.getMessage() + "; repair the source and export the image again"
                )
            )
        );
    }
}

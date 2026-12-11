package eu.ciechanowiec.adocent.rule.diagram.drawio;

import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.message.DiagramDrawioReasonMessage;
import eu.ciechanowiec.adocent.wording.WordingCatalog;

/**
 * A defect in a positively identified draw.io encoding, carrying no untrusted XML or labels.
 */
final class DrawioMalformedException extends RuntimeException {

    private final DiagramDrawioReasonMessage reason;

    DrawioMalformedException(DiagramDrawioReasonMessage reason) {
        super(WordingCatalog.carried().text(reason, Language.ENGLISH));
        this.reason = reason;
    }

    DrawioMalformedException(DiagramDrawioReasonMessage reason, Throwable cause) {
        super(WordingCatalog.carried().text(reason, Language.ENGLISH), cause);
        this.reason = reason;
    }

    DiagramDrawioReasonMessage reason() {
        return this.reason;
    }
}

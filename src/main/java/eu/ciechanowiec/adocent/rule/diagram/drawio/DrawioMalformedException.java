package eu.ciechanowiec.adocent.rule.diagram.drawio;

/**
 * A defect in a positively identified draw.io encoding, carrying no untrusted XML or labels.
 */
final class DrawioMalformedException extends RuntimeException {

    DrawioMalformedException(String message) {
        super(message);
    }

    DrawioMalformedException(String message, Throwable cause) {
        super(message, cause);
    }
}

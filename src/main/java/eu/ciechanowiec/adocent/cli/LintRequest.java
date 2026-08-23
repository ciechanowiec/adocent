package eu.ciechanowiec.adocent.cli;

import eu.ciechanowiec.adocent.host.SafePath;

/**
 * Run the effective registry over one document.
 *
 * @param document the document to check
 */
public record LintRequest(SafePath document) implements CommandRequest {

    @Override
    public String description() {
        return "%s %s".formatted(CommandGrammar.LINT, this.document().value());
    }
}

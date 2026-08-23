package eu.ciechanowiec.adocent.cli;

/**
 * Write the JAR version and the matching runtime image reference.
 */
public record VersionRequest() implements CommandRequest {

    @Override
    public String description() {
        return CommandGrammar.VERSION;
    }
}

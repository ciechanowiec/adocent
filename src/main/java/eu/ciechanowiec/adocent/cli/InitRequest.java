package eu.ciechanowiec.adocent.cli;

/**
 * Synchronize the project files of the repository with the states adocent defines.
 */
public record InitRequest() implements CommandRequest {

    @Override
    public String description() {
        return CommandGrammar.INIT;
    }
}

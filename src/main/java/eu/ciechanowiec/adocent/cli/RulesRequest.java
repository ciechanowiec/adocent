package eu.ciechanowiec.adocent.cli;

/**
 * Write the complete effective registry.
 */
public record RulesRequest() implements CommandRequest {

    @Override
    public String description() {
        return CommandGrammar.RULES;
    }
}

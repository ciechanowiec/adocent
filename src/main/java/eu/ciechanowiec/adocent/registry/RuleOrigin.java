package eu.ciechanowiec.adocent.registry;

/**
 * Where a rule of the effective registry came from.
 *
 * <p>The eleven built-in groups are closed, so no project repository adds a rule to them. The other
 * two origins are open: LanguageTool contributes the rules of the version the JAR pins, and the
 * project repository contributes the custom rules adocent compiles from it.
 */
public enum RuleOrigin {

    /**
     * One of the eleven closed groups the specification fixes.
     */
    BUILT_IN("builtIn"),

    /**
     * A rule of the LanguageTool version the JAR pins.
     */
    LANGUAGE_TOOL("languageTool"),

    /**
     * A custom rule compiled from the project repository.
     */
    PROJECT("project");

    private final String label;

    RuleOrigin(String label) {
        this.label = label;
    }

    /**
     * Gives the label the command output uses.
     *
     * @return the label of the origin
     */
    public String label() {
        return this.label;
    }
}

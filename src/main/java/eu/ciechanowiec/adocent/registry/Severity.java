package eu.ciechanowiec.adocent.registry;

/**
 * How much a finding of a rule weighs.
 *
 * <p>A rule fixes its own severity and no configuration changes it, because the severity states what
 * kind of claim the rule can make rather than how much a project cares about it.
 */
public enum Severity {

    /**
     * A mechanically established defect. One such finding makes a lint run return the finding exit
     * code.
     */
    ERROR("error"),

    /**
     * A condition worth reporting that no machine can establish as a defect. Such a finding appears
     * in the output without changing a completed exit code.
     */
    WARNING("warning");

    private final String label;

    Severity(String label) {
        this.label = label;
    }

    /**
     * Gives the label the command output uses.
     *
     * @return the label of the severity
     */
    public String label() {
        return this.label;
    }
}

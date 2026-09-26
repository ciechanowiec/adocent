package eu.ciechanowiec.adocent.facts;

/**
 * A language a document can be written in.
 *
 * <p>adocent supports exactly these two. A document is Polish when its input filename ends in
 * {@code .pl.adoc} and carries the configured default language otherwise.
 */
public enum Language {

    /**
     * English, which LanguageTool checks as {@code en-US}.
     */
    ENGLISH("en"),

    /**
     * Polish, which LanguageTool checks as {@code pl-PL}.
     */
    POLISH("pl");

    private final String label;

    Language(String label) {
        this.label = label;
    }

    /**
     * Gives the two-letter label the configuration file and the command output use.
     *
     * @return the label of the language
     */
    public String label() {
        return this.label;
    }
}

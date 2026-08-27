package eu.ciechanowiec.adocent.convert;

import eu.ciechanowiec.adocent.host.FailedRunException;
import java.util.Arrays;

/**
 * A format the conversion command can produce.
 *
 * <p>The three values are the whole set the repeatable conversion option accepts. Naming one of them
 * twice changes nothing, because the request holds the formats as a set.
 */
public enum OutputFormat {

    /**
     * A single HTML file.
     */
    HTML("html"),

    /**
     * A PDF document.
     */
    PDF("pdf"),

    /**
     * An Office Open XML word-processing document.
     */
    DOCX("docx");

    private final String label;

    OutputFormat(String label) {
        this.label = label;
    }

    /**
     * Finds the format written on the command line.
     *
     * @param label the value given to the conversion option
     * @return the format carrying that label
     * @throws FailedRunException when no format carries the label
     */
    public static OutputFormat named(String label) {
        return Arrays.stream(values())
            .filter(format -> format.label().equals(label))
            .findFirst()
            .orElseThrow(
                () -> new FailedRunException(
                    "The output format %s is not one of html, pdf, docx".formatted(label)
                )
            );
    }

    /**
     * Gives the value that names this format on the command line.
     *
     * @return the command-line label of the format
     */
    public String label() {
        return this.label;
    }
}

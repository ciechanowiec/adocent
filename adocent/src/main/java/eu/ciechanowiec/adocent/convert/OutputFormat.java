package eu.ciechanowiec.adocent.convert;

import eu.ciechanowiec.adocent.host.FailedRunException;
import java.nio.file.Path;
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

    private static final String SOURCE_SUFFIX = ".adoc";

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

    /**
     * Names the file this format writes for a document.
     *
     * <p>The name replaces only the final {@code .adoc} suffix of the input filename, which the
     * input-path contract guarantees is there, so a document written as {@code README.pl.adoc} keeps
     * the language marker its name carries.
     *
     * @param document the path of the document being converted
     * @return the filename this format writes beside that document
     */
    public String filename(Path document) {
        return this.filename(document, "");
    }

    /**
     * Names the file this format writes for a document under a conversion profile.
     *
     * <p>The suffix of the profile follows the name the format writes without a profile, so a
     * document written as {@code README.pl.adoc} under the {@code external} profile writes
     * {@code README.pl-external.pdf}.
     *
     * @param document the path of the document being converted
     * @param suffix   what the name carries after the name of the document, empty without a profile
     * @return the filename this format writes beside that document
     */
    public String filename(Path document, String suffix) {
        String name = document.getFileName().toString();
        return "%s%s.%s".formatted(
            name.substring(0, name.length() - SOURCE_SUFFIX.length()), suffix, this.label()
        );
    }
}

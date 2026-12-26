package eu.ciechanowiec.adocent.convert.docx.writer.look;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * The formatting a run is written with: one character style at most and any number of properties.
 *
 * <p>The innermost character style is the one written, so code inside a link is set as code. The
 * properties of every level are written together, ordered by the names of their elements, and the
 * properties of an inner level come before those of an outer level of the same name.
 *
 * @param style      the character style, or nothing when the run is set in none
 * @param properties the properties, innermost first
 */
public record RunLook(Optional<String> style, List<RunProperty> properties) {

    /**
     * Copies the properties so that the look holds what it was given and nothing reaches them after.
     */
    public RunLook {
        properties = List.copyOf(properties);
    }

    /**
     * Gives the look of text standing inside no formatting.
     *
     * @return the look of plain text
     */
    public static RunLook plain() {
        return new RunLook(Optional.empty(), List.of());
    }

    /**
     * Adds the properties of a formatting the text stands inside.
     *
     * @param inner the inner formatting
     * @return the look of the text inside it
     */
    public RunLook with(Formatting inner) {
        List<RunProperty> nested = new ArrayList<>(inner.properties());
        nested.addAll(this.properties());
        return new RunLook(this.style(), nested);
    }

    /**
     * Sets the text in a character style, in the place of any style around it.
     *
     * @param inner the character style of the text
     * @return the look of the text in that style
     */
    public RunLook styled(String inner) {
        return new RunLook(Optional.of(inner), this.properties());
    }

    /**
     * Writes the run properties.
     *
     * @return the properties of a run, or nothing at all when it has none
     */
    public String markup() {
        String styleMarkup = this.style().map("<w:rStyle w:val=\"%s\" />"::formatted).orElse("");
        String propertyMarkup = this.properties().stream().sorted(Comparator.comparing(RunProperty::name))
            .map(RunProperty::markup).collect(Collectors.joining());
        String written = styleMarkup + propertyMarkup;
        return written.isEmpty() ? "" : "<w:rPr>" + written + "</w:rPr>";
    }
}

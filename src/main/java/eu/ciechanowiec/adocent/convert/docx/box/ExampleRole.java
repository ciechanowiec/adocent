package eu.ciechanowiec.adocent.convert.docx.box;

import java.util.Arrays;
import java.util.Optional;
import java.util.stream.Stream;

/**
 * The example roles shared with the HTML stylesheet and PDF extension.
 *
 * @param name       the source role
 * @param background the pale fill
 * @param border     the enclosing line
 */
public record ExampleRole(String name, String background, String border) {

    private static final ExampleRole BAD = new ExampleRole("bad-example", "FDECEA", "D9534F");

    private static final ExampleRole GOOD = new ExampleRole("good-example", "E6F4EA", "28A745");

    /**
     * Selects the first recognized role, as the PDF extension does.
     *
     * @param roles the whitespace-separated source roles
     * @return the recognized appearance, if any
     */
    public static Optional<ExampleRole> in(String roles) {
        return Arrays.stream(roles.split("\\s+"))
            .flatMap(role -> Stream.of(BAD, GOOD).filter(value -> value.name().equals(role)))
            .findFirst();
    }

    /**
     * Draws an example of this role as a filled box enclosed on every edge.
     *
     * @return the look of the box
     */
    public BoxLook look() {
        return new BoxLook(Optional.of(this.background()), this.border(), false, false);
    }
}

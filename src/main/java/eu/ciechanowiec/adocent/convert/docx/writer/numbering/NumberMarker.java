package eu.ciechanowiec.adocent.convert.docx.writer.numbering;

import java.util.Optional;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

/**
 * The marker of a list whose items are numbered.
 *
 * <p>The numbering definition of a numbered list is named after the kind of numbers it counts in and
 * the number it starts from, as Pandoc named it, and every level of it counts in that kind, from that
 * number, with a period after the number. The numbering of each list starts every level over from that number
 * again, so that no list goes on counting where another one stopped.
 *
 * @param numeration the kind of numbers the list counts in
 * @param start      the number the list starts from
 */
public record NumberMarker(Numeration numeration, int start) implements ListMarker {

    private static final Pattern NUMBER = Pattern.compile("-?[0-9]{1,9}");

    private static final int FIRST = 1;

    private static final String PERIOD = "0";

    /**
     * Reads the marker of a numbered list from what its source names.
     *
     * <p>A list counts from one unless its source names a whole number to start from.
     *
     * @param numeration the numeration the source names, or nothing when it names none
     * @param start      the number the source starts from, or nothing when it names none
     * @return the marker
     */
    public static NumberMarker of(Optional<String> numeration, Optional<String> start) {
        int first = start.map(String::strip).filter(value -> NUMBER.matcher(value).matches())
            .map(Integer::parseInt).orElse(FIRST);
        return new NumberMarker(Numeration.of(numeration), first);
    }

    @Override
    public String identity() {
        return "99%s%s%s".formatted(this.numeration().digit(), PERIOD, this.start());
    }

    @Override
    public String definition(String name) {
        return NumberingDefinition.markup(
            name, level -> new MarkerLevel(
                level, Optional.of(this.start()), this.numeration().format(), "%" + (level + 1) + ".", Optional.empty()
            )
        );
    }

    @Override
    public String instance(int number, String name) {
        String overrides = IntStream.range(0, MarkerLevel.LEVELS).mapToObj(
            level -> "<w:lvlOverride w:ilvl=\"%d\"><w:startOverride w:val=\"%d\" /></w:lvlOverride>"
                .formatted(level, this.start())
        ).collect(Collectors.joining());
        return "<w:num w:numId=\"%d\"><w:abstractNumId w:val=\"%s\" />%s</w:num>".formatted(number, name, overrides);
    }
}

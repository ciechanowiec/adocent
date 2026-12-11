package eu.ciechanowiec.adocent.document.expansion;

import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * The {@code leveloffset} attribute in force at one place of a document, read as Asciidoctor reads it.
 *
 * <p>The attribute shifts the level of every section title after it, so a title written with one
 * equals sign under an offset of one is a section of the first level rather than the document title.
 * An entry holding a value with a sign moves the offset by that much from where it stood, an entry
 * holding a bare number sets it, and an entry unsetting the attribute takes it away. An include
 * directive asking for an offset is expanded the way Asciidoctor expands it: an entry setting the
 * offset it asks for stands before the included lines, and an entry restoring the offset in force
 * before the directive stands after them, each kept apart from the included lines by a blank line.
 *
 * @param value the offset in force, or an empty result where the attribute is not set
 */
public record LevelOffset(Optional<Integer> value) {

    /**
     * Where no entry has set the attribute.
     */
    public static final LevelOffset NONE = new LevelOffset(Optional.empty());

    private static final Pattern ENTRY = Pattern.compile("^:leveloffset:(?:[ \\t]+(.*))?$");

    private static final Pattern UNSET = Pattern.compile("^:(?:leveloffset!|!leveloffset):[ \\t]*$");

    /*
     * The number a value opens with, which is all of it Asciidoctor reads: a value opening with no
     * digit counts as nothing. The digits are bounded so that a number too long to hold reads as
     * nothing rather than stopping the run.
     */
    private static final Pattern NUMBER = Pattern.compile("^\\d{1,9}");

    private static final String RAISED = "+";

    private static final String LOWERED = "-";

    private static final String NAMED = ":leveloffset: ";

    /**
     * Gives the offset in force once one line has been read.
     *
     * @param line the text of the line
     * @return the offset in force after it, which is this one unless the line is an entry for the
     *         attribute
     */
    public LevelOffset after(String line) {
        Matcher entry = ENTRY.matcher(line);
        if (entry.matches()) {
            return this.set(Optional.ofNullable(entry.group(1)).orElse("").strip());
        }
        return UNSET.matcher(line).matches() ? NONE : this;
    }

    /**
     * Gives how many levels the offset moves a section title down.
     *
     * @return the offset, which is nothing where the attribute is not set
     */
    public int levels() {
        return this.value().orElse(0);
    }

    /**
     * Gives the entry that sets the offset an include directive asks for before the lines it takes.
     *
     * @param selection the attributes of the directive
     * @return the entry, which a value with a sign makes relative to the offset in force, or an empty
     *         result when the directive asks for no offset
     */
    static Optional<String> opening(IncludeSelection selection) {
        return asked(selection).map(value -> NAMED + value);
    }

    /**
     * Gives the entry that restores, after the lines an include directive takes, the offset in force
     * before the directive.
     *
     * @param selection the attributes of the directive
     * @param before    the texts of the lines that stand before the directive, in the order they are read
     * @return the entry setting that offset, or unsetting the attribute where it was not set, or an
     *         empty result when the directive asks for no offset
     */
    static Optional<String> closing(IncludeSelection selection, Stream<String> before) {
        return asked(selection).map(
            _ -> before.reduce(NONE, LevelOffset::after, (_, last) -> last).restoring()
        );
    }

    private static Optional<String> asked(IncludeSelection selection) {
        return Optional.ofNullable(selection.attributes().get(IncludeSelection.LEVEL_OFFSET));
    }

    private String restoring() {
        return this.value().map(levels -> NAMED + levels).orElse(":leveloffset!:");
    }

    /*
     * A value with a sign moves the offset from where it stood, and a bare value sets it.
     */
    private LevelOffset set(String written) {
        boolean relative = written.startsWith(RAISED) || written.startsWith(LOWERED);
        int moved = number(relative ? written.substring(1) : written);
        int signed = written.startsWith(LOWERED) ? -moved : moved;
        return new LevelOffset(Optional.of(relative ? this.levels() + signed : signed));
    }

    private static int number(String written) {
        Matcher found = NUMBER.matcher(written.strip());
        return found.find() ? Integer.parseInt(found.group()) : 0;
    }
}

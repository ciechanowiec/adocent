package eu.ciechanowiec.adocent.document.expansion;

import java.util.List;

/**
 * What an include directive takes from the file it names, and what the file answered wrongly.
 *
 * <p>The two are read in one pass because Asciidoctor reads them in one pass: the lines a tag
 * selection takes and the complaints it raises about the tags it asked for come from the same walk
 * through the file, so reading them apart could let one of them follow rules the other does not.
 *
 * @param numbers    the one-based numbers of the taken lines, in ascending order
 * @param complaints what the file answered wrongly to the tags the directive named, each worded to
 *                   follow the name of the included file, in the order Asciidoctor raises them
 */
record TagReading(List<Integer> numbers, List<String> complaints) {

    /**
     * Copies both lists so that the reading answers from what it was given.
     */
    TagReading {
        numbers = List.copyOf(numbers);
        complaints = List.copyOf(complaints);
    }

    @Override
    public List<Integer> numbers() {
        return List.copyOf(this.numbers);
    }

    @Override
    public List<String> complaints() {
        return List.copyOf(this.complaints);
    }
}

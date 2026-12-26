package eu.ciechanowiec.adocent.convert.docx.writer.numbering;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.SequencedMap;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

/**
 * The lists of one document, each numbered once it is written.
 *
 * <p>A list is numbered in the order it is written, the notes among the body, from one above the
 * list without a visible marker. The numbering definitions follow the order in which a list of each
 * marker is first written, and each is written once, however many lists share it.
 *
 * <p>A definition is identified by the name Pandoc gave it wherever that name is a valid identifier,
 * a whole number short enough to make the short identifier of the definition eight hexadecimal
 * digits, which is every name of a bulleted list and of a numbered list starting from zero up to 999.
 * A definition whose name is not, that of a list starting from a negative number or from a thousand
 * or more among them, is identified by 98 followed by its place among such definitions, counting from
 * one in the order they are first written. No name Pandoc gives and no definition a correction of the
 * document adds starts with 98, so no two definitions share an identifier.
 */
public final class ListNumbers {

    private static final Pattern VALID = Pattern.compile("[0-9]{1,7}");

    private final List<ListMarker> markers;

    /**
     * Starts the lists of a document, which holds none yet.
     */
    public ListNumbers() {
        this.markers = new ArrayList<>();
    }

    /**
     * Numbers one more list.
     *
     * @param marker the marker of the list
     * @return the number of the list
     */
    public int added(ListMarker marker) {
        this.markers.add(marker);
        return NumberingPart.UNMARKED + this.markers.size();
    }

    /**
     * Writes the numbering definitions the lists are marked by.
     *
     * @return their markup, each definition once
     */
    String definitions() {
        SequencedMap<String, ListMarker> distinct = new LinkedHashMap<>();
        this.markers.forEach(marker -> distinct.putIfAbsent(marker.identity(), marker));
        return distinct.sequencedValues().stream().map(marker -> marker.definition(this.name(marker)))
            .collect(Collectors.joining());
    }

    /**
     * Writes the numbering of every list, in the order of their numbers.
     *
     * @return their markup
     */
    String instances() {
        return IntStream.range(0, this.markers.size())
            .mapToObj(index -> this.instance(index, this.markers.get(index))).collect(Collectors.joining());
    }

    private String instance(int index, ListMarker marker) {
        return marker.instance(NumberingPart.UNMARKED + index + 1, this.name(marker));
    }

    private String name(ListMarker marker) {
        String identity = marker.identity();
        if (VALID.matcher(identity).matches()) {
            return identity;
        }
        List<String> invalid = this.markers.stream().map(ListMarker::identity)
            .filter(name -> !VALID.matcher(name).matches()).distinct().toList();
        return "98%s".formatted(invalid.indexOf(identity) + 1);
    }
}

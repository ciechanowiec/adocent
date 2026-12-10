package eu.ciechanowiec.adocent.convert.docx;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.SequencedMap;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

/**
 * The lists of one document, each numbered once it is written.
 *
 * <p>A list is numbered in the order it is written, the notes among the body, from one above the
 * list without a visible marker. The numbering definitions follow the order in which a list of each
 * marker is first written, and each is written once, however many lists share it.
 */
final class ListNumbers {

    private final List<ListMarker> markers;

    /**
     * Starts the lists of a document, which holds none yet.
     */
    ListNumbers() {
        this.markers = new ArrayList<>();
    }

    /**
     * Numbers one more list.
     *
     * @param marker the marker of the list
     * @return the number of the list
     */
    int added(ListMarker marker) {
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
        return distinct.sequencedValues().stream().map(ListMarker::definition).collect(Collectors.joining());
    }

    /**
     * Writes the numbering of every list, in the order of their numbers.
     *
     * @return their markup
     */
    String instances() {
        return IntStream.range(0, this.markers.size())
            .mapToObj(index -> this.markers.get(index).instance(NumberingPart.UNMARKED + index + 1))
            .collect(Collectors.joining());
    }
}

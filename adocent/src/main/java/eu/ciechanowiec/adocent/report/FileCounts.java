package eu.ciechanowiec.adocent.report;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;

/**
 * How many project files a run created, updated, and left as they were.
 *
 * @param created   the files the run wrote where nothing stood
 * @param updated   the files the run replaced or added to
 * @param removed   the excluded guideline files the run deleted
 * @param unchanged the files the run left as they were
 */
public record FileCounts(long created, long updated, long removed, long unchanged) {

    private static final String SEPARATOR = ", ";

    /*
     * A kind of change the run did not make is left out rather than written with a zero, and the
     * first count names what is counted, so the line reads as a sentence: 11 files created.
     */
    String written() {
        List<Map.Entry<String, Long>> made = Stream.of(
            Map.entry(SynchronizationReport.CREATED, this.created()),
            Map.entry(SynchronizationReport.UPDATED, this.updated()),
            Map.entry(SynchronizationReport.REMOVED, this.removed()),
            Map.entry("unchanged", this.unchanged())
        ).filter(count -> count.getValue() > 0)
            .toList();
        return IntStream.range(0, made.size())
            .mapToObj(index -> phrase(made.get(index), index == 0))
            .collect(Collectors.joining(SEPARATOR));
    }

    private static String phrase(Map.Entry<String, Long> count, boolean first) {
        String noun = count.getValue() == 1 ? " file" : " files";
        return count.getValue() + (first ? noun : "") + " " + count.getKey();
    }
}

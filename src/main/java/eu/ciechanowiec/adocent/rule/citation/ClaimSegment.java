package eu.ciechanowiec.adocent.rule.citation;

import java.util.List;
import java.util.stream.IntStream;
import java.util.stream.Stream;

/**
 * One claim and every consecutive footnote macro attached to it.
 *
 * <p>The first marker carries the author wording before it. A marker written immediately after
 * another carries a blank claim of its own, so it belongs to the same segment until author wording
 * or another source line begins. The lead marker remains the place where a finding on the segment
 * is reported.
 *
 * @param lead      the first footnote marker attached to the claim
 * @param footnotes every consecutive footnote marker attached to the same claim
 */
record ClaimSegment(CitedFootnote lead, List<CitedFootnote> footnotes) {

    ClaimSegment {
        footnotes = List.copyOf(footnotes);
    }

    @Override
    public List<CitedFootnote> footnotes() {
        return List.copyOf(this.footnotes);
    }

    /**
     * Gives every claim segment that carries at least one footnote marker.
     *
     * @param footnotes the document's footnotes in source order
     * @return the segments in the order their claims are written
     */
    static List<ClaimSegment> in(List<CitedFootnote> footnotes) {
        return IntStream.range(0, footnotes.size())
            .filter(index -> !footnotes.get(index).claim().isBlank())
            .mapToObj(index -> segment(footnotes, index))
            .toList();
    }

    String claim() {
        return this.lead().claim();
    }

    int claimStart() {
        return this.lead().claimStart();
    }

    private static ClaimSegment segment(List<CitedFootnote> footnotes, int index) {
        CitedFootnote lead = footnotes.get(index);
        Stream<CitedFootnote> following = footnotes.stream()
            .skip(index + 1L)
            .takeWhile(footnote -> attached(lead, footnote));
        return new ClaimSegment(lead, Stream.concat(Stream.of(lead), following).toList());
    }

    private static boolean attached(CitedFootnote lead, CitedFootnote following) {
        return following.source().equals(lead.source())
            && lead.source().raw().substring(lead.start(), following.start()).indexOf('\n') < 0
            && following.claim().isBlank();
    }
}

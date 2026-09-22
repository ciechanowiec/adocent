package eu.ciechanowiec.adocent.rule.citation;

import java.util.List;
import java.util.stream.IntStream;
import java.util.stream.Stream;

/**
 * One claim and every consecutive footnote macro attached to it.
 *
 * <p>The first marker carries the author wording before it. A marker written immediately after
 * another carries a blank claim of its own, so it belongs to the same segment until author wording
 * or a paragraph boundary begins. The lead marker remains the place where a finding on the segment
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
        Stream<CitedFootnote> following = IntStream.range(index + 1, footnotes.size())
            .takeWhile(position -> attached(footnotes.get(position - 1), footnotes.get(position)))
            .mapToObj(footnotes::get);
        return new ClaimSegment(lead, Stream.concat(Stream.of(lead), following).toList());
    }

    private static boolean attached(CitedFootnote lead, CitedFootnote following) {
        int end = lead.bodyStart() + lead.body().length() + 1;
        String gap = lead.source().raw().substring(end, following.start());
        return following.source().equals(lead.source()) && gap.isBlank()
            && gap.matches("(?s)(?!.*\\n\\h*\\n).*") && following.claim().isBlank();
    }
}

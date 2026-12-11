package eu.ciechanowiec.adocent.rule.structure.reading;

import java.util.List;
import java.util.stream.IntStream;

/**
 * The bodies of every section of one document, in the order the document writes them.
 *
 * <p>The document title opens a body of its own, the material written before the first section, so
 * the bodies are cut at every heading rather than at every section heading. A document that writes
 * no heading at all writes no body here either.
 *
 * @param headings the headings of the document, in the order the document writes them
 * @param lines    the lines of the document, in the order the document writes them
 */
record SectionBodies(List<Heading> headings, List<StructureLine> lines) {

    SectionBodies {
        headings = List.copyOf(headings);
        lines = List.copyOf(lines);
    }

    @Override
    public List<Heading> headings() {
        return List.copyOf(this.headings);
    }

    @Override
    public List<StructureLine> lines() {
        return List.copyOf(this.lines);
    }

    /**
     * Gives the body of every heading of the document.
     *
     * @return the bodies, in the order the document writes their headings
     */
    List<SectionBody> all() {
        List<Heading> opened = this.headings();
        return IntStream.range(0, opened.size())
            .mapToObj(at -> new SectionBody(opened.get(at), this.body(opened, at)))
            .toList();
    }

    private List<StructureLine> body(List<Heading> opened, int at) {
        List<StructureLine> written = this.lines();
        int next = at + 1;
        int ends = next < opened.size() ? opened.get(next).index() : written.size();
        return written.subList(opened.get(at).index() + 1, ends);
    }
}

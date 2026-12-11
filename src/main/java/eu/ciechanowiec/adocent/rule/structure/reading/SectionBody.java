package eu.ciechanowiec.adocent.rule.structure.reading;

import java.util.List;

/**
 * One heading together with the lines standing under it.
 *
 * <p>The body of a section runs from its heading to the next heading of any level, so the body of a
 * section that holds subsections is only the material written before the first of them. That is the
 * reading a rule about the length of a body needs, because the material under a subsection is the
 * body of the subsection rather than of its parent.
 *
 * @param heading the heading that opens the body
 * @param lines   the lines standing between that heading and the next one
 */
public record SectionBody(Heading heading, List<StructureLine> lines) {

    public SectionBody {
        lines = List.copyOf(lines);
    }

    @Override
    public List<StructureLine> lines() {
        return List.copyOf(this.lines);
    }

    /**
     * Gives the lines of the body the document writes prose on.
     *
     * @return the lines carrying running text a reader reads
     */
    public List<StructureLine> prose() {
        return this.lines().stream().filter(line -> new ProseLine(line).prose()).toList();
    }
}

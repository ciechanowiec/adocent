package eu.ciechanowiec.adocent.rule.structure;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.stream.IntStream;

/**
 * The paragraphs one section body is written as.
 *
 * <p>A paragraph is a run of prose lines standing on its own: the run ends where the prose ends, and
 * it begins where no prose stood before it. A run attached to the paragraph above it with a list
 * continuation is not a paragraph of the body but a continuation of that paragraph, and the material
 * inside a delimited block belongs to the block rather than to the body, so neither is counted here.
 *
 * @param body the section body to read the paragraphs of
 */
record SectionParagraphs(SectionBody body) {

    private static final String CONTINUATION = "+";

    /**
     * Gives every paragraph of the body.
     *
     * @return the paragraphs, each as the lines it is written on, in the order they are written
     */
    List<List<StructureLine>> all() {
        List<StructureLine> lines = this.body().lines();
        Collection<List<StructureLine>> runs = new ArrayList<>();
        int at = 0;
        while (at < lines.size()) {
            int ends = ended(lines, at);
            if (ends > at && !attached(lines, at)) {
                runs.add(lines.subList(at, ends));
            }
            at = Math.max(ends, at + 1);
        }
        return List.copyOf(runs);
    }

    private static int ended(List<StructureLine> lines, int at) {
        int ends = at;
        while (ends < lines.size() && written(lines.get(ends))) {
            ends += 1;
        }
        return ends;
    }

    private static boolean written(StructureLine line) {
        return line.topLevel() && new ProseLine(line).prose();
    }

    private static boolean attached(List<StructureLine> lines, int at) {
        return IntStream.iterate(at - 1, index -> index >= 0, index -> index - 1)
            .mapToObj(lines::get)
            .filter(line -> !line.silent())
            .findFirst()
            .filter(line -> CONTINUATION.equals(line.token()))
            .isPresent();
    }
}

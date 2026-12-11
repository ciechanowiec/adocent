package eu.ciechanowiec.adocent.document.expansion;

import eu.ciechanowiec.adocent.facts.DocumentSource;
import eu.ciechanowiec.adocent.facts.SourceLine;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

/**
 * The lines one expansion emits, beside the include directive lines it replaced on the way.
 *
 * <p>A directive is replaced by what it takes, so the emitted lines never hold the line it was written
 * on. Both kinds are gathered here, in the order the expansion meets them, so that what the expansion
 * writes is one thing to hand on and the expansion keeps only the state of its walk.
 */
public final class ExpandedLines {

    private final List<SourceLine> emitted;

    private final List<SourceLine> replaced;

    ExpandedLines() {
        this.emitted = new ArrayList<>();
        this.replaced = new ArrayList<>();
    }

    /**
     * Emits one line into the expanded sources.
     *
     * @param line the line, naming the file and the line number it was written at
     */
    void emitted(SourceLine line) {
        this.emitted.add(line);
    }

    /**
     * Records one include directive line, which the lines it takes stand in for.
     *
     * @param directive the directive line, naming the file and the line number it was written at
     */
    void replaced(SourceLine directive) {
        this.replaced.add(directive);
    }

    /**
     * Gives the text of every line emitted so far.
     *
     * @return the texts, in the order the lines were emitted
     */
    Stream<String> texts() {
        return this.emitted.stream().map(SourceLine::text);
    }

    /**
     * Gives the expanded sources the emitted lines make up.
     *
     * @return the sources, line for line as they were emitted
     */
    public DocumentSource source() {
        return new DocumentSource(this.emitted);
    }

    /**
     * Gives every directive line recorded, once for every occurrence of the file that writes it.
     *
     * @return the directive lines, in the order the expansion met them
     */
    public List<SourceLine> directives() {
        return List.copyOf(this.replaced);
    }
}

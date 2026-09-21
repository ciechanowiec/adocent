package eu.ciechanowiec.adocent.rule.markup;

import eu.ciechanowiec.adocent.api.DocumentSource;
import eu.ciechanowiec.adocent.document.SourceContexts;
import java.util.List;

/**
 * Adapts shared source contexts to the lines read by markup rules.
 *
 * @param source the expanded source whose contexts are shared with bibliography reading
 */
record MarkupSource(DocumentSource source) {

    /**
     * Gives each source occurrence with the existing block and table classification.
     *
     * @return the markup lines in expanded order
     */
    List<MarkupLine> lines() {
        return new SourceContexts(this.source()).lines().stream()
            .map(context -> new MarkupLine(context.written(), context.block(), context.inTable(), context.nested()))
            .toList();
    }
}

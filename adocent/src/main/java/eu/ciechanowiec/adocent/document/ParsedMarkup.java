package eu.ciechanowiec.adocent.document;

import eu.ciechanowiec.adocent.facts.RenderDiagnostic;
import java.util.List;
import java.util.Map;
import org.asciidoctor.ast.StructuralNode;

/**
 * What one parse of the expanded sources produced.
 *
 * <p>The tree and the attribute table are the two things the model is built from, and the
 * diagnostics are what the parse complained about while producing them. The tree is held as a
 * structural node rather than as a parsed document, which keeps the parser's own document type from
 * traveling any further than the parse itself.
 *
 * @param root        the root of the parsed tree
 * @param attributes  the document attributes as the parse resolved them
 * @param diagnostics what the parse complained about, in the order it complained
 */
record ParsedMarkup(StructuralNode root, Map<String, String> attributes, List<RenderDiagnostic> diagnostics) {

    ParsedMarkup {
        attributes = Map.copyOf(attributes);
        diagnostics = List.copyOf(diagnostics);
    }

    @Override
    public Map<String, String> attributes() {
        return Map.copyOf(this.attributes);
    }

    @Override
    public List<RenderDiagnostic> diagnostics() {
        return List.copyOf(this.diagnostics);
    }
}

package eu.ciechanowiec.adocent.worker;

import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.preview.UpdateRequest;

/**
 * A state of the files that rendered, put up for linting with the parse it rendered from.
 *
 * <p>The lint reads the document the rendering parsed rather than parsing it again, which is sound only
 * while the files still stand in the state the request names. The lint asks that before it reads
 * anything, so a parse of a state the files have left is never linted.
 *
 * @param request the request whose state rendered
 * @param parsed  the document the rendering parsed from that state
 */
record RenderedState(UpdateRequest request, ParsedDocument parsed) {
}

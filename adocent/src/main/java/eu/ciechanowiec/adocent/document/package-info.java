/**
 * The document a run reads, as the model every rule is checked against.
 *
 * <p>The sources are expanded, parsed once, and read into one immutable model that keeps the AsciiDoc
 * source location of everything it holds. A rule therefore asks the model what a document says and where
 * it says it, and never parses the document a second time of its own.
 *
 * <p>This package holds the parse itself and the assembly of the model from it. Its subpackages hold the
 * areas the model is read through, and none of them depends on this package.
 */
@NullMarked
package eu.ciechanowiec.adocent.document;

import org.jspecify.annotations.NullMarked;

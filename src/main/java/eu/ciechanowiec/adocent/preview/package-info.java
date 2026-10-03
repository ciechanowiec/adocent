/**
 * The exchange between a preview kept current on the host and the copy of adocent inside the
 * runtime image that renders and lints for it.
 *
 * <p>The two sides speak one JSON object per line: the host asks for an update of the document as the
 * watched files stood when it read them, and the image answers with the rendering, with the reason it
 * has none, and later with the findings of the same state. Nothing here renders or lints, so the host
 * reads and writes the exchange without the libraries the runtime image supplies.
 */
@NullMarked
package eu.ciechanowiec.adocent.preview;

import org.jspecify.annotations.NullMarked;

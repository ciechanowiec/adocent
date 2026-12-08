/**
 * The exchange between the host side of a preview kept current and the worker that renders and lints
 * for it.
 *
 * <p>The two sides speak one JSON object per line: the host asks for an update of the document as the
 * watched files stood when it read them, and the worker answers with the rendering, with the reason it
 * has none, and later with the findings of the same state. Nothing here renders or lints, so the
 * exchange states what crosses between the two sides and nothing about how either side does its work.
 */
@NullMarked
package eu.ciechanowiec.adocent.preview;

import org.jspecify.annotations.NullMarked;

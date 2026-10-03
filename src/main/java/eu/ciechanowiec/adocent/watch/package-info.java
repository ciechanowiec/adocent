/**
 * The host side of a preview kept current.
 *
 * <p>The host reads the watched files, decides when an update is due, hands each update to the copy
 * of adocent inside the runtime image, and serves the preview a browser shows. The preview is served
 * from memory on the loopback interface alone, and nothing here writes into the project repository.
 */
@NullMarked
package eu.ciechanowiec.adocent.watch;

import org.jspecify.annotations.NullMarked;

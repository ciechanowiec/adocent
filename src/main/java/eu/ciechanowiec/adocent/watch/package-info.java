/**
 * The host side of a preview kept current.
 *
 * <p>The host reads the watched files, decides when an update is due, hands each update to the worker
 * that renders and lints in the same process, and serves the preview a browser shows. The preview is served
 * from memory on the loopback interface alone, and nothing here writes into the project repository.
 */
@NullMarked
package eu.ciechanowiec.adocent.watch;

import org.jspecify.annotations.NullMarked;

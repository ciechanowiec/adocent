/**
 * What the process remembers of the documents it has read, bounded so that a long-running process
 * keeps no more than its recent work.
 *
 * <p>A lint run reads one document, but the preview worker lints every state the author saves for as
 * long as the preview stays open. A memory that only grows would hold every one of those states.
 */
@NullMarked
package eu.ciechanowiec.adocent.memory;

import org.jspecify.annotations.NullMarked;

/**
 * What version control says about a document and the archived sources it cites.
 *
 * <p>The raw bytes of each archived file are compared with the blob of the assessed commit, so that a
 * source counts as pinned only when that commit stores exactly its bytes.
 */
@NullMarked
package eu.ciechanowiec.adocent.rule.source.git;

import org.jspecify.annotations.NullMarked;

/**
 * The initialization command and the layout of project files it writes.
 *
 * <p>The layout names each file adocent puts in a project repository, what adocent may do with that file,
 * and the writing guidelines the repository requires. The command creates the repository and its first
 * commit where there are none and synchronizes the files of the layout. The preflight of every lint run
 * checks the same layout, so both read it from one place.
 */
@NullMarked
package eu.ciechanowiec.adocent.host.initialization;

import org.jspecify.annotations.NullMarked;

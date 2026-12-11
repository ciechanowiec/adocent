/**
 * How the initialization command writes project files and records what it changed.
 *
 * <p>Each write is staged so that a reader never sees a file half done. The original bytes of every file a
 * synchronization touches are retained until it completes, so a failure puts them back. The result names
 * each changed file and draws the files of the repository as a tree.
 */
@NullMarked
package eu.ciechanowiec.adocent.host.synchronization;

import org.jspecify.annotations.NullMarked;

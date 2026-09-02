/**
 * The configuration file of a project repository, and what it resolves to for one document.
 *
 * <p>The configuration file is the only place a project repository changes how adocent behaves.
 * Everything here therefore reads it strictly: it is validated whole before any of it is used, and a
 * file that cannot be applied unambiguously stops the run rather than being applied in part.
 */
@NullMarked
package eu.ciechanowiec.adocent.config;

import org.jspecify.annotations.NullMarked;

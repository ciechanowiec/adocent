/**
 * The ignore guarantee: the paths every adocent project has Git ignore, and the check that Git ignores
 * them in a project repository.
 *
 * <p>The check asks Git about a probe path for each pattern rather than comparing lines of a .gitignore
 * file, so it judges the effect Git reads. Initialization adds a missing pattern to the root .gitignore
 * file, and the lint preflight verifies the same guarantee.
 */
@NullMarked
package eu.ciechanowiec.adocent.host.guarded.ignore;

import org.jspecify.annotations.NullMarked;

/**
 * The environment in which adocent runs: the Git repository it works on, the path boundaries it refuses to
 * cross, and the calls of Git and other external tools it makes there.
 *
 * <p>The types here answer two questions that every command asks before it does anything else. The first
 * is which repository owns a path, and the second is whether adocent may read or write that path at all.
 * Neither question depends on the command that asks it. The subpackages build on these types, and these
 * types depend on none of them.
 */
@NullMarked
package eu.ciechanowiec.adocent.host;

import org.jspecify.annotations.NullMarked;

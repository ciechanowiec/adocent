/**
 * The environment in which adocent runs: the Git repository it works on and the path boundaries it
 * refuses to cross.
 *
 * <p>The types here answer two questions that every command asks before it does anything else. The
 * first is which repository owns a path, and the second is whether adocent may read or write that
 * path at all. Neither question depends on the command that asks it, and neither depends on whether
 * adocent runs on the operating system of the person invoking it or inside the runtime image.
 */
@NullMarked
package eu.ciechanowiec.adocent.host;

import org.jspecify.annotations.NullMarked;

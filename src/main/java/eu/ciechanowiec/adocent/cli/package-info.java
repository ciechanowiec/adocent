/**
 * The public command grammar of adocent and the exit-code contract every command answers to.
 *
 * <p>This package is the only one that knows the command-line parsing library. It maps an argument
 * vector onto a {@link eu.ciechanowiec.adocent.cli.CommandRequest}, a model that names what the
 * person asked for without naming how the request was written, and every other package works against
 * that model alone.
 */
@NullMarked
package eu.ciechanowiec.adocent.cli;

import org.jspecify.annotations.NullMarked;

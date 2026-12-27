/**
 * The Maven plugin that lints and exports AsciiDoc documents within a build and sets the project up for it.
 *
 * <p>The plugin holds no part of the application. It resolves the application of its own version, reads
 * the lock that application carries, and runs the command in a Java process of its own over exactly the
 * files the lock names.
 */
@NullMarked
package eu.ciechanowiec.adocent.maven;

import org.jspecify.annotations.NullMarked;

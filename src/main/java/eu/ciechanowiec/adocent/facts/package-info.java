/**
 * The facts a parse yields for the built-in rules alone, kept beside the public document.
 *
 * <p>This package is internal and is not a part of the custom rule API. A custom rule is compiled
 * against the API package only, so nothing here is reachable from it, and a fact a built-in rule
 * reads here can change shape without breaking any rule a project repository writes. A fact that
 * an author of a custom rule needs is promoted by designing a new public shape in the API package,
 * never by exposing one of these records.
 */
@NullMarked
package eu.ciechanowiec.adocent.facts;

import org.jspecify.annotations.NullMarked;

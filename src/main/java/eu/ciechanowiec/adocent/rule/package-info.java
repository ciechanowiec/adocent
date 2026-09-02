/**
 * The custom rules of a project repository, compiled and loaded on every run.
 *
 * <p>A custom rule is Java source the project wrote, so this package is where adocent turns text on
 * disk into code it can call: it lists the files, compiles them against the custom rule API alone,
 * loads them apart from adocent's own classes, and calls them the way foreign code is called. The
 * rules that come out are values the rest of adocent reads, and nothing outside this package needs
 * to know that they were compiled at all.
 */
@NullMarked
package eu.ciechanowiec.adocent.rule;

import org.jspecify.annotations.NullMarked;

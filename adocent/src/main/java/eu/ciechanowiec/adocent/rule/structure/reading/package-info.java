/**
 * One document as every structure rule reads it: the lines of its expanded sources beside its parsed
 * model, its headings, the body under each heading, and the words the length rules count.
 *
 * <p>None of what a structure rule judges is prose, so the rules read lines rather than blocks, which is
 * what lets a finding name the line the shape went wrong on. Reading those lines once, together with what
 * the renderer did with the markup written on them, keeps every structure rule reading one document the
 * same way.
 */
@NullMarked
package eu.ciechanowiec.adocent.rule.structure.reading;

import org.jspecify.annotations.NullMarked;

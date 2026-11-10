/**
 * The English rules: what a document written in English is held to beyond the language-neutral rules.
 *
 * <p>Every rule of the group is declared for English alone and stands down against a document written
 * in the other language. Some of them read the author-written wording of the document and object to
 * a word, and others read its headings and object to how a heading is written. A rule that sweeps
 * with a corpus has the JAR carry it as a resource rather than a literal of a class, which keeps the
 * wording a rule objects to in one list rather than inside the rule that reads it.
 */
@NullMarked
package eu.ciechanowiec.adocent.rule.english;

import org.jspecify.annotations.NullMarked;

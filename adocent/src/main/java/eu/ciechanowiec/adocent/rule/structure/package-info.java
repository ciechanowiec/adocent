/**
 * The built-in rules that read how a document is put together rather than what it says.
 *
 * <p>A structure rule is about shape: how deep the sections nest, how the lists and their continuations
 * are written, how long a heading and the body under it may run, and which fragments every document is
 * required to carry. The rules are grouped by the part of the document they judge, and this package hands
 * them out together: nothing outside the group names a rule class, and the numbers a rule measures against
 * are read from the effective configuration.
 *
 * <p>Every rule of the group is one class, and the catalog resource rather than the class says what the
 * rule is called, which languages it applies to and how severe it is.
 */
@NullMarked
package eu.ciechanowiec.adocent.rule.structure;

import org.jspecify.annotations.NullMarked;

/**
 * The built-in rules that read how a document is put together rather than what it says.
 *
 * <p>A structure rule is about shape: how deep the sections nest, how the lists and their
 * continuations are written, how long a heading and the body under it may run, and which fragments
 * every document is required to carry. None of that is prose, so these rules read the lines of the
 * document beside its parsed model, which is what lets a finding name the line the shape went wrong
 * on rather than the block it went wrong in.
 *
 * <p>Every rule of the group is one class, and the catalog resource rather than the class says what
 * the rule is called, which languages it applies to and how severe it is. Nothing outside this
 * package names any of the rule classes: the group hands out its checks together, and the numbers a rule
 * measures against are read from the effective configuration. The ends of list items are handed out
 * as well, with what the fragment-list rule makes of them, so that a rule about punctuation can leave
 * an item's end to it.
 */
@NullMarked
package eu.ciechanowiec.adocent.rule.structure;

import org.jspecify.annotations.NullMarked;

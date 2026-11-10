/**
 * The diagram rules: whether a drawing made of characters still lines up.
 *
 * <p>A diagram is drawn in a literal block, and a listing block carries code rather than a drawing,
 * so the group reads the former and leaves the latter alone. Nothing inside such a block is prose,
 * which is why these rules read the sources as they were written instead of the author-written
 * wording view every rule about words reads.
 *
 * <p>A literal block is an element of the model these rules read, so a diagram is the block a reader
 * meets rather than a run of neighboring literal lines. Two drawings that happen to stand next to
 * each other are therefore measured apart rather than against each other as one.
 *
 * <p>A column of a diagram is a column a reader sees, so every one of these rules counts columns in
 * code points rather than in the units a string is stored in. A drawing that uses a box-drawing
 * character would otherwise be measured as wider than it is drawn, and every alignment inside it
 * would be reported at a column it does not stand at.
 *
 * <p>The group also reads the draw.io source a referenced image embeds, in a subpackage of its own.
 */
@NullMarked
package eu.ciechanowiec.adocent.rule.diagram;

import org.jspecify.annotations.NullMarked;

/**
 * The diagram rules: whether a drawing made of characters still lines up.
 *
 * <p>A diagram is drawn in a literal block, and a listing block carries code rather than a drawing,
 * so the group reads the former and leaves the latter alone. Nothing inside such a block is prose,
 * which is why these rules read the sources as they were written instead of the author-written
 * wording view every rule about words reads.
 *
 * <p>The ported {@code diagram-*} rules had no reading of a document beyond its lines, so each of
 * them gathered a diagram as a run of neighbouring literal lines. A literal block is an element of
 * the model here, so a diagram is the block a reader meets, and two drawings that happen to stand
 * next to each other are no longer measured against each other as one.
 *
 * <p>A column of a diagram is a column a reader sees, so every one of these rules counts columns in
 * code points rather than in the units a string is stored in, which is the unit the ported rules
 * counted in as well because the language they were written in addresses a string that way. A
 * drawing that uses a box-drawing character would otherwise be measured as wider than it is drawn,
 * and every alignment inside it would be reported at a column it does not stand at.
 */
package eu.ciechanowiec.adocent.rule.diagram;

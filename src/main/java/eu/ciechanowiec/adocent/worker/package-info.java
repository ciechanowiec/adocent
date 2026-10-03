/**
 * The side of a preview kept current that runs inside the runtime image.
 *
 * <p>The host asks for an update of one document over standard input, and this side renders the
 * document the way an HTML export renders it and answers over standard output. Every rendered state
 * is linted afterwards, apart from the conversions, so a long lint never holds back the next update.
 */
@NullMarked
package eu.ciechanowiec.adocent.worker;

import org.jspecify.annotations.NullMarked;

/**
 * The side of a preview kept current that renders and lints, run in the process that serves it.
 *
 * <p>The host asks for an update of one document one line at a time, and this side renders the
 * document the way an HTML export renders it and answers the same way. Every rendered state
 * is linted afterwards, apart from the conversions, so a long lint never holds back the next update.
 */
@NullMarked
package eu.ciechanowiec.adocent.worker;

import org.jspecify.annotations.NullMarked;

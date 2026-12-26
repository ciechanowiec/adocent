/**
 * How a run shows itself to the person who started it.
 *
 * <p>Everything a command produces is a machine answer first. This package turns such an answer into
 * the report a person reads, decides whether the terminal the run was started from accepts color, and
 * draws the progress of a command that takes long enough to look stopped. Nothing here knows what a
 * command does or how it was written on the command line.
 *
 * <p>The package holds no rule and no document. It reads the JSON a command already wrote and the
 * severities that JSON names.
 */
@NullMarked
package eu.ciechanowiec.adocent.report;

import org.jspecify.annotations.NullMarked;

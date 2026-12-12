/**
 * One conversion run, from the document a person named to the output files it leaves behind, together with
 * the preview rendering that is made the way the HTML export is made.
 *
 * <p>The three output formats replicate a pipeline that used to be three shell commands, so what is
 * decided here is what each of them is handed and what happens when one of them fails. A format that
 * finishes replaces its output file in a single step, and a format that fails leaves the output file it
 * would have replaced exactly as it found it. No rule of the effective registry runs here.
 */
@NullMarked
package eu.ciechanowiec.adocent.convert;

import org.jspecify.annotations.NullMarked;

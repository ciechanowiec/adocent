/**
 * The LanguageTool version this release pins, read as rules adocent can name and run.
 *
 * <p>LanguageTool names its own rules and groups them into its own categories, and adocent restates
 * neither. What the types here do is take the engine as it is, present its rules under the
 * {@code LanguageTool} group, and turn what a check of a document produced into the findings the
 * rest of adocent already knows how to report, suppress and write.
 *
 * <p>The engine is a heavy thing to start and an unchanging thing once started, because the version
 * is pinned by the build rather than chosen by a run. It is therefore started once for a language
 * and read from thereafter, and every decision that varies between runs is made on the findings it
 * produced rather than by reconfiguring it.
 */
@NullMarked
package eu.ciechanowiec.adocent.languagetool;

import org.jspecify.annotations.NullMarked;

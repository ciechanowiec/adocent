/**
 * The structure rules about the fragments the configuration file settles for a document: the document
 * header, the HTML preamble and footer, the closing section about the document, and the rendering
 * attributes a document must not declare itself.
 *
 * <p>Each rule matches one required fragment against the lines of a document, so the rules share one
 * reading of a fragment as the lines it is written as and one account of the defects it can be written
 * with.
 */
@NullMarked
package eu.ciechanowiec.adocent.rule.structure.fragment;

import org.jspecify.annotations.NullMarked;

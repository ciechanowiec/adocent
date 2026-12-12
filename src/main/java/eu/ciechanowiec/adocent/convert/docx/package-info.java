/**
 * The DOCX route of a conversion: the DocBook intermediate handed to the DOCX writer, and the corrections
 * that turn the archive the writer writes into the document this project publishes.
 *
 * <p>This package decides the order of the corrections and holds those that concern the document as a
 * whole. The writer and the corrections of one area of the archive live in the subpackages.
 */
@NullMarked
package eu.ciechanowiec.adocent.convert.docx;

import org.jspecify.annotations.NullMarked;

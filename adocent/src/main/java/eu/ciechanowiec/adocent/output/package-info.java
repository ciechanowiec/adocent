/**
 * The JSON that {@code lint} and {@code rules} write to standard output.
 *
 * <p>Both commands write their whole answer or none of it, because a run that ends without finishing
 * writes zero bytes of JSON. The JSON is therefore built as text first and handed to the console
 * only once the work behind it succeeded, and it is built by writing tokens in order rather than by
 * assembling a tree, so the shape the specification fixes is readable in the code that writes it.
 */
@NullMarked
package eu.ciechanowiec.adocent.output;

import org.jspecify.annotations.NullMarked;

/**
 * The models the runtime image carries and the runtime that executes them inside the Java process.
 *
 * <p>A model is a graph of numbers the build fetched at one pinned release and verified against the
 * digest of every byte, and the image carries it in the one directory the build names to the run.
 * This package opens such a model and runs it the same way every time, on one thread with the
 * deterministic kernels the runtime offers, so that a rule reading a picture or a sentence through
 * a model reaches the verdict it was proven with. The rules that read through a model live in their
 * own groups and reach the runtime through here, which is what keeps one group from reaching into
 * another for it.
 */
@NullMarked
package eu.ciechanowiec.adocent.model;

import org.jspecify.annotations.NullMarked;

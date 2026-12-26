package eu.ciechanowiec.adocent.convert.pdf;

import java.util.Map;
import java.util.Optional;

/**
 * What was read for each kind of PNG picture.
 *
 * @param <T> what was read for one kind
 */
final class PngReadings<T> {

    private final Map<PngKind, T> read;

    /**
     * Holds what was read.
     *
     * @param read what was read, by kind
     */
    PngReadings(Map<PngKind, T> read) {
        this.read = Map.copyOf(read);
    }

    /**
     * Gives what was read for one kind.
     *
     * @param kind the kind
     * @return what was read for it
     */
    T of(PngKind kind) {
        return Optional.ofNullable(this.read.get(kind))
            .orElseThrow(() -> new AssertionError("Nothing was read for the picture of kind " + kind));
    }

    /**
     * Gives the number of kinds something was read for.
     *
     * @return the number of kinds
     */
    int size() {
        return this.read.size();
    }

    @Override
    public String toString() {
        return this.read.keySet().toString();
    }
}

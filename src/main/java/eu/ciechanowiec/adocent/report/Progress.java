package eu.ciechanowiec.adocent.report;

import java.io.PrintWriter;

/**
 * What a run shows while a command it cannot hurry is running.
 *
 * <p>A run either shows progress or shows nothing, and the caller is written once for both. Closing
 * is the whole of the contract: whatever was drawn is taken back, so what a command writes afterwards
 * starts on a line of its own.
 */
@FunctionalInterface
public interface Progress extends AutoCloseable {

    /**
     * Takes back whatever was drawn.
     */
    @Override
    void close();

    /**
     * Gives the progress of a run nobody is watching, which draws nothing at all.
     *
     * @return progress that writes nothing and takes nothing back
     */
    static Progress hidden() {
        return () -> {
        };
    }

    /**
     * Starts drawing the progress of a run on the given stream.
     *
     * @param target where the progress is drawn
     * @param label  what the run is doing, named the way the person wrote it
     * @return the progress being drawn, which is stopped by closing it
     */
    static Progress shown(PrintWriter target, String label) {
        return Spinner.started(target, label);
    }
}

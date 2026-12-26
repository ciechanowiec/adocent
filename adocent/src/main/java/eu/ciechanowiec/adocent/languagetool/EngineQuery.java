package eu.ciechanowiec.adocent.languagetool;

import java.io.IOException;

/**
 * One question put to a lent engine, whose answer may need a file the engine cannot read.
 *
 * @param <T> the kind of answer
 */
@FunctionalInterface
interface EngineQuery<T> {

    /**
     * Puts the question to the engine.
     *
     * @return the answer of the engine
     * @throws IOException when the engine cannot read a file the answer needs
     */
    T answer() throws IOException;
}

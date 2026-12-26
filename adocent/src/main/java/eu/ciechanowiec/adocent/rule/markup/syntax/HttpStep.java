package eu.ciechanowiec.adocent.rule.markup.syntax;

import eu.ciechanowiec.adocent.facts.message.MarkupSyntaxMessage;
import java.util.Optional;
import java.util.function.Function;

/**
 * The outcome of reading one part of an HTTP/1.1 byte stream: the part, or the fault that stops it.
 *
 * @param <T>   the kind of part
 * @param value the part that was read, empty when reading failed
 * @param fault why reading failed, empty when it succeeded
 */
record HttpStep<T>(Optional<T> value, Optional<HttpFault> fault) {

    /**
     * Records a part that was read.
     *
     * @param <T>   the kind of part
     * @param value the part
     * @return the successful step
     */
    static <T> HttpStep<T> done(T value) {
        return new HttpStep<>(Optional.of(value), Optional.empty());
    }

    /**
     * Records why a part could not be read.
     *
     * @param <T>    the kind of part
     * @param at     the offset of the line the fault belongs to
     * @param reason what the grammar or framing rule objects to
     * @return the failed step
     */
    static <T> HttpStep<T> failed(int at, MarkupSyntaxMessage reason) {
        return new HttpStep<>(Optional.empty(), Optional.of(new HttpFault(at, reason)));
    }

    /**
     * Turns a successful part into another, keeping a failure as it is.
     *
     * @param <R>     the kind of the new part
     * @param mapping what to make of the part
     * @return the mapped step
     */
    <R> HttpStep<R> map(Function<T, R> mapping) {
        return new HttpStep<>(this.value().map(mapping), this.fault());
    }

    /**
     * Continues with the next part when this one was read, keeping a failure as it is.
     *
     * @param <R>  the kind of the next part
     * @param next how to read the next part from this one
     * @return the step reading the next part, or this failure
     */
    <R> HttpStep<R> then(Function<T, HttpStep<R>> next) {
        return this.value().map(next).orElseGet(() -> new HttpStep<>(Optional.empty(), this.fault()));
    }
}

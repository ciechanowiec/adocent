package eu.ciechanowiec.adocent.rule.markup.syntax;

import java.util.List;

/**
 * One framed HTTP/1.1 message: every offset its body may end at, and whether it declared any framing.
 *
 * @param ends     the offsets the message may end at, in preference order
 * @param unframed whether the message is a request declaring neither Content-Length nor Transfer-Encoding
 */
record HttpMessage(List<Integer> ends, boolean unframed) {

    /**
     * Copies the ends so that the message stays the one that was framed.
     */
    HttpMessage {
        ends = List.copyOf(ends);
    }
}

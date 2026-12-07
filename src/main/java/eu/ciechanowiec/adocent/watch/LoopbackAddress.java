package eu.ciechanowiec.adocent.watch;

import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.UnknownHostException;

/**
 * An address on the loopback interface of the host, which no other machine reaches.
 *
 * <p>The loopback address is written out as its four bytes, which name an address of the right length,
 * so the address is never looked up and a failure to make it is a broken runtime.
 *
 * @param port the port, where zero lets the system choose a free one
 */
record LoopbackAddress(int port) {

    private static final byte[] LOOPBACK_BYTES = {127, 0, 0, 1};

    /**
     * Gives the address a socket binds to.
     *
     * @return the loopback address with the port
     * @throws IllegalStateException when the runtime refuses the loopback address
     */
    InetSocketAddress socket() {
        try {
            return new InetSocketAddress(InetAddress.getByAddress(LOOPBACK_BYTES.clone()), this.port());
        } catch (UnknownHostException exception) {
            throw new IllegalStateException("The runtime refuses the loopback address", exception);
        }
    }
}

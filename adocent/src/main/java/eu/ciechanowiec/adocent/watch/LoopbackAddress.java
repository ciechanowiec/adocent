package eu.ciechanowiec.adocent.watch;

import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.UnknownHostException;

/**
 * An address on the loopback interface of the host, which no other machine reaches.
 *
 * <p>The loopback address is written out as its four bytes, which name an address of the right length,
 * so the address is never looked up. The runtime refuses only an address of another length, which is
 * why no test can make it refuse this one, and the server that binds the address reports a refusal as
 * a failure to start.
 *
 * @param port the port, where zero lets the system choose a free one
 */
record LoopbackAddress(int port) {

    private static final byte[] LOOPBACK_BYTES = {127, 0, 0, 1};

    /**
     * Gives the address a socket binds to.
     *
     * @return the loopback address with the port
     * @throws UnknownHostException when the runtime refuses the loopback address
     */
    InetSocketAddress socket() throws UnknownHostException {
        return new InetSocketAddress(InetAddress.getByAddress(LOOPBACK_BYTES.clone()), this.port());
    }
}

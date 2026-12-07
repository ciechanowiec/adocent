package eu.ciechanowiec.adocent.watch;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.net.InetSocketAddress;
import org.junit.jupiter.api.Test;

class LoopbackAddressTest {

    private static final int PORT = 8123;

    @Test
    void namesTheLoopbackInterfaceWithoutALookup() {
        InetSocketAddress socket = new LoopbackAddress(PORT).socket();
        assertTrue(socket.getAddress().isLoopbackAddress(), socket.toString());
        assertEquals("127.0.0.1", socket.getAddress().getHostAddress());
        assertEquals(PORT, socket.getPort());
        assertTrue(socket.getHostString().startsWith("127."), socket.getHostString());
    }
}

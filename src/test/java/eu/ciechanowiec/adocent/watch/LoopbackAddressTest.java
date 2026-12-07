package eu.ciechanowiec.adocent.watch;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.net.Inet4Address;
import java.net.InetSocketAddress;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;

class LoopbackAddressTest {

    private static final int PORT = 8123;

    @Test
    @SneakyThrows
    void namesTheLoopbackInterfaceWithThePortGiven() {
        InetSocketAddress socket = new LoopbackAddress(PORT).socket();
        assertInstanceOf(Inet4Address.class, socket.getAddress(), socket.toString());
        assertTrue(socket.getAddress().isLoopbackAddress(), socket.toString());
        assertEquals(PORT, socket.getPort());
    }
}

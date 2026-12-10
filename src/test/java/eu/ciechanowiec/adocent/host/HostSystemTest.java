package eu.ciechanowiec.adocent.host;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class HostSystemTest {

    @Test
    void readsMacOsAsMacOs() {
        assertTrue(new HostSystem("Mac OS X").macOs());
    }

    @Test
    void readsMacOsWhateverTheCaseOfTheSystemName() {
        assertTrue(new HostSystem("MAC OS X").macOs());
    }

    @Test
    void readsLinuxAsAnotherSystem() {
        assertFalse(new HostSystem("Linux").macOs());
    }

    @Test
    void readsWindowsAsAnotherSystem() {
        assertFalse(new HostSystem("Windows 11").macOs());
    }

    @Test
    void readsTheSystemTheRunningProcessSitsOn() {
        assertEquals(System.getProperty("os.name"), HostSystem.current().name());
    }
}

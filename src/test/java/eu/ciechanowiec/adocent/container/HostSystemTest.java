package eu.ciechanowiec.adocent.container;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class HostSystemTest {

    @Test
    void mapsRepositoryOwnershipOnLinux() {
        assertTrue(new HostSystem("Linux").mapsRepositoryOwnership());
    }

    @Test
    void mapsRepositoryOwnershipWhateverTheCaseOfTheSystemName() {
        assertTrue(new HostSystem("GNU/linux 6.8.0").mapsRepositoryOwnership());
    }

    @Test
    void leavesOwnershipToDockerOnMacOs() {
        assertFalse(new HostSystem("Mac OS X").mapsRepositoryOwnership());
    }

    @Test
    void leavesOwnershipToDockerOnWindows() {
        assertFalse(new HostSystem("Windows 11").mapsRepositoryOwnership());
    }

    @Test
    void readsTheSystemTheRunningProcessSitsOn() {
        assertEquals(System.getProperty("os.name"), HostSystem.current().name());
    }
}

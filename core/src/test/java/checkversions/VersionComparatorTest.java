package checkversions;

import checkversions.model.VersionSelection;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class VersionComparatorTest {

    @Test
    void comparesVersionsInMavenOrder() {
        assertTrue(VersionComparator.compare("1.10.0", "1.9.0") > 0);
        assertTrue(VersionComparator.compare("1.0.0", "1.0.0") == 0);
        assertTrue(VersionComparator.compare("1.0.0-SNAPSHOT", "1.0.0") < 0);
    }

    @Test
    void detectsNewerVersions() {
        assertTrue(VersionComparator.isNewer("2.0.0", "1.0.0"));
        assertFalse(VersionComparator.isNewer("1.0.0", "1.0.0"));
        assertFalse(VersionComparator.isNewer("0.9.0", "1.0.0"));
    }

    @Test
    void selectsTheLatestStableVersion() {
        final var versions = List.of("1.2.3", "1.3.0-SNAPSHOT", "2.0.0-beta1", "1.10.0");

        assertEquals("1.10.0", VersionComparator.latest(versions, VersionSelection.stable()).orElseThrow());
    }

    @Test
    void snapshotsCanBeAllowed() {
        final var versions = List.of("1.0.0", "1.1.0-SNAPSHOT");

        assertEquals("1.1.0-SNAPSHOT",
                VersionComparator.latest(versions, new VersionSelection(true, false)).orElseThrow());
    }

    @Test
    void prereleasesCanBeAllowed() {
        final var versions = List.of("1.0.0", "2.0.0-beta1");

        assertEquals("2.0.0-beta1",
                VersionComparator.latest(versions, new VersionSelection(false, true)).orElseThrow());
    }

    @Test
    void recognisesPrereleasesAndSnapshots() {
        assertTrue(VersionComparator.isPrerelease("1.0.0-RC1"));
        assertTrue(VersionComparator.isPrerelease("1.0.0.M2"));
        assertTrue(VersionComparator.isPrerelease("1.0.0-beta-2"));
        assertTrue(VersionComparator.isPrerelease("2.0.0-preview-1"));
        assertFalse(VersionComparator.isPrerelease("1.0.0-jre"));
        assertFalse(VersionComparator.isPrerelease("1.0.0.Final"));
        assertFalse(VersionComparator.isPrerelease(null));

        assertTrue(VersionComparator.isSnapshot("1.0.0-SNAPSHOT"));
        assertTrue(VersionComparator.isSnapshot("1.0.0-snapshot"));
        assertFalse(VersionComparator.isSnapshot("1.0.0"));
        assertFalse(VersionComparator.isSnapshot(null));
    }

    @Test
    void returnsEmptyWhenNoVersionIsAcceptable() {
        assertTrue(VersionComparator.latest(List.of(), VersionSelection.stable()).isEmpty());
        assertTrue(VersionComparator.latest(List.of("1.0.0-SNAPSHOT"), VersionSelection.stable()).isEmpty());
        assertTrue(VersionComparator.latest(List.of(" "), VersionSelection.stable()).isEmpty());
    }

}

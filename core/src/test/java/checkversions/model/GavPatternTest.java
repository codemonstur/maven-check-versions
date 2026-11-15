package checkversions.model;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class GavPatternTest {

    @Test
    void matchesExactCoordinates() {
        final var pattern = new GavPattern("com.google.guava:guava:30.1-jre");

        assertTrue(pattern.matches("com.google.guava", "guava", "30.1-jre"));
        assertFalse(pattern.matches("com.google.guava", "guava", "31.0-jre"));
    }

    @Test
    void supportsWildcards() {
        final var pattern = new GavPattern("com.google.*:*:3?.*");

        assertTrue(pattern.matches("com.google.guava", "guava", "30.1-jre"));
        assertFalse(pattern.matches("org.slf4j", "slf4j-api", "3.0.0"));
    }

    @Test
    void omittingTheVersionMatchesEveryVersion() {
        final var pattern = new GavPattern("org.slf4j:slf4j-api");

        assertTrue(pattern.matches("org.slf4j", "slf4j-api", "1.7.36"));
        assertTrue(pattern.matches("org.slf4j", "slf4j-api", "2.0.0"));
    }

    @Test
    void supportsVersionRanges() {
        final var pattern = new GavPattern("commons-logging:commons-logging:[1.0,1.2)");

        assertTrue(pattern.matches("commons-logging", "commons-logging", "1.1.3"));
        assertFalse(pattern.matches("commons-logging", "commons-logging", "1.2"));
    }

    @Test
    void supportsOpenEndedVersionRanges() {
        final var pattern = new GavPattern("commons-logging:commons-logging:1.0+");

        assertTrue(pattern.matches("commons-logging", "commons-logging", "1.5"));
        assertFalse(pattern.matches("commons-logging", "commons-logging", "0.9"));
    }

    @Test
    void rejectsInvalidPatterns() {
        assertThrows(IllegalArgumentException.class, () -> new GavPattern("only-one-field"));
        assertThrows(IllegalArgumentException.class, () -> new GavPattern("a:b:c:d"));
        assertThrows(IllegalArgumentException.class, () -> new GavPattern("a:b:[not-a-range"));
    }

    @Test
    void splitKeepsRangesTogether() {
        assertEquals(List.of("a:b:[1.0,2.0)", "c:d:*", "e:f:1.0"),
                GavPattern.split("a:b:[1.0,2.0), c:d:* , , e:f:1.0"));
        assertEquals(List.of(), GavPattern.split(""));
        assertEquals(List.of(), GavPattern.split(null));
    }

    @Test
    void keepsTheSourceForMessages() {
        final var pattern = new GavPattern("a:b", "the command line");

        assertEquals("a:b", pattern.pattern());
        assertEquals("the command line", pattern.source());
    }

}

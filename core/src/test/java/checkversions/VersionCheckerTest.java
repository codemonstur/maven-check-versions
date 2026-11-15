package checkversions;

import checkversions.model.GavPattern;
import checkversions.model.VersionSelection;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class VersionCheckerTest {

    @Test
    void reportsOutdatedDependencies() {
        final var log = new TestLogger();
        final var lookup = new TestLookup(Map.of(
                "g:old", List.of("1.0.0", "2.0.0"),
                "g:current", List.of("2.0.0")));

        final var failed = VersionChecker.checkAll(
                List.of(dependency("g", "old", "1.0.0"), dependency("g", "current", "2.0.0")),
                List.of(), lookup, Set.of(), Set.of(), VersionSelection.stable(), true, true, true, true, log);

        assertTrue(failed);
        assertTrue(log.warnings.stream().anyMatch(m -> m.equals("Outdated dependency: g:old:1.0.0 -> 2.0.0")));
        assertTrue(log.infos.stream().anyMatch(m -> m.equals(
                "Checked 2 dependency(ies), found 1 outdated dependency(ies) and 0 ignored outdated dependency(ies).")));
    }

    @Test
    void ignoredDependenciesDoNotFailTheBuild() {
        final var log = new TestLogger();
        final var lookup = new TestLookup(Map.of("g:old", List.of("1.0.0", "2.0.0")));
        final var ignored = Set.of(new GavPattern("g:old", "the test"));

        final var failed = VersionChecker.checkAll(List.of(dependency("g", "old", "1.0.0")), List.of(),
                lookup, Set.of(), ignored, VersionSelection.stable(), true, true, true, false, log);

        assertFalse(failed);
        assertTrue(log.warnings.stream().anyMatch(m -> m.startsWith("Ignored outdated dependency: g:old:1.0.0")));
    }

    @Test
    void exclusionsAreNotChecked() {
        final var log = new TestLogger();
        final var lookup = new TestLookup(Map.of());
        final var exclusions = Set.of(new GavPattern("g:old", "the test"));

        final var failed = VersionChecker.checkAll(List.of(dependency("g", "old", "1.0.0")), List.of(),
                lookup, exclusions, Set.of(), VersionSelection.stable(), true, true, true, false, log);

        assertFalse(failed);
        assertFalse(log.warnings.stream().anyMatch(m -> m.contains("g:old")));
    }

    @Test
    void unknownVersionsAreSkippedWithAWarning() {
        final var log = new TestLogger();
        final var lookup = new TestLookup(Map.of());

        final var failed = VersionChecker.checkAll(List.of(dependency("g", "unknown", "1.0.0")), List.of(),
                lookup, Set.of(), Set.of(), VersionSelection.stable(), true, true, true, false, log);

        assertFalse(failed);
        assertTrue(log.warnings.stream().anyMatch(m -> m.equals(
                "Could not determine the latest version of g:unknown:1.0.0; skipping")));
    }

    @Test
    void checksPluginDependenciesAsWell() {
        final var log = new TestLogger();
        final var lookup = new TestLookup(Map.of("g:plugin", List.of("1.0.0", "1.1.0")));

        final var failed = VersionChecker.checkAll(List.of(), List.of(dependency("g", "plugin", "1.0.0")),
                lookup, Set.of(), Set.of(), VersionSelection.stable(), true, true, true, false, log);

        assertTrue(failed);
        assertTrue(log.warnings.stream().anyMatch(m -> m.contains("g:plugin:1.0.0 -> 1.1.0")));
    }

    @Test
    void warnsAboutUnusedPatterns() {
        final var log = new TestLogger();
        final var lookup = new TestLookup(Map.of("g:a", List.of("1.0.0")));

        VersionChecker.checkAll(List.of(dependency("g", "a", "1.0.0")), List.of(), lookup,
                Set.of(new GavPattern("x:y", "the test")), Set.of(new GavPattern("p:q", "the test")),
                VersionSelection.stable(), true, true, true, false, log);

        assertTrue(log.warnings.stream().anyMatch(m -> m.equals(
                "The exclusions pattern 'x:y' from the test did not match any dependency")));
        assertTrue(log.warnings.stream().anyMatch(m -> m.equals(
                "The ignored pattern 'p:q' from the test did not match any outdated dependency")));
    }

    @Test
    void unusedPatternWarningsCanBeDisabled() {
        final var log = new TestLogger();
        final var lookup = new TestLookup(Map.of("g:a", List.of("1.0.0")));

        VersionChecker.checkAll(List.of(dependency("g", "a", "1.0.0")), List.of(), lookup,
                Set.of(new GavPattern("x:y", "the test")), Set.of(), VersionSelection.stable(),
                false, true, true, false, log);

        assertTrue(log.warnings.isEmpty());
    }

    @Test
    void printsUpToDateDependenciesWhenRequested() {
        final var log = new TestLogger();
        final var lookup = new TestLookup(Map.of("g:a", List.of("1.0.0")));

        VersionChecker.checkAll(List.of(dependency("g", "a", "1.0.0")), List.of(), lookup, Set.of(), Set.of(),
                VersionSelection.stable(), true, true, true, true, log);

        assertTrue(log.infos.stream().anyMatch(m -> m.equals(
                "Dependency g:a:1.0.0 is up to date (latest available: 1.0.0)")));
    }

    @Test
    void filtersAndFindsMatchingPatterns() {
        final var pattern = new GavPattern("g:old", "the test");
        final var matched = new java.util.HashSet<GavPattern>();

        final var filtered = VersionChecker.filter(
                List.of(dependency("g", "old", "1.0.0"), dependency("g", "new", "1.0.0")),
                Set.of(pattern), matched);

        assertFalse(filtered.contains(dependency("g", "old", "1.0.0")));
        assertTrue(filtered.contains(dependency("g", "new", "1.0.0")));
        assertTrue(matched.contains(pattern));
        assertNull(VersionChecker.findMatch("g", "new", "1.0.0", Set.of(pattern)));
    }

    private static CheckedDependency dependency(final String groupId, final String artifactId, final String version) {
        return new TestDependency(groupId, artifactId, version);
    }

    private record TestDependency(String groupId, String artifactId, String version) implements CheckedDependency {
    }

    private record TestLookup(Map<String, List<String>> versions) implements VersionLookup {
        @Override
        public List<String> availableVersions(final CheckedDependency dependency) {
            return versions.getOrDefault(dependency.groupId() + ":" + dependency.artifactId(), List.of());
        }
    }

    private static final class TestLogger implements Logger {
        private final List<String> infos = new ArrayList<>();
        private final List<String> warnings = new ArrayList<>();

        @Override
        public void info(final String message) {
            infos.add(message);
        }

        @Override
        public void warn(final String message) {
            warnings.add(message);
        }
    }

}

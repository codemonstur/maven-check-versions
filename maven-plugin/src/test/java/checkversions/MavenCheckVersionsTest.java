package checkversions;

import checkversions.model.GavPattern;
import org.apache.maven.artifact.Artifact;
import org.apache.maven.artifact.DefaultArtifact;
import org.apache.maven.artifact.handler.DefaultArtifactHandler;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MavenCheckVersionsTest {

    @Test
    void selectsArtifactsByConfiguredScope() {
        final var mojo = new MavenCheckVersions();
        mojo.includeCompileDependencies = true;
        mojo.includeRuntimeDependencies = true;
        mojo.includeProvidedDependencies = false;
        mojo.includeTestDependencies = false;
        mojo.includeSystemDependencies = false;

        assertTrue(mojo.selectArtifacts(artifactWithScope("compile")));
        assertTrue(mojo.selectArtifacts(artifactWithScope("runtime")));
        assertFalse(mojo.selectArtifacts(artifactWithScope("provided")));
        assertFalse(mojo.selectArtifacts(artifactWithScope("test")));
        assertFalse(mojo.selectArtifacts(artifactWithScope("system")));
        assertFalse(mojo.selectArtifacts(artifactWithScope("unknown")));
    }

    @Test
    void splitsPatternsWithoutBreakingVersionRanges() {
        assertEquals(List.of("a:b:[1.0,2.0)", "c:d:*"),
                MavenCheckVersions.splitPatterns("a:b:[1.0,2.0), c:d:*"));
    }

    @Test
    void findsMatchingPatterns() {
        final var pattern = new GavPattern("com.google.*:*:[30.0,32.0)", "the test");

        assertNotNull(MavenCheckVersions.findMatch(artifact("30.1-jre", "compile"), Set.of(pattern)));
        assertNull(MavenCheckVersions.findMatch(artifact("32.0.0", "compile"), Set.of(pattern)));
    }

    private static Artifact artifactWithScope(final String scope) {
        return artifact("30.1-jre", scope);
    }

    private static Artifact artifact(final String version, final String scope) {
        return new DefaultArtifact("com.google.guava", "guava", version, scope, "jar", null,
                new DefaultArtifactHandler("jar"));
    }

}

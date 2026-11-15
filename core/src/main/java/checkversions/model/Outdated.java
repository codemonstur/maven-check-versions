package checkversions.model;

/**
 * A dependency for which a newer version is available.
 *
 * @param groupId the group id
 * @param artifactId the artifact id
 * @param version the version that is currently used
 * @param latest the latest available version
 */
public record Outdated(String groupId, String artifactId, String version, String latest) {

    /**
     * Renders the finding as a log message.
     *
     * @return the message
     */
    public String toMessage() {
        return "Outdated dependency: " + gav() + " -> " + latest;
    }

    private String gav() {
        return groupId + ":" + artifactId + ":" + version;
    }

}

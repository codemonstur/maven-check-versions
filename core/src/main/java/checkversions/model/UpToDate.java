package checkversions.model;

/**
 * A dependency that uses the latest available version.
 *
 * @param groupId the group id
 * @param artifactId the artifact id
 * @param version the version that is currently used
 * @param latest the latest available version
 */
public record UpToDate(String groupId, String artifactId, String version, String latest) {

    /**
     * Renders the finding as a log message.
     *
     * @return the message
     */
    public String toMessage() {
        return "Dependency " + gav() + " is up to date (latest available: " + latest + ")";
    }

    private String gav() {
        return groupId + ":" + artifactId + ":" + version;
    }

}

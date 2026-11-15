package checkversions;

/**
 * Receives the messages produced while checking dependencies.
 */
public interface Logger {

    /**
     * Records an informational message.
     *
     * @param message the message
     */
    void info(String message);

    /**
     * Records a warning.
     *
     * @param message the message
     */
    void warn(String message);

}

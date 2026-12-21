package eu.oberon.oss.app.aw.errorhandling;

/**
 * Generic interface for message descriptors.
 * <p>
 * A Message in this context is anything that could be used as output. For instance on a web-page, or in a log file.
 *
 * @author TigerLilly64
 * @since 1.0.0
 */
public interface MessageDescriptor {
    /**
     * The message ID.
     * <p>
     * Message IDs are symbolic identifiers for error messages. They are intended to be short IDs that are more easily to remember that the name of the 118N
     * message property name, that often are quite long and included package names.
     *
     * @return the message ID of a message.
     *
     * @since 1.0.0
     */
    String getMessageID();


    /**
     * The property name of the message.
     * <p>
     * The ID associated with the message that refers to an entry in a properties file.
     *
     * @return the property name of a message.
     *
     * @since 1.0.0
     */
    String getI18NPropertyID();

    /**
     * The severity of the message.
     *
     * @return the severity of a message.
     *
     * @since 1.0.0
     */
    SeverityType getSeverity();
}

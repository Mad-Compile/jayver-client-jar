package dev.jayver.client.core.ipc;

/** Raised when a JCIP frame cannot be parsed or violates the envelope contract. */
public class JcipException extends Exception {

    public JcipException(String message) {
        super(message);
    }

    public JcipException(String message, Throwable cause) {
        super(message, cause);
    }
}

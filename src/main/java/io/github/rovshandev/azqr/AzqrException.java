package io.github.rovshandev.azqr;

/**
 * Thrown when an AZQR code cannot be built or parsed because a field breaks the rules.
 */
public class AzqrException extends IllegalArgumentException {

    public AzqrException(String message) {
        super(message);
    }
}

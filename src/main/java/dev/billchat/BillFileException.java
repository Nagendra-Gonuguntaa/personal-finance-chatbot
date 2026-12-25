package dev.billchat;

/** A file that cannot be used as a bill. The message is written for the person who added it. */
public class BillFileException extends RuntimeException {

    public BillFileException(String message) {
        super(message);
    }
}

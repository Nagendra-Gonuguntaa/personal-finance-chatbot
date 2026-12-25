package dev.billchat;

/** A stored bill. */
public record Bill(long id, String fileName, BillDetails details) {
}

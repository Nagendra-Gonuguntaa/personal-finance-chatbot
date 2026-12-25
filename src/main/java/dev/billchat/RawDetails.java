package dev.billchat;

/**
 * The four details exactly as the AI returned them. Everything is text because nothing has been checked yet:
 * a field may be blank, badly formatted or simply wrong.
 */
public record RawDetails(String biller, String amount, String billDate, String dueDate) {
}

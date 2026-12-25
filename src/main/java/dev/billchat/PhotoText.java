package dev.billchat;

/** What the AI made of a photo. The text is empty when the photo can't be read. */
public record PhotoText(boolean readable, String text) {
}

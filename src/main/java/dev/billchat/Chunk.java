package dev.billchat;

/** A small piece of a bill's text, with the numbers that stand for its meaning. */
public record Chunk(int position, String text, float[] embedding) {
}

package dev.billchat;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Stream;

/**
 * Plays the part of Gemini for the sample bills, so that the whole app can be tried without a key, the internet or the
 * free tier's limits. It knows the answer key and matches words. It understands nothing, so it says nothing about how
 * good the real answers are.
 */
class StandInAi implements BillAi, TextEmbedder {

    private static final Path SAMPLES = Path.of("sample-bills");
    private static final int DIMENSIONS = 64;

    private static final Map<String, String> BILLER_BY_WORD = Map.of(
            "electricity", "Harbour Light Electricity", "phone", "Pebble Mobile", "internet", "Copperline Internet",
            "water", "Clearbrook Water", "gas", "Emberway Gas", "rent", "Maple Court Lettings",
            "card", "Larkspur Card Services", "gym", "Ironwood Gym", "pet", "Quillhaven Pet Plan",
            "dentist", "Willowmere Dental");

    private final Map<Path, BillDetails> known = new LinkedHashMap<>();

    StandInAi() {
        try {
            for (Path folder : List.of(SAMPLES, SAMPLES.resolve("photos"))) {
                KnownAnswers.load(folder.resolve("known-answers.csv"))
                        .forEach((file, details) -> known.put(folder.resolve(file), details));
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    @Override
    public RawDetails readDetails(String billText) {
        String text = billText.toLowerCase(Locale.ROOT);
        return known.values().stream()
                .filter(details -> text.contains(details.biller().toLowerCase(Locale.ROOT)))
                .filter(details -> text.contains(Detail.AMOUNT.valueFrom(details)))
                .findFirst()
                .map(details -> new RawDetails(details.biller(), details.amount().toPlainString(),
                        String.valueOf(details.billDate()), String.valueOf(details.dueDate())))
                .orElse(new RawDetails("", "", "", ""));
    }

    @Override
    public PhotoText readPhoto(byte[] jpeg) {
        return known.entrySet().stream().filter(entry -> hasContent(entry.getKey(), jpeg)).findFirst()
                .map(entry -> new PhotoText(true, entry.getValue().biller() + "\nTotal "
                        + Detail.AMOUNT.valueFrom(entry.getValue()) + "\nA missed visit is charged at $45.00."))
                .orElse(new PhotoText(false, ""));
    }

    @Override
    public QuestionRoute route(String question, List<Bill> bills) {
        Set<String> words = words(question);
        Optional<String> word = BILLER_BY_WORD.keySet().stream().filter(words::contains).findFirst();
        Detail detail = Stream.of("fee", "charge", "interest", "notice", "pause").anyMatch(words::contains) ? Detail.OTHER
                : words.contains("issued") ? Detail.BILL_DATE
                : words.contains("much") || words.contains("owe") ? Detail.AMOUNT : Detail.DUE_DATE;
        return new QuestionRoute(word.orElse(""), "", word.map(BILLER_BY_WORD::get).orElse(""), null, detail);
    }

    @Override
    public String writeAnswer(String question, String fact) {
        return fact;
    }

    @Override
    public PassageAnswer answerFromPassages(String question, List<String> passages) {
        return passages.stream().flatMap(passage -> passage.lines()).map(String::strip)
                .max(Comparator.comparingLong(line -> shared(question, line)))
                .filter(line -> shared(question, line) > 0)
                .map(line -> new PassageAnswer(line, true, line))
                .orElse(new PassageAnswer("", false, ""));
    }

    @Override
    public List<float[]> embedPassages(String biller, List<String> passages) {
        return passages.stream().map(this::embedQuestion).toList();
    }

    /** Counts words instead of capturing meaning. Texts that share words still come out similar. */
    @Override
    public float[] embedQuestion(String question) {
        float[] counts = new float[DIMENSIONS];
        words(question).forEach(word -> counts[Math.floorMod(word.hashCode(), DIMENSIONS)]++);
        return counts;
    }

    private static long shared(String question, String line) {
        Set<String> inLine = words(line);
        return words(question).stream().filter(word -> word.length() > 2 && inLine.contains(word)).count();
    }

    private static Set<String> words(String text) {
        return new HashSet<>(Arrays.asList(text.toLowerCase(Locale.ROOT).split("[^a-z0-9]+")));
    }

    private static boolean hasContent(Path file, byte[] content) {
        try {
            return Arrays.equals(Files.readAllBytes(file), content);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}

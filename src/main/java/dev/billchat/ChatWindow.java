package dev.billchat;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Collectors;

/** The plain text chat. "add" and "bills" are commands, and anything else is treated as a question. */
public class ChatWindow {

    private static final String HELP = """
            Commands:
              add <file>       add a bill (PDF or JPEG)
              bills            list your bills
              help             show this again
              quit             leave
            Anything else is a question, such as: When is my electricity bill due?
            or: What is the late fee on my phone bill?
            or: What is due this month?""";

    private final BillService service;
    private final BufferedReader in;
    private final PrintStream out;

    public ChatWindow(BillService service, BufferedReader in, PrintStream out) {
        this.service = service;
        this.in = in;
        this.out = out;
    }

    public void run() throws IOException {
        out.println("Hello! Add a bill, then ask me about it.\n" + HELP);
        while (true) {
            out.print("\nyou> ");
            out.flush();
            String line = in.readLine();
            if (line == null || line.strip().equalsIgnoreCase("quit")) {
                out.println("Bye!");
                return;
            }
            if (!line.isBlank()) {
                out.println("bot> " + reply(line.strip()));
            }
        }
    }

    private String reply(String line) {
        try {
            if (line.equalsIgnoreCase("help")) {
                return HELP;
            }
            if (line.equalsIgnoreCase("bills")) {
                return list(service.all());
            }
            if (line.equalsIgnoreCase("add")) {
                return "Which file? For example: add sample-bills/water.pdf";
            }
            if (line.toLowerCase().startsWith("add ") && looksLikeFile(line.substring(4))) {
                return added(service.add(pathFrom(line.substring(4))));
            }
            return show(service.answer(line));
        } catch (BillFileException e) {
            return e.getMessage();
        } catch (InvalidPathException e) {
            return "That doesn't look like a file name.";
        } catch (RuntimeException e) {
            // Shows the kind of failure only. The full message could repeat text from a bill.
            return "The AI service didn't answer properly (" + e.getClass().getSimpleName()
                    + "). Check that GEMINI_API_KEY is set, or try again later. The free tier has a limit per minute and per day.";
        }
    }

    private static String show(Answer answer) {
        if (answer.bills().isEmpty()) {
            return answer.text();
        }
        String files = answer.bills().stream().map(Bill::fileName).collect(Collectors.joining(", "));
        String quote = answer.quote() == null ? "" : ": \"" + answer.quote().replaceAll("\\s+", " ") + "\"";
        return answer.text() + "\n(From " + files + quote + ")";
    }

    /** So that "add up my bills" is a question and "add water.pdf" is a command. */
    private static boolean looksLikeFile(String rest) {
        return !rest.strip().contains(" ") || rest.contains(".") || rest.contains("/") || rest.contains("\\");
    }

    private static Path pathFrom(String typed) {
        String path = typed.strip().replaceAll("^[\"']|[\"']$", "");
        return Path.of(path.startsWith("~/") ? System.getProperty("user.home") + path.substring(1) : path);
    }

    private static String added(Bill bill) {
        StringBuilder text = new StringBuilder("Added " + bill.fileName() + ". This is what I read:");
        for (Detail detail : List.of(Detail.BILLER, Detail.AMOUNT, Detail.BILL_DATE, Detail.DUE_DATE)) {
            text.append(String.format("%n  %-10s %s", detail.label(), orNotFound(detail, bill)));
        }
        return text.toString();
    }

    private static String list(List<Bill> bills) {
        if (bills.isEmpty()) {
            return "You haven't added any bills yet.";
        }
        StringBuilder text = new StringBuilder("Your bills:");
        for (Bill bill : bills) {
            text.append(String.format("%n  %s, %s, due %s (%s)", orNotFound(Detail.BILLER, bill),
                    orNotFound(Detail.AMOUNT, bill), orNotFound(Detail.DUE_DATE, bill), bill.fileName()));
        }
        return text.toString();
    }

    private static String orNotFound(Detail detail, Bill bill) {
        String value = detail.valueFrom(bill.details());
        return value == null ? "not found" : value;
    }
}

package dev.billchat;

import java.nio.file.Path;
import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import org.springframework.stereotype.Service;

/** The two things the chatbot does: add a bill, and answer a question about one. */
@Service
public class BillService {

    static final String NO_BILL = "I don't have a bill that answers that.";
    static final String CANNOT_ANSWER_YET =
            "I can't answer that yet. For now I know each bill's biller, amount, bill date and due date.";

    private final PdfTextReader pdfReader;
    private final BillAi ai;
    private final DetailsChecker checker;
    private final BillRepository bills;
    private final BillLookup lookup;
    private final Clock clock;

    public BillService(PdfTextReader pdfReader, BillAi ai, DetailsChecker checker, BillRepository bills,
            BillLookup lookup, Clock clock) {
        this.pdfReader = pdfReader;
        this.ai = ai;
        this.checker = checker;
        this.bills = bills;
        this.lookup = lookup;
        this.clock = clock;
    }

    /** PDF to text, text to details, details checked, then stored. Only the details are kept, not the file or text. */
    public Bill add(Path file) {
        return bills.save(file.getFileName().toString(), readDetails(file));
    }

    /** The same reading steps without storing anything, so the scoring run tests exactly what the chatbot does. */
    public BillDetails readDetails(Path file) {
        String text = pdfReader.read(file);
        return checker.check(ai.readDetails(text), text);
    }

    public List<Bill> all() {
        return bills.findAll();
    }

    public String answer(String question) {
        List<Bill> stored = bills.findAll().stream().filter(bill -> bill.details().biller() != null).toList();
        if (stored.isEmpty()) {
            return NO_BILL;
        }
        QuestionRoute route = ai.route(question, stored);
        Optional<Bill> found = lookup.find(stored, route.biller(), LocalDate.now(clock));
        if (found.isEmpty()) {
            return NO_BILL;
        }
        if (route.detail() == null || route.detail() == Detail.OTHER) {
            return CANNOT_ANSWER_YET;
        }
        return answerFrom(question, found.get(), route.detail());
    }

    private String answerFrom(String question, Bill bill, Detail detail) {
        String source = "\n(From " + bill.fileName() + ")";
        String biller = bill.details().biller();
        String value = detail.valueFrom(bill.details());
        if (value == null) {
            return "Your " + biller + " bill doesn't show " + article(detail) + detail.label() + "." + source;
        }
        String fact = "The " + detail.label() + " on the " + biller + " bill is " + value + ".";
        String written = ai.writeAnswer(question, fact);
        // The AI only words the answer. If it changed or dropped the value, use the plain fact instead.
        boolean faithful = written != null && written.contains(value);
        return (faithful ? written.strip() : fact) + source;
    }

    private static String article(Detail detail) {
        return detail == Detail.AMOUNT ? "an " : "a ";
    }
}

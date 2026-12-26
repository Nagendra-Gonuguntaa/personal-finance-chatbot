package dev.billchat;

import java.nio.file.Path;
import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;

/** What the chatbot does: add a bill, delete one, and answer questions about them. */
@Service
public class BillService {

    static final String NO_BILL = "I don't have a bill that answers that.";
    static final String NO_TEXT = "I only kept the main details of that bill, because it was added by an older version. "
            + "Close the app, delete the data folder and add your bills again.";

    private final BillTextReader reader;
    private final BillAi ai;
    private final DetailsChecker checker;
    private final BillRepository bills;
    private final BillLookup lookup;
    private final PeriodChecker periodChecker;
    private final PassageSearch search;
    private final PassageAnswerChecker answerChecker;
    private final AllBillsQuestion allBillsQuestion;
    private final BillsDue billsDue;
    private final Clock clock;

    public BillService(BillTextReader reader, BillAi ai, DetailsChecker checker, BillRepository bills,
            BillLookup lookup, PeriodChecker periodChecker, PassageSearch search, PassageAnswerChecker answerChecker,
            AllBillsQuestion allBillsQuestion, BillsDue billsDue, Clock clock) {
        this.reader = reader;
        this.ai = ai;
        this.checker = checker;
        this.bills = bills;
        this.lookup = lookup;
        this.periodChecker = periodChecker;
        this.search = search;
        this.answerChecker = answerChecker;
        this.allBillsQuestion = allBillsQuestion;
        this.billsDue = billsDue;
        this.clock = clock;
    }

    /** Adds a file from this computer, for the terminal and the scoring run. */
    public Bill add(Path file) {
        return store(file.getFileName().toString(), reader.read(file));
    }

    /** Adds a file sent from the web page. */
    public Bill add(String fileName, byte[] content) {
        return store(fileName, reader.read(content));
    }

    /** Text to checked details and searchable pieces, then both stored. The file itself is not kept. */
    private Bill store(String fileName, String text) {
        BillDetails details = checker.check(ai.readDetails(text), text);
        return bills.save(fileName, details, search.index(details.biller(), text));
    }

    /** False when there is no such bill. */
    public boolean delete(long id) {
        return bills.delete(id);
    }

    /** The same reading steps without storing anything, for scoring. */
    public BillDetails readDetails(Path file) {
        String text = reader.read(file);
        return checker.check(ai.readDetails(text), text);
    }

    public List<Bill> all() {
        return bills.findAll();
    }

    public Answer answer(String question) {
        List<Bill> all = bills.findAll();
        // A question about every bill is recognised, looked up and added up in plain Java, without the AI.
        LocalDate today = LocalDate.now(clock);
        Optional<Period> period = allBillsQuestion.periodIn(question, today);
        if (period.isPresent() && !all.isEmpty()) {
            return billsDue.answer(all, period.get(), today);
        }
        List<Bill> stored = all.stream().filter(bill -> bill.details().biller() != null).toList();
        if (stored.isEmpty()) {
            return Answer.noBill(NO_BILL);
        }
        QuestionRoute route = ai.route(question, stored);
        Optional<Bill> found = findBill(stored, route);
        if (found.isEmpty()) {
            // An exact fact is only ever given for a bill that is clearly the one meant.
            return route.detail() == Detail.OTHER ? answerFromClosestBill(question, stored) : Answer.noBill(NO_BILL);
        }
        // Exact facts about this bill come from the table. Everything else is looked for in the bill's text.
        boolean inTable = route.detail() != null && route.detail() != Detail.OTHER
                && periodChecker.fits(route.period(), found.get().details());
        return inTable ? answerFromTable(question, found.get(), route.detail()) : answerFromText(question, found.get());
    }

    private Optional<Bill> findBill(List<Bill> stored, QuestionRoute route) {
        // The AI sometimes returns a number when the question names no period, or one that isn't in the list. It only
        // counts when the question names a period and the number is a stored bill from the same biller.
        boolean namesAPeriod = route.period() != null && !route.period().isBlank() && route.billNumber() != null;
        return stored.stream()
                .filter(bill -> namesAPeriod && bill.id() == route.billNumber())
                .filter(bill -> bill.details().biller().equalsIgnoreCase(route.biller()))
                .findFirst()
                .or(() -> lookup.find(stored, route.biller(), LocalDate.now(clock)));
    }

    private Answer answerFromTable(String question, Bill bill, Detail detail) {
        String biller = bill.details().biller();
        String value = detail.valueFrom(bill.details());
        if (value == null) {
            return Answer.fromTable("Your " + biller + " bill doesn't show " + article(detail) + detail.label() + ".",
                    false, bill);
        }
        String fact = "The " + detail.label() + " on the " + biller + " bill is " + value + ".";
        String written = ai.writeAnswer(question, fact);
        // The AI only words the answer. If it changed or dropped the value, use the plain fact instead.
        boolean faithful = written != null && written.contains(value);
        return Answer.fromTable(faithful ? written.strip() : fact, true, bill);
    }

    /** RAG: retrieve the closest passages, then have the AI answer from those alone. */
    private Answer answerFromText(String question, Bill bill) {
        List<Chunk> chunks = bills.chunksOf(bill.id());
        if (chunks.isEmpty()) {
            return Answer.notInText(NO_TEXT, bill, List.of());
        }
        List<String> passages = search.find(question, chunks);
        // The label lets the AI refuse when this is the wrong biller, such as a phone bill for a car loan question.
        List<String> labelled = passages.stream().map(text -> "[" + bill.details().biller() + "] " + text).toList();
        PassageAnswer raw = ai.answerFromPassages(question, labelled);
        String checked = answerChecker.check(raw, question, passages);
        if (checked == null) {
            return Answer.notInText("I couldn't find that on your " + bill.details().biller() + " bill.",
                    bill, passages);
        }
        return new Answer(checked, true, List.of(bill), raw.quote().strip(), passages);
    }

    /**
     * For a question that doesn't say whose bill it means, such as "How much of each vet claim do I pay myself?". The
     * search compares it with each biller's current bill, and the closest one is tried.
     */
    private Answer answerFromClosestBill(String question, List<Bill> stored) {
        LocalDate today = LocalDate.now(clock);
        Map<Bill, List<Chunk>> chunksByBill = stored.stream()
                .map(bill -> lookup.find(stored, bill.details().biller(), today).orElse(bill))
                .distinct()
                .collect(Collectors.toMap(bill -> bill, bill -> bills.chunksOf(bill.id())));
        return search.closestBill(question, chunksByBill)
                .map(bill -> answerFromText(question, bill))
                .filter(Answer::found)
                // Naming a bill that was only a guess would be confusing, so a miss says that no bill fits.
                .orElse(Answer.noBill(NO_BILL));
    }

    private static String article(Detail detail) {
        return detail == Detail.AMOUNT ? "an " : "a ";
    }
}

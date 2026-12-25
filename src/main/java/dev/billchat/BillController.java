package dev.billchat;

import java.io.IOException;
import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

/**
 * What the web page can ask the server to do. It only turns requests into calls to BillService and results into JSON,
 * so the page and the terminal give the same answers. ErrorMessages turns failures into messages.
 */
@RestController
@RequestMapping("/api")
class BillController {

    private static final int LONGEST_NAME = 255;
    private static final int LONGEST_QUESTION = 500;

    private final BillService service;

    BillController(BillService service) {
        this.service = service;
    }

    /** A bill as the page shows it. A missing detail is null, and the page writes "not found". */
    record BillView(long id, String fileName, String biller, String amount, String billDate, String dueDate) {

        static BillView of(Bill bill) {
            BillDetails details = bill.details();
            return new BillView(bill.id(), bill.fileName(), Detail.BILLER.valueFrom(details),
                    Detail.AMOUNT.valueFrom(details), Detail.BILL_DATE.valueFrom(details),
                    Detail.DUE_DATE.valueFrom(details));
        }
    }

    record QuestionRequest(String question) {
    }

    /** The passages that were searched stay on the server, because they only matter for scoring. */
    record AnswerView(String text, boolean found, String quote, List<BillView> bills) {
    }

    @GetMapping("/bills")
    List<BillView> bills() {
        return service.all().stream().map(BillView::of).toList();
    }

    @PostMapping("/bills")
    @ResponseStatus(HttpStatus.CREATED)
    BillView add(@RequestParam MultipartFile file) throws IOException {
        return BillView.of(service.add(nameOf(file), file.getBytes()));
    }

    @DeleteMapping("/bills/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void delete(@PathVariable long id) {
        if (!service.delete(id)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "I don't have that bill. It may already be deleted.");
        }
    }

    // A POST, although it changes nothing: a GET would put the question in the address, and so in browser history.
    @PostMapping("/questions")
    AnswerView ask(@RequestBody QuestionRequest request) {
        String question = request.question() == null ? "" : request.question().strip();
        if (question.isEmpty() || question.length() > LONGEST_QUESTION) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Please ask a question of up to " + LONGEST_QUESTION + " characters.");
        }
        Answer answer = service.answer(question);
        return new AnswerView(answer.text(), answer.found(), answer.quote(),
                answer.bills().stream().map(BillView::of).toList());
    }

    /** The sender chooses the name, so it is cut to what the database holds, and any folders are dropped. */
    private static String nameOf(MultipartFile file) {
        String sent = file.getOriginalFilename() == null ? "" : file.getOriginalFilename();
        String name = sent.substring(Math.max(sent.lastIndexOf('/'), sent.lastIndexOf('\\')) + 1).strip();
        if (name.isEmpty()) {
            return "bill";
        }
        return name.length() > LONGEST_NAME ? name.substring(name.length() - LONGEST_NAME) : name;
    }
}

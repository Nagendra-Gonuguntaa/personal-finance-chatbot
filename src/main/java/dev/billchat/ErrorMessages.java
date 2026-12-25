package dev.billchat;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.MultipartException;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

/**
 * Turns every failure into the standard JSON for errors, ProblemDetail, whose "detail" the page shows as it is. The
 * parent class already does this for Spring's own errors, such as an unknown address.
 */
@RestControllerAdvice
class ErrorMessages extends ResponseEntityExceptionHandler {

    static final String AI_FAILED = "The AI service didn't answer properly. Gemini's free tier has a limit per minute "
            + "and per day, so try again in a minute. If it keeps failing, check that GEMINI_API_KEY is set.";

    private static final Logger log = LoggerFactory.getLogger(ErrorMessages.class);

    /** The file arrived safely, but it can't be used as a bill. */
    @ExceptionHandler
    ProblemDetail unusableFile(BillFileException e) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.UNPROCESSABLE_CONTENT, e.getMessage());
    }

    /** A request to add a bill that carries no file. The page never sends one, but anyone can write their own. */
    @ExceptionHandler
    ProblemDetail noFile(MultipartException e) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, "Please choose a file to add.");
    }

    @ExceptionHandler
    ProblemDetail anythingElse(RuntimeException e) {
        // Logs the kind of failure only. The full message could repeat text from a bill.
        log.warn("A request failed: {}", e.getClass().getName());
        return ProblemDetail.forStatusAndDetail(HttpStatus.BAD_GATEWAY, AI_FAILED);
    }

    @Override
    protected ResponseEntity<Object> handleMaxUploadSizeExceededException(MaxUploadSizeExceededException e,
            HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        return handleExceptionInternal(e, ProblemDetail.forStatusAndDetail(status, BillTextReader.TOO_BIG), headers,
                status, request);
    }
}

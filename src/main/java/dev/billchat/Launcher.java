package dev.billchat;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.file.Path;
import java.time.Duration;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

/** Starts the chat window or the scoring run, depending on billchat.mode. */
@Component
class Launcher implements ApplicationRunner {

    private final BillService service;
    private final String mode;
    private final Duration pause;

    Launcher(BillService service, @Value("${billchat.mode}") String mode,
            @Value("${billchat.eval-pause}") Duration pause) {
        this.service = service;
        this.mode = mode;
        this.pause = pause;
    }

    @Override
    public void run(ApplicationArguments args) throws Exception {
        switch (mode) {
            case "chat" -> new ChatWindow(service, new BufferedReader(new InputStreamReader(System.in)), System.out).run();
            case "eval" -> new Evaluation(service, pause, System.out).run(Path.of("sample-bills"));
            case "none" -> { }
            default -> throw new IllegalArgumentException("billchat.mode must be chat, eval or none, not " + mode);
        }
    }
}

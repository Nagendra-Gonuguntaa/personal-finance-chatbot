package dev.billchat;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.file.Path;
import java.time.Duration;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

/** Starts the terminal chat or the scoring run, depending on billchat.mode. The web page starts by itself. */
@Component
class Launcher implements ApplicationRunner {

    private final BillService service;
    private final String mode;
    private final Duration pause;
    private final int port;

    Launcher(BillService service, @Value("${billchat.mode}") String mode,
            @Value("${billchat.eval-pause}") Duration pause, @Value("${server.port}") int port) {
        this.service = service;
        this.mode = mode;
        this.pause = pause;
        this.port = port;
    }

    @Override
    public void run(ApplicationArguments args) throws Exception {
        switch (mode) {
            case "web" -> System.out.println("The bill chatbot is running at http://localhost:" + port);
            case "terminal" -> new ChatWindow(service, new BufferedReader(new InputStreamReader(System.in)), System.out).run();
            case "eval" -> new Evaluation(service, pause, System.out).run(Path.of("sample-bills"));
            case "none" -> { }
            default -> throw new IllegalArgumentException("billchat.mode must be web, terminal, eval or none, not " + mode);
        }
    }
}

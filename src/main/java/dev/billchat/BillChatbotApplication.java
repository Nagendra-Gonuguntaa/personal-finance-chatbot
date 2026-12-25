package dev.billchat;

import java.time.Clock;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;

@SpringBootApplication
public class BillChatbotApplication {

    public static void main(String[] args) {
        SpringApplication.run(BillChatbotApplication.class, args);
    }

    /** "Today" comes from here, so tests can choose the date. */
    @Bean
    Clock clock() {
        return Clock.systemDefaultZone();
    }
}

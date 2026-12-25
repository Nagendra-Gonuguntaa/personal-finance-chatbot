package dev.billchat;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;

/** Runs the real app with StandInAi in place of Gemini and an empty database in memory: ./mvnw spring-boot:test-run */
public class StandInApplication {

    public static void main(String[] args) {
        System.setProperty("spring.datasource.url", "jdbc:h2:mem:stand-in");
        System.out.println("Using a stand-in for Gemini. It only knows the sample bills.");
        SpringApplication.from(BillChatbotApplication::main).with(StandIns.class).run(args);
    }

    /** "Primary" makes Spring choose this over the class that calls Gemini. */
    @TestConfiguration
    static class StandIns {

        @Bean
        @Primary
        StandInAi standInAi() {
            return new StandInAi();
        }
    }
}

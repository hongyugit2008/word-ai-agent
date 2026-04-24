package com.wordAI.wordAIprocessorApp;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableAsync;

@SpringBootApplication
@EnableAsync
public class WordAIprocessorAppApplication {

    public static void main(String[] args) {
        SpringApplication.run(WordAIprocessorAppApplication.class, args);
    }

}
package com.example.pollapp;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class PollappApplication {
    public static void main(String[] args) {
        SpringApplication.run(PollappApplication.class, args);
    }
}
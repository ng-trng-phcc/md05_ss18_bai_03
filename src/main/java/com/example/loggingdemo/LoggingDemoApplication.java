package com.example.loggingdemo;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
@SpringBootApplication(scanBasePackages = {"com.example.loggingdemo", "com.storex.payment"})
public class LoggingDemoApplication {
    public static void main(String[] args) { SpringApplication.run(LoggingDemoApplication.class, args); }
}

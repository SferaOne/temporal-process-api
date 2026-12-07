package dev.temporalwork.pusher;

import dev.temporalwork.processrest.ProcessApiConfiguration;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Import;

@SpringBootApplication
@Import(ProcessApiConfiguration.class)
public class Pusher {
    public static void main(String[] args) {
        SpringApplication.run(Pusher.class, args);
    }
}

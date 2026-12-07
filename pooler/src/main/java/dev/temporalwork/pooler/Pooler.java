package dev.temporalwork.pooler;

import dev.temporalwork.processrest.ProcessApiConfiguration;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Import;

@SpringBootApplication
@Import(ProcessApiConfiguration.class)
public class Pooler {
    public static void main(String[] args) {
        SpringApplication.run(Pooler.class, args);
    }
}

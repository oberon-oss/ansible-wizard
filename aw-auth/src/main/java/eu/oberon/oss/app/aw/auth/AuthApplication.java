package eu.oberon.oss.app.aw.auth;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.ConfigurableApplicationContext;

@SpringBootApplication
public class AuthApplication {

    static void main(String[] args) {
        ConfigurableApplicationContext context = SpringApplication.run(AuthApplication.class, args);
        if (java.util.Arrays.asList(args).contains("--reset-aw-admin-password")) {
            context.close();
        }
    }

}

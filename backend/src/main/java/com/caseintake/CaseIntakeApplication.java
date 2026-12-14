package com.caseintake;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;
import org.springframework.context.ConfigurableApplicationContext;

import java.util.Arrays;

/**
 * One application, two uses:
 * <ul>
 *   <li>no --mode (or --mode=server): the REST API for the review UI;</li>
 *   <li>--mode=extract or --mode=replay: the extraction pipeline, which runs once and exits.</li>
 * </ul>
 */
@SpringBootApplication
@ConfigurationPropertiesScan
public class CaseIntakeApplication {

    public static void main(String[] args) {
        SpringApplication app = new SpringApplication(CaseIntakeApplication.class);
        boolean pipeline = Arrays.stream(args).anyMatch(a -> a.startsWith("--mode=") && !a.equals("--mode=server"));
        if (pipeline) {
            app.setWebApplicationType(WebApplicationType.NONE);
            ConfigurableApplicationContext context = app.run(args);
            System.exit(SpringApplication.exit(context));
        }
        app.run(args);
    }
}

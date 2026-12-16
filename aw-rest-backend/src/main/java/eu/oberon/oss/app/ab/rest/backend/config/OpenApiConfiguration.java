package eu.oberon.oss.app.ab.rest.backend.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfiguration {

    @Bean
    public OpenAPI ansibleWizardOpenApi() {
        return new OpenAPI()
                .info(new Info()
                        .title("Ansible Wizard REST API")
                        .version("v1")
                        .description("REST API for Ansible Wizard."));
    }
}
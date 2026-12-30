package eu.oberon.oss.app.aw.errorhandling;

import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;

@AutoConfiguration
@Import(DefaultExceptionHandler.class)
public class ErrorHandlingAutoConfiguration {

    @Bean
    @ConditionalOnMissingBean
    ErrorResponseFactory errorResponseFactory() {
        return new ErrorResponseFactory();
    }

    @Bean
    @ConditionalOnMissingBean
    RestAuthenticationEntryPoint restAuthenticationEntryPoint(ErrorResponseFactory errorResponseFactory) {
        return new RestAuthenticationEntryPoint(errorResponseFactory);
    }

    @Bean
    @ConditionalOnMissingBean
    RestAccessDeniedHandler restAccessDeniedHandler(ErrorResponseFactory errorResponseFactory) {
        return new RestAccessDeniedHandler(errorResponseFactory);
    }
}
package com.service.product.common.i18n;

import java.util.List;
import java.util.Locale;

import org.springframework.context.MessageSource;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.support.ResourceBundleMessageSource;
import org.springframework.validation.beanvalidation.LocalValidatorFactoryBean;
import org.springframework.web.servlet.i18n.AcceptHeaderLocaleResolver;

/**
 * i18n theo header {@code Accept-Language} (vi, en; mặc định en).
 * <ul>
 *   <li>Message lỗi: {@code i18n/messages_{vi,en}.properties}, key {@code error.<domain>.<snake_case>}.</li>
 *   <li>Validation: annotation dùng {@code {validation.<rule>}}, được dịch qua cùng MessageSource,
 *       nên {@code ErrorResponse.fields} cũng theo ngôn ngữ của request.</li>
 * </ul>
 */
@Configuration
public class MessageConfig {

    @Bean
    public MessageSource messageSource() {
        ResourceBundleMessageSource source = new ResourceBundleMessageSource();
        source.setBasename("i18n/messages");
        source.setDefaultEncoding("UTF-8");
        source.setFallbackToSystemLocale(false);
        return source;
    }

    @Bean
    public AcceptHeaderLocaleResolver localeResolver() {
        AcceptHeaderLocaleResolver resolver = new AcceptHeaderLocaleResolver();
        resolver.setSupportedLocales(List.of(Locale.ENGLISH, Locale.of("vi")));
        resolver.setDefaultLocale(Locale.ENGLISH);
        return resolver;
    }

    /** Bean Validation dịch message {@code {key}} qua MessageSource theo locale của request. */
    @Bean
    public LocalValidatorFactoryBean validator(MessageSource messageSource) {
        LocalValidatorFactoryBean validator = new LocalValidatorFactoryBean();
        validator.setValidationMessageSource(messageSource);
        return validator;
    }
}

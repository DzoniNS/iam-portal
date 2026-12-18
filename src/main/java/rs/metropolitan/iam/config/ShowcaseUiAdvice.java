package rs.metropolitan.iam.config;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Profile;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;

@ControllerAdvice
@Profile("dev & !prod & !test")
@ConditionalOnProperty(name="iam.showcase.enabled", havingValue="true")
public class ShowcaseUiAdvice {
    @ModelAttribute("showcase") public boolean showcase() { return true; }
}

package rs.metropolitan.iam.common;

import jakarta.validation.Validator;
import org.springframework.stereotype.Component;
import java.nio.charset.StandardCharsets;

@Component
public class InputValidation {
    private final Validator validator;
    public InputValidation(Validator validator) { this.validator = validator; }

    public void validate(Object form) {
        if (form == null || !validator.validate(form).isEmpty()) {
            throw new BusinessException("Proverite obavezna polja i dozvoljene dužine.");
        }
    }

    public static void password(String password) {
        if (password == null || password.isBlank() || password.length() < 12
                || password.getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new BusinessException("Lozinka mora imati najmanje 12 znakova i najviše 72 UTF-8 bajta.");
        }
    }

    public static String search(String text) {
        String result = text == null ? "" : text.trim();
        if (result.length() > 200) throw new BusinessException("Pretraga je predugačka.");
        return result;
    }

    public static int page(int page) {
        if (page < 0 || page > 100000) throw new BusinessException("Broj stranice mora biti između 0 i 100000.");
        return page;
    }
}

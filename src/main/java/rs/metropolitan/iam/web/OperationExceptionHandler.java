package rs.metropolitan.iam.web;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import rs.metropolitan.iam.common.BusinessException;

@ControllerAdvice(annotations = Controller.class)
public class OperationExceptionHandler {
    @ExceptionHandler(BusinessException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    String business(BusinessException exception, Model model) {
        model.addAttribute("message", exception.getMessage());
        return "operation-error";
    }

    @ExceptionHandler({DataIntegrityViolationException.class, org.springframework.dao.OptimisticLockingFailureException.class})
    @ResponseStatus(HttpStatus.CONFLICT)
    String conflict(Model model) {
        // Do not expose SQL, hashes or rejected values from a database exception.
        model.addAttribute("message", "Izmena nije sačuvana zbog konflikta podataka. Osvežite stranicu.");
        return "operation-error";
    }
}

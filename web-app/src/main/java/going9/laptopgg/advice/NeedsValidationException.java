package going9.laptopgg.advice;

import going9.laptopgg.catalog.InvalidCommandException;

import java.util.List;

public class NeedsValidationException extends InvalidCommandException {
    private final List<String> errors;

    public NeedsValidationException(List<String> errors) {
        super(String.join(" ", errors));
        this.errors = List.copyOf(errors);
    }

    public List<String> errors() {
        return errors;
    }
}

package com.dervarex.minified.utils.cli;

import java.util.List;
import org.apiguardian.api.API;

/**
 * Result of {@link Parser#tryParse(String[])}
 * @param helpRequested if the help argument was given, or no arguments at all
 * @param errors messages for unknown arguments and missing values
 */
@API(status = API.Status.EXPERIMENTAL)
public record ParseResult(boolean helpRequested, List<String> errors) {
    public ParseResult {
        errors = List.copyOf(errors);
    }

    /**
     * @return if there are no errors, also true if help was requested
     */
    public boolean isSuccess() {
        return errors.isEmpty();
    }
}

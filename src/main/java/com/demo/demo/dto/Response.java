package com.demo.demo.dto;

import lombok.Getter;
import lombok.Setter;

import java.io.Serial;
import java.util.ArrayList;
import java.util.Collection;

public class Response extends TransferObject {
    @Serial
    private static final long serialVersionUID = 1L;

    @Getter
    @Setter
    private String status;  // SAVED, PENDING_APPROVAL, ERROR

    @Getter
    @Setter
    private String message;  // Additional message for status

    @Getter
    private Collection<String> errors;

    public void addError(final String error) {
        if (error != null && !error.isEmpty()) {
            if (errors == null) {
                errors = new ArrayList<>();
            }

            errors.add(error);
        }
    }
}

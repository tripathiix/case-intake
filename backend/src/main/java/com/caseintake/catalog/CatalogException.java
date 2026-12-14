package com.caseintake.catalog;

/** The catalog file is missing, unreadable, or describes something the code does not support. */
public class CatalogException extends RuntimeException {
    public CatalogException(String message) {
        super(message);
    }

    public CatalogException(String message, Throwable cause) {
        super(message, cause);
    }
}

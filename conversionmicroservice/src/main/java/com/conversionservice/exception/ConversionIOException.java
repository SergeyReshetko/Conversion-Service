package com.conversionservice.exception;

import java.io.IOException;

public class ConversionIOException extends IOException {
    public ConversionIOException(String message) {
        super(message);
    }
}

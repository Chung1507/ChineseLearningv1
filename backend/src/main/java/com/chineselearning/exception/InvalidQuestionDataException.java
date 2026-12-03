package com.chineselearning.exception;

public class InvalidQuestionDataException extends IllegalStateException {
    public InvalidQuestionDataException(String message) {
        super(message);
    }
}

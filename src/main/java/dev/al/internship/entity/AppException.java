package dev.al.internship.entity;

public class AppException extends RuntimeException {
    private final String errorCode;
    private final int statusCode;

    public AppException(String message) {
        super(message);
        this.errorCode = null;
        this.statusCode = 500;
    }

    public AppException(String message, String errorCode) {
        super(message);
        this.errorCode = errorCode;
        this.statusCode = 500;
    }

    public AppException(String message, String errorCode, int statusCode) {
        super(message);
        this.errorCode = errorCode;
        this.statusCode = statusCode;
    }

    public String getErrorCode() {
        return errorCode;
    }

    public int getStatusCode() {
        return statusCode;
    }
}

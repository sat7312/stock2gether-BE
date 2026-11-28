package com.back.stock2gether.global.exception;

// Refresh Token이 없거나 만료됐거나, 이미 다른 요청이 교체한 경우
public class InvalidRefreshTokenException extends RuntimeException {

    public InvalidRefreshTokenException(String message) {
        super(message);
    }
}

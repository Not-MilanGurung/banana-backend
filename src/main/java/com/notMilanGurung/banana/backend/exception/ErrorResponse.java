package com.notMilanGurung.banana.backend.exception;

import org.springframework.http.HttpStatus;

public class ErrorResponse extends Exception {
  private final HttpStatus statusCode;
  private final String error;

  public HttpStatus getStatusCode() { return this.statusCode; }
  public String getError() { return this.error; }

  public ErrorResponse(HttpStatus statusCode, String message) {
    this(statusCode, "Error Encountered", message);
  }

  public ErrorResponse(HttpStatus statusCode, String error, String message) {
    super(message);
    this.statusCode = statusCode;
    this.error = error;
  }
}

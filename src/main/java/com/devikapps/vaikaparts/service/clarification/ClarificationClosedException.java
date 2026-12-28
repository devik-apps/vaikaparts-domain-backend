package com.devikapps.vaikaparts.service.clarification;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

@ResponseStatus(HttpStatus.CONFLICT)
public class ClarificationClosedException extends RuntimeException {
  public ClarificationClosedException(String message) {
    super(message);
  }
}

package com.devikapps.vaikaparts.service.event;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;

import com.devikapps.vaikaparts.event.model.DummyEvent;
import org.junit.jupiter.api.Test;

class DummyEventServiceTest {
  @Test
  void acceptsDummyEventWithoutFailing() {
    var service = new DummyEventService();

    assertDoesNotThrow(() -> service.accept(new DummyEvent("test-event", 5)));
  }
}

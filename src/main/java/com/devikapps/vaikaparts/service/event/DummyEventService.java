package com.devikapps.vaikaparts.service.event;

import com.devikapps.vaikaparts.event.model.DummyEvent;
import java.util.function.Consumer;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

/** Consumes health-check events without changing application state. */
@Slf4j
@Service
public class DummyEventService implements Consumer<DummyEvent> {

  @Override
  public void accept(DummyEvent event) {
    log.info("Consumed dummy health event {}", event.getUuid());
  }
}

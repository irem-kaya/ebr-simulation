package com.ebr.simulation.common.time;

import java.time.Instant;
import org.springframework.stereotype.Component;

@Component
public class ServerClock {

    public Instant now() {
        return Instant.now();
    }
}

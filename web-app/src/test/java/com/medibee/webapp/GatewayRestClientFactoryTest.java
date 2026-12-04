package com.medibee.webapp;

import static org.junit.jupiter.api.Assertions.assertNotNull;

import com.medibee.webapp.common.GatewayRestClientFactory;
import org.junit.jupiter.api.Test;

class GatewayRestClientFactoryTest {

    @Test
    void createsConfiguredRestClient() {
        GatewayRestClientFactory factory = new GatewayRestClientFactory("http://localhost:8080");
        assertNotNull(factory.createClient());
    }
}

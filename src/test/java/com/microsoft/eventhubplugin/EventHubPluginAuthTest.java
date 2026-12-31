package com.microsoft.eventhubplugin;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.apache.jmeter.samplers.SampleResult;
import org.junit.jupiter.api.Test;

class EventHubPluginAuthTest {

    @Test
    void samplerRoundTripsAuthenticationProperties() {
        EventHubPlugin sampler = new EventHubPlugin();
        sampler.setEventHubConnectionVarName("EVENT_HUB_CONNECTION");
        sampler.setEventHubNamespace("example.servicebus.windows.net");
        sampler.setEventHubName("example-hub");
        sampler.setLiquidTemplateFileName("payload.liquid");
        sampler.setUseManagedIdentity(true);

        assertEquals("EVENT_HUB_CONNECTION", sampler.getEventHubConnectionVarName());
        assertEquals("example.servicebus.windows.net", sampler.getEventHubNamespace());
        assertEquals("example-hub", sampler.getEventHubName());
        assertEquals("payload.liquid",
                sampler.getPropertyAsString(EventHubPlugin.LIQUID_TEMPLATE_FILENAME));
        assertEquals(true, sampler.getUseManagedIdentity());
    }

    @Test
    void missingConnectionStringFailsWithoutSamplerSecretData() {
        EventHubPlugin sampler = new EventHubPlugin();
        sampler.setName("credential-safety");
        sampler.setUseManagedIdentity(false);
        sampler.setEventHubConnectionVarName(
                "LOAD_TEST_CONNECTION_STRING_THAT_MUST_NOT_EXIST");
        sampler.setEventHubName("example-hub");

        SampleResult result = sampler.sample(null);

        assertFalse(result.isSuccessful());
        assertNotNull(result.getSamplerData());
        assertTrue(result.getEndTime() >= result.getStartTime());
    }

    @Test
    void invalidConnectionStringIsNotExposedInSampleResult() {
        EventHubPlugin sampler = new EventHubPlugin();
        sampler.setName("credential-safety");
        sampler.setUseManagedIdentity(false);
        // Set by the surefire configuration in pom.xml
        sampler.setEventHubConnectionVarName("INVALID_EVENT_HUB_CONNECTION");
        sampler.setEventHubName("example-hub");
        assertNotNull(System.getenv("INVALID_EVENT_HUB_CONNECTION"));

        SampleResult result = sampler.sample(null);

        assertFalse(result.isSuccessful());
        String recorded = result.getSamplerData() + result.getResponseMessage()
                + result.getResponseDataAsString();
        assertFalse(recorded.contains("secret-sentinel-value"));
    }

    @Test
    void rejectsEventThatCannotBeAddedToBatch() {
        IllegalStateException error = assertThrows(
                IllegalStateException.class,
                () -> EventHubPlugin.ensureEventAdded(false));
        assertTrue(error.getMessage().contains("could not accept"));
    }
}

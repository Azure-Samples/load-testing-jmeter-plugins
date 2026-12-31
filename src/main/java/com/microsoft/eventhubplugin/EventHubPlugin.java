package com.microsoft.eventhubplugin;

import java.util.Arrays;
import java.util.Set;
import java.util.HashSet;

import org.apache.jmeter.config.ConfigTestElement;
import org.apache.jmeter.samplers.AbstractSampler;
import org.apache.jmeter.samplers.Entry;
import org.apache.jmeter.samplers.SampleResult;
import org.apache.jmeter.testelement.TestElement;
import org.apache.jmeter.testelement.property.BooleanProperty;
import org.apache.jmeter.testelement.property.StringProperty;
import org.apache.jmeter.testelement.TestStateListener;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.azure.messaging.eventhubs.*;
import com.azure.messaging.eventhubs.models.CreateBatchOptions;
import com.azure.core.amqp.exception.AmqpException;
import com.azure.identity.DefaultAzureCredentialBuilder;

public class EventHubPlugin extends AbstractSampler implements TestStateListener {

    private static final Logger log = LoggerFactory.getLogger(EventHubPlugin.class);

    private static final Set<String> APPLIABLE_CONFIG_CLASSES = new HashSet<>(
            Arrays.asList(
                    "org.apache.jmeter.config.gui.SimpleConfigGui"));

    public static final String LIQUID_TEMPLATE_FILENAME = "liquidTemplateFileName";
    public static final String EVENT_HUB_CONNECTION_VAR_NAME = "eventHubConnectionVarName";
    public static final String EVENT_HUB_NAMESPACE = "eventHubNamespace";
    public static final String EVENT_HUB_NAME = "eventHubName";
    public static final String USE_MANAGED_IDENTITY = "useManagedIdentity";

    private MessageRenderer messageRenderer = null;
    private String templateFileName = null;

    public EventHubPlugin() {
        super();
    }

    static void ensureEventAdded(boolean accepted) {
        if (!accepted) {
            throw new IllegalStateException(
                    "The Event Hubs batch could not accept the rendered event.");
        }
    }

    public void setUseManagedIdentity(boolean useManagedIdentity) {
        setProperty(new BooleanProperty(USE_MANAGED_IDENTITY, useManagedIdentity));
    }

    public boolean getUseManagedIdentity() {
        return getPropertyAsBoolean(USE_MANAGED_IDENTITY);
    }

    public void setEventHubConnectionVarName(String eventHubConnectionVarName) {
        setProperty(new StringProperty(EVENT_HUB_CONNECTION_VAR_NAME, eventHubConnectionVarName));
    }

    public String getEventHubConnectionVarName() {
        return getPropertyAsString(EVENT_HUB_CONNECTION_VAR_NAME);
    }

    public void setEventHubNamespace(String eventHubNamespace) {
        setProperty(new StringProperty(EVENT_HUB_NAMESPACE, eventHubNamespace));
    }

    public String getEventHubNamespace() {
        return getPropertyAsString(EVENT_HUB_NAMESPACE);
    }

    public void setEventHubName(String eventHubName) {
        setProperty(new StringProperty(EVENT_HUB_NAME, eventHubName));
    }

    public String getEventHubName() {
        return getPropertyAsString(EVENT_HUB_NAME);
    }

    public void setLiquidTemplateFileName(String liquidTemplateFileName) {
        setProperty(new StringProperty(LIQUID_TEMPLATE_FILENAME, liquidTemplateFileName));
    }

    public String getLiquidTemplateFileName() {
        if (templateFileName == null) {
            templateFileName = getPropertyAsString(LIQUID_TEMPLATE_FILENAME);
            messageRenderer = new MessageRenderer(templateFileName);
        }

        return templateFileName;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public SampleResult sample(Entry e) {
        boolean isSuccessful = false;
        boolean timingStarted = false;
        boolean timingEnded = false;

        SampleResult res = new SampleResult();
        res.setSampleLabel(this.getName());

        String threadName = Thread.currentThread().getName();
        String responseMessage = "";
        String requestBody = "";
        long bytes = 0;
        long sentBytes = 0;

        EventHubProducerClient producer = null;
        EventHubClientBuilder producerBuilder = new EventHubClientBuilder();

        try {
            if (getUseManagedIdentity()) {
                requestBody = "EventHub Connection String: Using Managed Identity";

                log.info("Using Managed Identity for EventHub " + getEventHubNamespace() + "/" + getEventHubName());

                producerBuilder.credential(getEventHubNamespace(),
                    getEventHubName(),
                    new DefaultAzureCredentialBuilder().build());
            } else {
                String connectionStringVarName = getEventHubConnectionVarName();
                requestBody = "EventHub Connection String Var Name: ".concat(connectionStringVarName);
    
                final String connectionString = System.getenv(connectionStringVarName);
                if (connectionString == null || connectionString.trim().isEmpty()) {
                    throw new IllegalStateException(
                            "Environment variable for the Event Hubs connection string is not set: "
                                    + connectionStringVarName);
                }

                log.info("Using Connection String for EventHub " + getEventHubName());

                producerBuilder = producerBuilder.connectionString(connectionString, getEventHubName());
            }

            producer = producerBuilder.buildProducerClient();

            // prepare a batch of events to send to the event hub
            CreateBatchOptions batchOptions = new CreateBatchOptions();
            EventDataBatch batch = producer.createBatch(batchOptions);
            int msgCount = 1;
            String liquidFileName = getLiquidTemplateFileName();
            requestBody = requestBody.concat("\n")
                    .concat("Liquid Template File: ").concat(liquidFileName);

            String msg = messageRenderer.Render();
            requestBody = requestBody.concat("\n\n")
                    .concat("[Event data #").concat(String.valueOf(msgCount)).concat("]\n")
                    .concat("Body: ").concat(msg);
            EventData eventData = new EventData(msg);

            ensureEventAdded(batch.tryAdd(eventData));

            bytes = batch.getSizeInBytes();

            res.sampleStart(); // Start timing
            timingStarted = true;
            // send the batch of events to the event hub
            producer.send(batch);
            log.info("Request has been sent");

            sentBytes = batch.getSizeInBytes();
            res.latencyEnd();

            res.setDataType(SampleResult.TEXT);

            responseMessage = "OK";
            isSuccessful = true;
            res.sampleEnd(); // End timing
            timingEnded = true;
        } catch (AmqpException ex) {
            log.error("Error calling {} sampler: {}",
                    threadName, ex.getClass().getSimpleName());
            if (ex.isTransient()) {
                responseMessage = "A transient error occurred in ".concat(threadName)
                        .concat(" sampler. Please try again later.\n");
            } else {
                responseMessage = "An Event Hubs AMQP error occurred in "
                        .concat(threadName).concat(" sampler.\n");
            }
            res.setResponseData(responseMessage, "UTF-8");
        } catch (Exception ex) {
            responseMessage = "Event Hubs sampler failed: "
                    .concat(ex.getClass().getSimpleName());
            res.setResponseData(responseMessage, "UTF-8");
            log.error("Error calling {} sampler: {}",
                    threadName, ex.getClass().getSimpleName());
        } finally {
            if (producer != null) {
                try {
                    producer.close();
                } catch (Exception ex) {
                    if (isSuccessful) {
                        isSuccessful = false;
                        responseMessage = "Event Hubs sampler failed while closing the producer";
                        res.setResponseData(responseMessage, "UTF-8");
                    }
                    log.error("Error closing producer in {} sampler: {}",
                            threadName, ex.getClass().getSimpleName());
                }
            }
            if (!timingStarted) {
                res.sampleStart();
                timingStarted = true;
            }
            if (!timingEnded) {
                res.sampleEnd();
                timingEnded = true;
            }
            res.setSamplerData(requestBody); // Request Body
            res.setBytes(bytes);
            res.setSentBytes(sentBytes);
            res.setResponseMessage(responseMessage);
        }

        res.setSuccessful(isSuccessful);
        return res;
    }

    @Override
    public void testStarted() {
        testStarted(""); // $NON-NLS-1$
    }

    @Override
    public void testEnded() {
        testEnded(""); // $NON-NLS-1$
    }

    @Override
    public void testStarted(String host) {
        // ignored
    }

    // Ensure any remaining contexts are closed
    @Override
    public void testEnded(String host) {

    }

    /**
     * @see org.apache.jmeter.samplers.AbstractSampler#applies(org.apache.jmeter.config.ConfigTestElement)
     */
    @Override
    public boolean applies(ConfigTestElement configElement) {
        String guiClass = configElement.getProperty(TestElement.GUI_CLASS).getStringValue();
        return APPLIABLE_CONFIG_CLASSES.contains(guiClass);
    }
}
## Azure Load Testing Plugins Changelog

# Unreleased

*Breaking changes*
* The plugin now requires Java 17 and is built against JMeter 5.6.3
* The sample JMX reads its settings from JMeter properties, uses a connection string unless `useManagedIdentity=true`, and sends one event by default

*Features*
* Event Hubs namespace and managed identity settings in the JMeter GUI
* Sample `loadtest.properties` file for Azure Load Testing
* Dev container with Java 17, Maven, JMeter 5.6.3, and the Azure CLI

*Fixes*
* The connection string no longer appears in sampler data, and error details are no longer copied into results and logs
* A missing connection string variable or a rejected event now fails the sample

# 1.0.0 (2023-02-23)

*Features*
* Eventhub plugin v1.0 that be used to render a predefined liquid template to construct a event data payload

# Azure Load Testing Plugins

This document explains how to use the plugins designed for Azure services in Azure load testing or JMeter servers.

## Load Testing

JMeter or JME is an open-source Java-based load testing framework that is
easily extendible. The load test can be executed in GUI and non GUI mode. In GUI mode, JMeter needs to setup in a VM or local dev environment.
In non-GUI mode, we pass all required components along with a JMX file and then the server will execute the load as per specified steps in JMX file.

### How to setup JMeter in GUI mode

This setup instruction is only for Mac but JMeter can also easily be installed in Windows.

1. Install Microsoft build of OpenJDK from [here](https://www.microsoft.com/openjdk)
1. Download JMeter 5.6.3 from the [Apache archive](https://archive.apache.org/dist/jmeter/binaries/). `brew install jmeter` also works, but it can install a different version.
1. Run `jmeter` to load Jmeter GUI application for running load testing in local dev environment.
1. Load JMX file and provide thread group and plugin configuration variables using GUI and run the test.

### Build and install the plugin

Java 17 and Maven 3 are required for reproducible builds:

```bash
mvn clean package
cp target/loadtestplugins-1.0.jar <JMETER_HOME>/lib/ext/loadtestplugins-1.0.jar
```

Keep the liquid template in the same folder as the JMX file, as in [the sample folder](/samples/eventhubplugin/). After changing the source or dependencies, update the sample JAR with the rebuilt one.

The supplied JMX defaults to one thread and one iteration and has no real namespace or hub. For a bounded run, supply values through JMeter properties:

```bash
jmeter -n -t samples/eventhubplugin/LoadTest.jmx \
  -Jthreads=1 \
  -JuseManagedIdentity=true \
  -JeventHubNamespace=<fully-qualified-namespace> \
  -JeventHubName=<event-hub-name>
```

Managed identity is the recommended way to authenticate. On your own machine or in the dev container, `useManagedIdentity=true` signs in with your developer credentials, so run `az login` first and give your account the `Azure Event Hubs Data Sender` role. In Azure Load Testing, the resource's managed identity needs that role (see [below](#how-to-enable-managed-identity-in-azure-load-testing)).

To use a connection string locally instead, set the `EventHubConnectionString` environment variable before starting JMeter. Don't write the connection string into the JMX file. The plugin reads it only from an environment variable; it doesn't retrieve secrets from Azure Key Vault.

Saving the sample plan from the JMeter GUI replaces the `${__P(useManagedIdentity,false)}` expression with the checkbox value.

The plugin requires Java 17 and JMeter 5.6.3.

### How to setup Visual Studio Code for Eventhub plugin development

The repository includes a [dev container](/.devcontainer/devcontainer.json) with Java 17, Maven, JMeter 5.6.3, and the Azure CLI. It links the built JAR into JMeter, so run `mvn clean package` and then run JMeter; no copying is needed.

To set up the environment without the dev container:

1. Install Maven extension for Java from Microsoft
1. Use Maven extensions to build Jar file for Eventhub plugin.
1. Edit plugin source code and compile the code using Maven.
1. Manually copy the shaded Jar file (`loadtestplugins-1.0.jar`) to JMeter's `<JMETER_HOME>/lib/ext` directory.
1. Run `jmeter` locally and open and run JMX file same as before. JMX file has a reference to GUI class and sampler class resided in the JAR file.
Note that this folder can be different based on brew and JMeter version.

### How to use plugin in GUI mode to design a JMX file

In order to use the plugin, copy the JAR file to `<JMETER_HOME>/lib/ext` as described in the previous section and restart JMeter.
To add the sampler to a JMX file by hand, place the following lines inside the thread group's `hashTree`:

```xml
<com.microsoft.eventhubplugin.EventHubPlugin guiclass="com.microsoft.eventhubplugin.EventHubPluginGui" testclass="com.microsoft.eventhubplugin.EventHubPlugin" testname="Azure Event Hubs Sampler" enabled="true">
  <boolProp name="useManagedIdentity">false</boolProp>
  <stringProp name="eventHubConnectionVarName">EventHubConnectionString</stringProp>
  <stringProp name="eventHubName">telemetry-data-changed-eh</stringProp>
  <stringProp name="liquidTemplateFileName">StreamingDataTemplate.liquid</stringProp>
</com.microsoft.eventhubplugin.EventHubPlugin>
<hashTree/>
```

Then open the JMX file in the JMeter GUI, edit the settings, define all required steps for your load testing, and
add any other JMeter plugins as needed.

The plugin has these settings:

1. `useManagedIdentity`: `true` to authenticate with Microsoft Entra ID, `false` to use a connection string.
1. `eventHubNamespace`: fully qualified namespace, such as `<name>.servicebus.windows.net`. Used with managed identity.
1. `eventHubConnectionVarName`: name of the environment variable that holds the connection string. Used when `useManagedIdentity` is `false`.
1. `eventHubName`: name of the event hub in the namespace.
1. `liquidTemplateFileName`: liquid template file, relative to the JMX file, that the plugin renders into the event payload
([more about liquid template](https://shopify.github.io/liquid/)).
Here is an example of [a JMX](/samples/eventhubplugin/LoadTest.jmx)
and [a liquid template](/samples/eventhubplugin/StreamingDataTemplate.liquid) files.

### How to use Eventhub plugin in Azure Load Testing

After completing the JMX file and testing it using in GUI mode, upload the JMX file along with the plugin JAR (for the sample, [`loadtestplugins-1.0.jar`](/samples/eventhubplugin/loadtestplugins-1.0.jar)) and the liquid template to Azure load test and
then follow the steps provided [here](https://learn.microsoft.com/en-us/azure/load-testing/quickstart-create-and-run-load-test) to setup Azure load testing.

The [sample JMX](/samples/eventhubplugin/LoadTest.jmx) reads its settings from JMeter properties and uses a connection string unless told otherwise.
To run it with managed identity, copy [`loadtest.properties.sample`](/samples/eventhubplugin/loadtest.properties.sample) to `loadtest.properties` and replace the placeholders:

```properties
eventHubNamespace=<namespace-name>.servicebus.windows.net
eventHubName=<event-hub-name>
useManagedIdentity=true
threads=1
```

Upload it with the other files and set its **File relevance** to **User properties**.

#### How to enable Managed Identity in Azure Load Testing

Using Managed Identity over Connection Strings is a best practice for enhanced security and manageability. Follow these steps to enable Managed Identity:

1. Set `useManagedIdentity` and `eventHubNamespace`. With the sample JMX, use the properties file above. In your own JMX file, you can set them directly:

    ```xml
    <com.microsoft.eventhubplugin.EventHubPlugin guiclass="com.microsoft.eventhubplugin.EventHubPluginGui" testclass="com.microsoft.eventhubplugin.EventHubPlugin" testname="Azure Event Hubs Sampler" enabled="true">
      <boolProp name="useManagedIdentity">true</boolProp>
      <stringProp name="eventHubNamespace">telemetry-ehn.servicebus.windows.net</stringProp>
      <stringProp name="eventHubName">telemetry-data-changed-eh</stringProp>
      <stringProp name="liquidTemplateFileName">StreamingDataTemplate.liquid</stringProp>
    </com.microsoft.eventhubplugin.EventHubPlugin>
    <hashTree/>
    ```

1. Turn on the system-assigned identity of your load testing resource. In the Azure portal, open the Azure Load Testing resource (not the test), go to **Settings** > **Identity** > **System assigned**, set **Status** to **On**, and select **Save**. See [managed identities in Azure Load Testing](https://learn.microsoft.com/en-us/azure/load-testing/how-to-use-a-managed-identity?tabs=azure-portal) for details.

    If you skip this step, the test fails with `The provided engine builtin identity SystemAssigned is not enabled over the resource.`

1. Give that identity permission to send events. On your Event Hubs namespace, go to **Access control (IAM)** > **Add role assignment**, select the `Azure Event Hubs Data Sender` role, choose **Managed identity**, and pick your load testing resource. The role can take a few minutes to take effect. Here is an example of how it looks after setting the role assignments:

    ![managed-identity-assigned-roles.png](./assets/managed-identity-assigned-roles.png)

1. When configuring the test, open the **Test plan** tab and set the managed identity for authentication scenarios to **System-assigned**.

#### Check the results

With the sample settings, a successful run sends one event: one request with 0% errors, and one more incoming message on the event hub. If the request fails, download the logs from the test run and check the engine worker log. An `onTransportError` with `proton:io`, followed by `RetryExhaustedException`, means the engine couldn't connect. Check that `eventHubNamespace` is your real namespace and not the placeholder, and that the namespace allows connections from Azure Load Testing.

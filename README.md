# Azure Load Testing Plugins

This document explains how to use the plugins designed for Azure services in Azure load testing or JMeter servers.

## Load Testing

JMeter or JME is an open-source Java-based load testing framework that is
easily extendible. The load test can be executed in GUI and non GUI mode. In GUI mode, JMeter needs to setup in a VM or local dev environment.
In non-GUI mode, we pass all required components along with a JMX file and then the server will execute the load as per specified steps in JMX file.

### How to setup JMeter in GUI mode

This setup instruction is only for Mac but JMeter can also easily be installed in Windows.

1. Install Microsoft build of OpenJDK from [here](https://www.microsoft.com/openjdk)
1. Run `brew install jmeter` command to install JMeter package or download and install it from [Apache](https://jmeter.apache.org/download_jmeter.cgi).
1. Run `jmeter` to load Jmeter GUI application for running load testing in local dev environment.
1. Load JMX file and provide thread group and plugin configuration variables using GUI and run the test.

### Build and install the plugin

Java 17 and Maven 3 are required for reproducible builds:

```bash
mvn clean package
cp target/loadtestplugins-1.0.jar <JMETER_HOME>/lib/ext/loadtestplugins-1.0.jar
```

Copy `StreamingDataTemplate.liquid` beside `LoadTest.jmx`. After changing the source or dependencies, update the sample JAR with the rebuilt one.

The supplied JMX defaults to one thread and one iteration and has no real namespace or hub. For a bounded run, supply values through JMeter properties:

```bash
jmeter -n -t samples/eventhubplugin/LoadTest.jmx \
  -Jthreads=1 \
  -JuseManagedIdentity=true \
  -JeventHubNamespace=<fully-qualified-namespace> \
  -JeventHubName=<event-hub-name>
```

Managed identity is the recommended Azure path. Assign the Azure Load Testing resource identity the `Azure Event Hubs Data Sender` role on the target Event Hub. For a local connection string, set the `EventHubConnectionString` environment variable to the connection string before starting JMeter; the connection string itself must not be written into the JMX or sampler data. Saving the sample plan from the JMeter GUI replaces the `${__P(useManagedIdentity,false)}` expression with the checkbox value.

Azure Load Testing requires Java 17 and JMeter 5.6.3-compatible plugin classes. Upload the JMX, JAR, and Liquid template together. The JMeter secret workflow is not implemented by `System.getenv`; use ordinary environment variables locally only and do not claim Key Vault support without a separately tested JMeter `__GetSecret` workflow.

### How to setup Visual Studio Code for Eventhub plugin development

Follow the instruction below to setup local development environment for Eventhub plugin development:

1. Install Maven extension for Java from Microsoft
1. Use Maven extensions to build Jar file for Eventhub plugin.
1. Edit plugin source code and compile the code using Maven.
1. Manually copy the shaded Jar file (`loadtestplugins-1.0.jar`) to JMeter's `<JMETER_HOME>/lib/ext` directory.
1. Run `jmeter` locally and open and run JMX file same as before. JMX file has a reference to GUI class and sampler class resided in the JAR file.
Note that this folder can be different based on brew and JMeter version.

### How to use plugin in GUI mode to design a JMX file

In order to use the plugin, as mentioned in the previous section, the JAR file needs to be installed using plugin manager
or manually copy the file to the JMeter plugin manager folder. If you copy the JAR file manually,
you will need to add the following lines to your JMX file:

```xml
    <hashTree>
        <com.microsoft.eventhubplugin.EventHubPlugin guiclass="com.microsoft.eventhubplugin.EventHubPluginGui" testclass="com.microsoft.eventhubplugin.EventHubPlugin" testname="Azure Event Hubs Sampler" enabled="true">
          <boolProp name="useManagedIdentity">false</boolProp>
          <stringProp name="eventHubConnectionVarName">EventHubConnectionString</stringProp>
          <stringProp name="eventHubName">telemetry-data-changed-eh</stringProp>
          <stringProp name="liquidTemplateFileName">StreamingDataTemplate.liquid</stringProp>
        </com.microsoft.eventhubplugin.EventHubPlugin>
    <hashTree/>
```

After adding the line above to the JMX file, open in JMX GUI and edit the variables and define all required steps for your load testing and
add any other JMeter plug as needed.

This plugin has three variables as below:

1. eventHubConnectionVarName: to specify the connection string variable name for event hub that can passed to
the plugin using environmental variable or as Key Vault,
1. eventHubName: event hub name in the event hub name space
1. liquidTemplateFileName: location of a liquid template file which will be used by plugin to render the content of a payload to send to event hub
([more about liquid template](https://shopify.github.io/liquid/)).
Here is an example of [a JMX](/samples/eventhubplugin/LoadTest.jmx)
and [a liquid template](/samples/eventhubplugin/StreamingDataTemplate.liquid) files.

### How to use Eventhub plugin in Azure Load Testing

After completing the JMX file and testing it using in GUI mode, upload the JMX file along with JAR file and the liquid template to Azure load test and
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
        <hashTree>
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

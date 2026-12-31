# Maintained Java development container image.
ARG VARIANT="17-bookworm"
FROM mcr.microsoft.com/devcontainers/java:1-${VARIANT}

# The base image's unused Yarn repo has an unverifiable signing key, which breaks apt-based Features.
RUN rm -f /etc/apt/sources.list.d/yarn.list

# [Option] Install Maven
ARG INSTALL_MAVEN="false"
ARG MAVEN_VERSION=""
# [Option] Install Gradle
ARG INSTALL_GRADLE="false"
ARG GRADLE_VERSION=""
RUN if [ "${INSTALL_MAVEN}" = "true" ]; then su vscode -c "umask 0002 && . /usr/local/sdkman/bin/sdkman-init.sh && sdk install maven \"${MAVEN_VERSION}\""; fi \
    && if [ "${INSTALL_GRADLE}" = "true" ]; then su vscode -c "umask 0002 && . /usr/local/sdkman/bin/sdkman-init.sh && sdk install gradle \"${GRADLE_VERSION}\""; fi

# [Choice] Node.js version: none, lts/*, 16, 14, 12, 10
ARG NODE_VERSION="none"
RUN if [ "${NODE_VERSION}" != "none" ]; then su vscode -c "umask 0002 && . /usr/local/share/nvm/nvm.sh && nvm install ${NODE_VERSION} 2>&1"; fi

ENV JAVA_HOME=/usr/lib/jvm/msopenjdk-current/

# JMeter for running the samples. lib/ext stays writable so the plugin JAR can be copied in.
ARG JMETER_VERSION="5.6.3"
ARG JMETER_SHA512="5978a1a35edb5a7d428e270564ff49d2b1b257a65e17a759d259a9283fc17093e522fe46f474a043864aea6910683486340706d745fcdf3db1505fd71e689083"
ENV JMETER_HOME=/opt/apache-jmeter-${JMETER_VERSION}
RUN curl -fsSL --retry 3 -o /tmp/jmeter.tgz "https://archive.apache.org/dist/jmeter/binaries/apache-jmeter-${JMETER_VERSION}.tgz" \
    && echo "${JMETER_SHA512}  /tmp/jmeter.tgz" | sha512sum -c - \
    && tar -xzf /tmp/jmeter.tgz -C /opt \
    && rm /tmp/jmeter.tgz \
    && chown -R vscode:vscode "${JMETER_HOME}/lib/ext" \
    && ln -s "${JMETER_HOME}/bin/jmeter" /usr/local/bin/jmeter
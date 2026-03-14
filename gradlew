#!/bin/sh

#
# Gradle wrapper script
#

# Determine the Java command to use
if [ -n "$JAVA_HOME" ] ; then
    JAVACMD="$JAVA_HOME/bin/java"
else
    JAVACMD="java"
fi

# Resolve wrapper jar
APP_HOME=$( cd "${0%/*}" && pwd -P )
WRAPPER_JAR="$APP_HOME/gradle/wrapper/gradle-wrapper.jar"

# Download wrapper jar if missing
if [ ! -f "$WRAPPER_JAR" ] ; then
    echo "Downloading Gradle wrapper..."
    mkdir -p "$APP_HOME/gradle/wrapper"
    curl -sL "https://raw.githubusercontent.com/gradle/gradle/v8.5.0/gradle/wrapper/gradle-wrapper.jar" -o "$WRAPPER_JAR"

    if [ ! -f "$WRAPPER_JAR" ] || [ ! -s "$WRAPPER_JAR" ]; then
        echo "Failed to download gradle-wrapper.jar from primary source, trying alternative..."
        curl -sL "https://services.gradle.org/distributions/gradle-8.5-bin.zip" -o /tmp/gradle-8.5-bin.zip
        mkdir -p /tmp/gradle-extract
        unzip -qo /tmp/gradle-8.5-bin.zip -d /tmp/gradle-extract
        cp /tmp/gradle-extract/gradle-8.5/lib/gradle-launcher-*.jar "$WRAPPER_JAR" 2>/dev/null

        if [ ! -f "$WRAPPER_JAR" ] || [ ! -s "$WRAPPER_JAR" ]; then
            echo ""
            echo "Could not download gradle-wrapper.jar."
            echo "Alternative: install Gradle directly and run 'gradle wrapper' in the project directory."
            echo "Or install via: brew install gradle"
            exit 1
        fi
    fi
fi

exec "$JAVACMD" \
    -classpath "$WRAPPER_JAR" \
    org.gradle.wrapper.GradleWrapperMain \
    "$@"

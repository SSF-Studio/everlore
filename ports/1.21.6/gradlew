#!/bin/sh
set -e
project_dir=$(cd "$(dirname "$0")" && pwd -P)
if [ -n "$JAVA_HOME" ]; then
    java_command=$JAVA_HOME/bin/java
else
    java_command=java
fi
exec "$java_command" -Xmx64m -Xms64m -Dorg.gradle.appname=gradlew -classpath "$project_dir/gradle/wrapper/gradle-wrapper.jar" org.gradle.wrapper.GradleWrapperMain "$@"

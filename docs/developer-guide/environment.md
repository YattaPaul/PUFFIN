# Environment

This page describes how to set up a machine to build and test Puffin: a local machine, or a cloud session of Claude Code, where Puffin is also developed (E-59: development happens locally or in a Claude Code cloud session, as long as every acceptance criterion can be checked there).

## What you need

| Tool       | Version                                                                                          | Needed for                                                                                                                                 |
| ---------- | ------------------------------------------------------------------------------------------------ | ------------------------------------------------------------------------------------------------------------------------------------------ |
| Java       | 25, an OpenJDK build such as Eclipse Temurin (E-34)                                              | The Maven build. The admin SPA and the web client also need a `java` on the `PATH`: they run OpenAPI Generator to create their API client. |
| Node.js    | 22.22.3 or a later 22.x, 24.15 or a later 24.x, or 26 or later, as set in `engines` of both SPAs | Admin SPA and web client. `.nvmrc` selects 26 for nvm.                                                                                     |
| Docker     | A running Docker daemon                                                                          | The integration tests: Testcontainers starts PostgreSQL in a container. The web client's container image is built and tested with Docker.  |
| PostgreSQL | 16 to 18 (E-64)                                                                                  | Only to run the server on your machine.                                                                                                    |
| Python     | 3.11 or later, with `venv`                                                                       | Only to run the coverage rules of the CI on your machine, see [CI checks](ci-checks.md#run-the-checks-locally).                            |
| Git        | Any recent version                                                                               | Working with the repository.                                                                                                               |

Maven itself is not needed. The Maven wrapper `./mvnw` (`mvnw.cmd` on Windows) downloads Maven 3.9.16 on first use.

The Maven wrapper uses the Java in `JAVA_HOME` if that variable is set, and the `java` on the `PATH` only if it is not. If the two differ, `java -version` can show Java 25 while Maven runs with an older Java. Maven then stops at once with:

```
Puffin needs Java 25 or newer (E-34).
```

## Check the environment

```bash
java -version
```

```bash
./mvnw -v
```

```bash
node --version
```

```bash
docker info
```

`./mvnw -v` shows the Java that Maven uses, in the line `Java version`. It must be 25 or newer. `docker info` must show a `Server Version`; if it reports that it cannot connect to the Docker daemon, the daemon is not running.

## Local machine

1. Install Java 25. On Ubuntu 24.04:

   ```bash
   sudo apt-get install openjdk-25-jdk-headless
   ```

   On other systems, use the installer of an OpenJDK build, for example Eclipse Temurin from adoptium.net. If `JAVA_HOME` is set, point it to Java 25.

2. Install Node.js in one of the versions above, from nodejs.org or with a version manager such as nvm.

3. Install Docker, for example Docker Desktop or Docker Engine, and start it. Your user must be able to run `docker info` without `sudo`, because Testcontainers connects to the Docker daemon as your user.

4. To run the server on your machine, install PostgreSQL 16 to 18. How to set up the database is described in [Build and test](build.md#run-the-server-locally).

Then check the environment as above and build, see [Build and test](build.md).

## Claude Code cloud session

A cloud session of Claude Code runs in a fresh container based on Ubuntu 24.04. As found in December 2026, the container brings Node.js 22, Java 21 and Docker. Node.js 22 meets the version above. Unless the setup script or the environment variables of the cloud environment have changed it:

- Java 25 is missing, and `JAVA_HOME` points to Java 21 (set in `/etc/profile.d/java.sh`).
- The Docker daemon is installed but not running.
- All network traffic goes through a proxy that allows only listed hosts. Depending on the session's network settings, the default host of Maven Central, `repo.maven.apache.org`, may not be among them.
- Every shell command of the session starts from the session's original environment. A variable set with `export` in one command is gone in the next one.

The commands below run as `root`, the user of the session.

1. **Install Java 25**, unless `/usr/lib/jvm/java-25-openjdk-amd64` exists already:

   ```bash
   apt-get update && apt-get install -y openjdk-25-jdk-headless
   ```

   The `java` on the `PATH` is Java 25 afterwards, so the SPAs' npm scripts need nothing extra. `JAVA_HOME` can still point to Java 21; steps 4 and 5 set it for Maven.

2. **Set up a Maven mirror, if the default host of Maven Central is blocked.** Check whether it is reachable:

   ```bash
   curl -sS -o /dev/null -w '%{http_code}\n' https://repo.maven.apache.org/maven2/
   ```

   If this prints `200`, nothing needs to be done. If it prints `CONNECT tunnel failed, response 403` and `000`, the proxy blocks the host. Maven Central is also served under `repo1.maven.org`; the Maven wrapper downloads Maven itself from there. Create `~/.m2/settings.xml` with a mirror to that host:

   ```bash
   mkdir -p ~/.m2 && cat > ~/.m2/settings.xml <<'EOF'
   <settings>
     <mirrors>
       <mirror>
         <id>central-repo1</id>
         <mirrorOf>central</mirrorOf>
         <url>https://repo1.maven.org/maven2</url>
       </mirror>
     </mirrors>
   </settings>
   EOF
   ```

   If `~/.m2/settings.xml` exists already, add the `<mirror>` element to it instead of overwriting the file. The build log then shows `Downloading from central-repo1: https://repo1.maven.org/maven2/…`.

3. **Start the Docker daemon** in the background and wait until it answers:

   ```bash
   nohup dockerd > /var/log/dockerd.log 2>&1 &
   ```

   ```bash
   for i in $(seq 1 30); do docker info > /dev/null 2>&1 && break; sleep 1; done; docker info --format '{{.ServerVersion}}'
   ```

   The second command prints the version of the Docker daemon. `service docker start` does not work in the session: it stops with `ulimit: error setting limit (Operation not permitted)`.

   If `docker info` still fails, `/var/log/dockerd.log` says why, for example `process with PID … is still running` when an earlier daemon has not stopped yet.

   The daemon does not survive a restart of the session's container. If the integration tests fail with `Could not find a valid Docker environment`, start it again.

4. **Check the environment** as described above. If `echo $JAVA_HOME` already shows `/usr/lib/jvm/java-25-openjdk-amd64`, for example because the cloud environment sets this variable, run `./mvnw -v` and, in step 5, `./mvnw verify` as they are. Otherwise set `JAVA_HOME` in the same command as Maven, because it can still point to Java 21 and an `export` does not carry over to the next command:

   ```bash
   export JAVA_HOME=/usr/lib/jvm/java-25-openjdk-amd64 && ./mvnw -v
   ```

5. **Build** as described in [Build and test](build.md), again with `JAVA_HOME` in the same command:

   ```bash
   export JAVA_HOME=/usr/lib/jvm/java-25-openjdk-amd64 && ./mvnw verify
   ```

A cloud environment can have a setup script that runs before each session starts. Such a script can do steps 1 and 2. The Docker daemon has to be started in the session itself.

### Known problems

- **HTTP 429 from Docker Hub or Maven Central:** both limit the number of downloads. Testcontainers then cannot pull the PostgreSQL image, or the OpenAPI Generator cannot be downloaded. Wait a few minutes and run the build again.

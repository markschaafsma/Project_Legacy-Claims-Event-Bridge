# Legacy Claims Event Bridge

A portfolio project demonstrating current backend-integration practice against
a simulated legacy system: polling-based change detection, Kafka event streaming
with schema safety, and Testcontainers-based integration testing.

## Week 3 Implementation Notes

### Project Now has Three Modules

```
claims-consumer      # set to java 21
claims-producer      # set to Java 21
legacy-simulator     # set to Java 17 - Given it simulates a legacy app, maybe set back to Java 8!
```

### Points of Note

1) Implementation went smoothly, no compile or executions issues.
2) Week 3 added Confluent, which I had added myself in week 2.
3) Added further Claims to the legacy-simulator app to allow more time to monitor
   and review processing.

## Week 2 Implementation Notes

### Project Now has Two Modules

```
claims-producer      # set to Java 21
legacy-simulator     # set to Java 17 - Given it simulates a legacy app, maybe set back to Java 8!
```

### Claims-Producer Not Compiling

1) Error message - Java version 21 not supported

   ``` 
   Action: From IntelliJ Maven Tool window, execute the Maven Compile Lifecycle goal
   Reason: Build environment not correctly configured
   Fix:    Update the build environment, in this case, update IntelliJ's Maven JDK.
           MacOS:
             IntelliJ IDEA > Settings
             Set SDK and Language level
             Build, Execution, Deployment > Build Tools Maven Runner
             Use JRE Dropdown and update to desired target
   ```

2) Error message - The current java version in the IntelliJ terminal is 25

   ```
   Action: From IntelliJ Maven Tool window, execute the Maven Compile Lifecycle goal - does not work 
           From terminal, execute "mvn clean compile" goal - works.
   Reason: The underlying OS environment is ready, but IntelliJs internal Maven runner
           is still configured to use an older JDK.
   Fix:    As per point 1 above
   ```

3) Error message - com.portfolio.claims.events.ClaimStatusChanged class doesn't exist

   ```
   Action: From IntelliJ Maven Tool window, execute the Maven Compile Lifecycle goal.
   Reason: Avro files need to be generated into source files. While the generate-sources
           (minor) phase doesn't appear in the Maven Tool window, it's configured as a
           prior phase to the (major) compile phase. 
           Specifically, ClaimStatusChanged.avsc generates ClaimStatusChanged.java
   Fix:    Run the Maven Compile lifecycle goal. While this generates the java programs,
           IntelliJ might not be aware these programs now exist.
           To fix this, click the "generate sources and update all folders" (from the 
           top of Maven tool window). 
           And ensure in IntelliJ that the target/avro folder inside is Marked as
           Generated Sources Root.   
   ```

4) Error message - LegacyClaim.java: method getCLaimNumber(): cannot find symbol:

   ```
   Action: From IntelliJ Maven Tool window, execute the Maven Compile Lifecycle goal
   Reason: 1) The lombok annotations class is not available or known.  
           2) Project uses Maven as the build tool. Settings in the pom.xml file will
              override IntelliJ setup when the Maven project syncs or reloads.
              Hence knowledge of things such as the annotation processor or module java
              version may be lost upon reload or sync.
              ythe setup in IntelliJ when the to to make the java version permanent,  
   Fix:    1) IntelliJ IDEA not configured correctly.
              Settings > Build, Execution, Deployment > Compiler > Annotation Processors
                Enable Annotation Processing 
           2) Explicity define the maven-compiler-plugin, the Lombok annotation processor
              and the module java version in the module pom.xml file to ensure these settings
              are permanent for the project (and not lost upon IntelliJ Maven project reload
              or sync). Hence pom.xml file updated with:   
   
              <lombok.version>1.18.42</lombok.version>
   
                <plugin>
                  <groupId>org.apache.maven.plugins</groupId>
                  <artifactId>maven-compiler-plugin</artifactId>
                  <version>3.13.0</version> <!-- Or your current version -->
                  <configuration>
                    <annotationProcessorPaths>
                        <path>
                            <groupId>org.projectlombok</groupId>
                            <artifactId>lombok</artifactId>
                            <version>${lombok.version}</version> <!-- Match your property or use explicit version -->
                        </path>
                    </annotationProcessorPaths>
                  </configuration>
                </plugin>
   ```

### Legacy-Claims Not Compiling

1) Error message - ClaimStatusScheduler.java: method getStatus(): cannot find symbol:

   ```
   Action: From IntelliJ Maven Tool window, execute the Maven Compile Lifecycle goal
   Reason: 1) The lombok annotations class is not available or known.  
           2) Project uses Maven as the build tool. Settings in the pom.xml file will
              override IntelliJ setup when the Maven project syncs or reloads.
              Hence knowledge of things such as the annotation processor or module java
              version may be lost upon reload or sync.
              ythe setup in IntelliJ when the to to make the java version permanent,  
   Fix:    1) IntelliJ IDEA not configured correctly.
              Settings > Build, Execution, Deployment > Compiler > Annotation Processors
                Enable Annotation Processing 
           2) Explicity define the maven-compiler-plugin, the Lombok annotation processor
              and the module java version in the module pom.xml file to ensure these settings
              are permanent for the project (and not lost upon project reload or sync).
              Hence pom.xml file updated with:   
   
              <lombok.version>1.18.42</lombok.version>
   
                <plugin>
                  <groupId>org.apache.maven.plugins</groupId>
                  <artifactId>maven-compiler-plugin</artifactId>
                  <version>3.13.0</version> <!-- Or your current version -->
                  <configuration>
                    <annotationProcessorPaths>
                        <path>
                            <groupId>org.projectlombok</groupId>
                            <artifactId>lombok</artifactId>
                            <version>${lombok.version}</version> <!-- Match your property or use explicit version -->
                        </path>
                    </annotationProcessorPaths>
                  </configuration>
                </plugin>
   ```

### Error connecting to node kafka:9092

   ```
   Action: Run the claims-producer app - From a terminal "mvn spring-boot:run" 
   Reason: This message was appearing in the claims-producer logs.
           The Spring Boot application is running on the host machine (locally), but
           the Kafka broker is advertising its address as kafka:9092. Since the host
           machine does not know how to resolve the hostname kafka, the connection fails.
   Fix:    Two separate listeners need to be configured in docker-compose.yaml:
           One for internal Docker traffic (which the Schema Registry uses), and one
           for external host traffic (which your local Spring Boot application uses).
   ```

docker-compose.yml - Before

```
  kafka:
    image: confluentinc/cp-kafka:7.6.1
    container_name: claims-kafka
    ports:
      - "9092:9092"
    environment:
      KAFKA_NODE_ID: 1
      KAFKA_PROCESS_ROLES: broker,controller
      KAFKA_CONTROLLER_QUORUM_VOTERS: 1@kafka:9093
      KAFKA_LISTENERS: PLAINTEXT://0.0.0.0:9092,CONTROLLER://0.0.0.0:9093
      KAFKA_ADVERTISED_LISTENERS: PLAINTEXT://kafka:9092
      KAFKA_LISTENER_SECURITY_PROTOCOL_MAP: CONTROLLER:PLAINTEXT,PLAINTEXT:PLAINTEXT
      KAFKA_CONTROLLER_LISTENER_NAMES: CONTROLLER
      KAFKA_INTER_BROKER_LISTENER_NAME: PLAINTEXT
      KAFKA_OFFSETS_TOPIC_REPLICATION_FACTOR: 1
      CLUSTER_ID: "MkU3OEVBNTcwNTJENDM2Qk"
    volumes:
      - claims_kafka_data:/var/lib/kafka/data

  # --- Schema Registry — used from Week 2 onward --------------------------
  schema-registry:
    image: confluentinc/cp-schema-registry:7.6.1
    container_name: claims-schema-registry
    depends_on:
      - kafka
    ports:
      - "8081:8081"
    environment:
      SCHEMA_REGISTRY_HOST_NAME: schema-registry
      SCHEMA_REGISTRY_KAFKASTORE_BOOTSTRAP_SERVERS: PLAINTEXT://kafka:9092
      SCHEMA_REGISTRY_LISTENERS: http://0.0.0.0:8081
```

docker-compose.yml - After 

```
  kafka:
    image: confluentinc/cp-kafka:7.6.1
    container_name: claims-kafka
    ports:
      - "9092:9092"
    environment:
      KAFKA_NODE_ID: 1
      KAFKA_PROCESS_ROLES: broker,controller
      KAFKA_CONTROLLER_QUORUM_VOTERS: 1@kafka:9093
      # Added INTERNAL and EXTERNAL listeners
      KAFKA_LISTENERS: INTERNAL://0.0.0.0:29092,EXTERNAL://0.0.0.0:9092,CONTROLLER://0.0.0.0:9093
      KAFKA_ADVERTISED_LISTENERS: INTERNAL://kafka:29092,EXTERNAL://localhost:9092
      KAFKA_LISTENER_SECURITY_PROTOCOL_MAP: CONTROLLER:PLAINTEXT,INTERNAL:PLAINTEXT,EXTERNAL:PLAINTEXT
      KAFKA_CONTROLLER_LISTENER_NAMES: CONTROLLER
      KAFKA_INTER_BROKER_LISTENER_NAME: INTERNAL
      KAFKA_OFFSETS_TOPIC_REPLICATION_FACTOR: 1
      CLUSTER_ID: "MkU3OEVBNTcwNTJENDM2Qk"
    volumes:
      - claims_kafka_data:/var/lib/kafka/data

  # --- Schema Registry — used from Week 2 onward --------------------------
  schema-registry:
    image: confluentinc/cp-schema-registry:7.6.1
    container_name: claims-schema-registry
    depends_on:
      - kafka
    ports:
      - "8081:8081"
    environment:
      SCHEMA_REGISTRY_HOST_NAME: schema-registry
      # Point the bootstrap server to the INTERNAL port
      # but in the Schema-registry need to use PLAINTEXT:// instead of INTERNAL://
      SCHEMA_REGISTRY_KAFKASTORE_BOOTSTRAP_SERVERS: PLAINTEXT://kafka:29092
      #SCHEMA_REGISTRY_KAFKASTORE_BOOTSTRAP_SERVERS: INTERNAL://kafka:29092
      SCHEMA_REGISTRY_LISTENERS: http://0.0.0.0:8081

```

### confluentinc/cp-schema-registry:7.6.1 container starting but exiting immediately

   ```
   Action: From a terminal, run "docker compose up -d"  
   Reason: This issue is caused by prefixing the bootstrap servers with INTERNAL:// in the
           Schema Registry configuration. The Schema Registry configures its underlying
           Kafka client using standard Kafka property values and does not understand custom
           listener names like INTERNAL://; it only recognizes valid security protocols
           (such as PLAINTEXT:// or SSL://).
   Fix:    The issue has been corrected in the After image shown above.
   ```

### Add Confluent Control Center to Docker

   ```
   Action: Add Confluent Control Center to docker-compose.yml
   Reason: To help view kafka processing and messages
   Code:

   # ---- Confluent Control Centre --------------------
   control-center:
     image: confluentinc/cp-enterprise-control-center:7.5.0
     hostname: control-center
     container_name: control-center
     depends_on:
       - kafka
     ports:
       - "9021:9021" # Exposes the web GUI to your browser
     environment:
       CONTROL_CENTER_BOOTSTRAP_SERVERS: 'kafka:29092' # Uses internal Docker network to talk to Kafka
       CONTROL_CENTER_REPLICATION_FACTOR: 1
       CONTROL_CENTER_INTERNAL_TOPICS_PARTITIONS: 1
       CONTROL_CENTER_MONITORING_INTERCEPTOR_TOPIC_PARTITIONS: 1
       PORT: 9021
   ```

## Week 1 Implementation Notes

### Project Not compiling

#### IntelliJ Tweaks
1) In Project Structure, set project SDK to Java 17.
2) Accept default class file location as /out - i.e. /out/production/legacy-claims-event-bridge
3) Add Maven Tool Window. Either:
    - Right click on the Pom file and select Add Maven, or
    - Select Maven from View/Tool Windows
4) Use Maven Sync to download required libraries.
5) Use IntelliJ build to check compile status.
6) In individual programs, add missing packages to the classpath (using context sensitive help suggestion).
7) Add Slf4j to the pom.xml, obtained from Mvn Central lookup - version 2.0.19.
8) Install Confluent Plugin from IntelliJ marketplace
    - Setup Confluent Tool Window - Added to left side list of tools  

#### Maven Tweaks

1) Pom already has SDK set to 17.
2) Pom defines class file location as /target - /legacy-simulator/target/classes
3) Use Maven to run required Lifecycles:
    - mvn clean
    - mvn clean compile
    - mvn clean package -DskipTests
    - etc

### Docker not installed or running on local machine

1) Docker Desktop for Mac with Apple Silicon downloaded from docker.com
2) Docker installed at /Application/Docker.app
3) Docker Desktop started - double click Docker.app
4) Recommended settings accepted.
5) For CLI, open a new terminal to pickup Docker on the path
    - source ~/.zshrc didn't refresh the path in the current terminal!
6) TODO: Create a Docker account - Probably useful/worthwhile.

### Running Issues

1) Verifying db value changes
    - Updated_at is changing
    - Status is not changing
    - Four Statuses
        SUBMITTED,
        UNDER_REVIEW,
        APPROVED,
        DENIED

    - method to determine the next claim status
        private ClaimStatus nextStatus(ClaimStatus current) {
          return switch (current) {
            case SUBMITTED -> ClaimStatus.UNDER_REVIEW;
            case UNDER_REVIEW -> random.nextBoolean() ? ClaimStatus.APPROVED : ClaimStatus.DENIED;
            default -> current; // already terminal, shouldn't be reached

2) How to run in debug mode?

3) How to log Status Changes?
    - Claim status changes written to the log by ClaimStatusScheduler.java
    - ClaimStatusScheduler.java logging logic problem 

Before - advanceClaims() 

```
          for (int i = 0; i < numToAdvance && i < inFlight.size(); i++) {
            Claim claim = inFlight.get(random.nextInt(inFlight.size()));
            ClaimStatus next = nextStatus(claim.getStatus());
            claim.setStatus(next);
            claim.setUpdatedAt(Instant.now());
            claimRepository.save(claim);
            log.info("Claim {} advanced: {} -> {}", claim.getClaimNumber(), claim.getStatus(), next);
          }
```

After - advanceClaims()

```
          for (int i = 0; i < numToAdvance && i < inFlight.size(); i++) {
            Claim claim = inFlight.get(random.nextInt(inFlight.size()));
            ClaimStatus currentStatus = claim.getStatus();
            ClaimStatus nextStatus = nextStatus(currentStatus);
            claim.setStatus(nextStatus);
            claim.setUpdatedAt(Instant.now());
            claimRepository.save(claim);
            log.info("Claim {} advanced: {} -> {}", claim.getClaimNumber(), currentStatus, nextStatus);
          }
```

4) How to shut down the legacy-claims app?
   - If started from an interactive terminal via mvn spring-boot:run, then Ctrl-C in that terminal
   - Can hit a Spring Boot Actuator Endpoint
     - Requires the Actuator Starter dependency in the pom
     - And appropriate flags set in applictaion.properties or application.yml
     - Can then issue a post HTTP request
       - Can this be done from the from an open Spring Boot console?
   - Can also be shut down with code in the app

   So made application.yml changes (but not really required for this project)

At the root level, added:

   ```  
     server:
       port: 8080
         # Stop accepting new traffic and allow active requests to finish
         shutdown: graceful
   ```

Under spring:, added

   ``` 
       # The maximum time the server will wait for tasks to finish (e.g., 30 seconds)
       lifecycle:
         timeout-per-shutdown-phase: 10s
   ```

5) How to Shut down the psql interactive terminal?
    - At the prompt, type "exit"

# Legacy Claims Event Bridge

A portfolio project demonstrating current backend-integration practice against
a simulated legacy system: polling-based change detection, Kafka event streaming 
with schema safety, and Testcontainers-based integration testing.

## Implementation Notes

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
   - ClaimStatusScheduler.java logging logic problem -
     - Changed from

```bash
          for (int i = 0; i < numToAdvance && i < inFlight.size(); i++) {
            Claim claim = inFlight.get(random.nextInt(inFlight.size()));
            ClaimStatus next = nextStatus(claim.getStatus());
            claim.setStatus(next);
            claim.setUpdatedAt(Instant.now());
            claimRepository.save(claim);
            log.info("Claim {} advanced: {} -> {}", claim.getClaimNumber(), claim.getStatus(), next);
          }
```
to

```bash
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

    - At the root level, added:
   ```bash  
     server:
       port: 8080
         # Stop accepting new traffic and allow active requests to finish
         shutdown: graceful
   ```
    - Under spring:, added
   ```bash 
       # The maximum time the server will wait for tasks to finish (e.g., 30 seconds)
       lifecycle:
         timeout-per-shutdown-phase: 10s
   ```

5) How to Shut down the psql interactive terminal?
    - At the prompt, type "exit"

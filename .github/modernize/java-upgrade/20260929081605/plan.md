# Upgrade Plan: TySWeb2627 (20260929081605)

- **Generated**: 2026-09-29
- **HEAD Branch**: unavailable from precheck output
- **HEAD Commit ID**: unavailable from precheck output

## Available Tools

**JDKs**
- JDK 17/21: not available (baseline will be skipped)
- JDK 25: **<TO_BE_INSTALLED>** (required by upgrade and final validation)

**Build Tools**
- Maven Wrapper: 3.9.16 in all three modules
- System Maven: not available; module wrappers will be used

## Guidelines

- Upgrade the Java runtime target to the latest LTS version.
- Run in auto-execution mode.

> Note: You can add any specific guidelines or constraints for the upgrade process here if needed, bullet points are preferred.

## Options

- Working branch: appmod/java-upgrade-20260929081605
- Run tests before and after the upgrade: true

## Upgrade Goals

- Java 25

## Technology Stack

| Technology/Dependency | Current | Min Compatible Version | Why Incompatible |
| --------------------- | ------- | ---------------------- | ---------------- |
| Java runtime target (bealquileres) | 21 | 25 | User requested Java 25 |
| Java runtime target (beusu) | 17 | 25 | User requested Java 25 |
| Java runtime target (simulador) | 21 | 25 | User requested Java 25 |
| Spring Boot | 4.1.1 | 4.1.1 | Compatible; no framework upgrade requested |
| Maven Wrapper | 3.9.16 | 3.9.6 | Compatible with Java 25; no change required |
| maven-compiler-plugin | Spring Boot managed | Spring Boot managed | Managed plugin is retained |
| maven-surefire-plugin | Spring Boot managed | Spring Boot managed | Managed plugin is retained |

## Derived Upgrades

- Java 25 requires a Java 25-compatible Maven compiler configuration; Spring Boot 4.1.1's managed compiler plugin is retained because no explicit incompatible pin was found.
- Maven 3.9.16 is already suitable for Java 25, so wrapper upgrades are unnecessary.
- No Kotlin sources or Kotlin build configuration were found; no Kotlin upgrade is required.

## Impact Analysis

### Dependency Changes

| File | Dependency | Current | Action | Target | Reason |
|------|------------|---------|--------|--------|--------|
| bealquileres/pom.xml | `java.version` | 21 | upgrade | 25 | User-requested runtime target |
| beusu/pom.xml | `java.version` | 17 | upgrade | 25 | User-requested runtime target |
| simulador/pom.xml | `java.version` | 21 | upgrade | 25 | User-requested runtime target |

### Source Code Changes

| File | Location | Current | Required Change | Reason |
|------|----------|---------|-----------------|--------|
| None identified | N/A | No Java-version-specific source incompatibilities found in the targeted scan | No source changes | The request changes the compiler/runtime target only |

### Configuration Changes

| File | Property/Setting | Current | Required Change | Reason |
|------|------------------|---------|-----------------|--------|
| None identified | N/A | No Java-version-specific application settings found | No change | Application configuration does not hardcode the Java runtime |

### CI/CD Changes

| File | Location | Current | Required Change |
|------|----------|---------|-----------------|
| None identified | N/A | No CI/CD files were present in the workspace scan | No change | No runtime references require updating |

### Risks & Warnings

- **Java 25 availability**: No local JDK was detected during planning. **Mitigation**: Install JDK 25 before applying POM changes; if installation fails, continue in degraded mode and document that compilation/tests require manual execution.
- **Third-party Java compatibility**: Dependencies are managed by Spring Boot 4.1.1 and may expose Java 25 issues only during compilation or tests. **Mitigation**: Run compile and full tests for all three Maven modules and fix every failure.
- **Working tree state**: The repository contains many untracked project files according to version-control precheck. **Mitigation**: Preserve all existing files and isolate upgrade changes on the generated upgrade branch.

## Upgrade Steps

- Step 1: Setup Environment
  - **Rationale**: Install the required Java 25 runtime and use the existing Maven 3.9.16 wrappers.
  - **Changes to Make**: Install JDK 25 if absent; keep Maven wrappers unchanged.
  - **Verification**: Confirm JDK 25 availability; expected Java 25 executable is available.

- Step 2: Setup Baseline
  - **Rationale**: Establish pre-upgrade compile/test status when the base JDK is available.
  - **Changes to Make**: None.
  - **Verification**: Base JDK unavailable during planning, so baseline is skipped and no pre-upgrade pass rate can be recorded.

- Step 3: Upgrade Java Targets
  - **Rationale**: Apply the requested Java 25 target consistently to every Maven backend.
  - **Changes to Make**: Apply all Dependency Changes listed above.
  - **Verification**: Run `mvnw.cmd clean test-compile -q` in each module with JDK 25; all main and test sources compile.

- Step 4: CVE Validation
  - **Rationale**: Check the resolved direct dependency set after the runtime upgrade.
  - **Changes to Make**: Scan direct dependencies; upgrade only dependencies with confirmed CVEs if needed.
  - **Verification**: Rebuild and re-scan after any fixes; expected no unresolved fixable CVEs.

- Step 5: Final Validation
  - **Rationale**: Confirm all targets and behavior meet the upgrade success criteria.
  - **Changes to Make**: Resolve all compile/test failures and remove any temporary workarounds.
  - **Verification**: Run `mvnw.cmd clean test -q` in all three modules with JDK 25; expected 100% test pass rate.

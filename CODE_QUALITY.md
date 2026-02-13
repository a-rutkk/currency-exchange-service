# Code Quality Tools Configuration

This document describes the linters and static code analyzers configured for the Currency Exchange Service project.

## Tools Overview

The project uses the following quality assurance tools:

### 1. **JaCoCo** - Code Coverage Analysis
- **Version**: 0.8.11
- **Purpose**: Measures code coverage during test execution
- **Thresholds**:
  - Line Coverage: 70% minimum
  - Branch Coverage: 60% minimum
  - Class Complexity: Maximum 200

### 2. **CheckStyle** - Code Style Checker
- **Version**: 3.3.1 (Plugin), 10.12.7 (CheckStyle Engine)
- **Purpose**: Enforces coding standards and style guidelines
- **Configuration**: Custom ruleset based on Google Java Style Guide
- **Key Rules**:
  - Line length: 120 characters
  - Method length: 150 lines maximum
  - File length: 500 lines maximum
  - Cyclomatic complexity: 15 maximum per method

### 3. **PMD** - Static Code Analyzer
- **Version**: 3.21.2
- **Purpose**: Detects potential bugs, dead code, suboptimal code, and overcomplicated expressions
- **Configuration**: Custom ruleset with best practices, design patterns, and performance rules
- **Features**:
  - CPD (Copy-Paste Detector) - minimum 100 tokens
  - Analysis caching for faster builds
  - Includes test source analysis

### 4. **PiTest** - Mutation Testing
- **Version**: 1.15.3
- **Purpose**: Evaluates the quality of unit tests by introducing mutations
- **Thresholds**:
  - Mutation Score: 60% minimum
  - Coverage: 70% minimum
- **Output**: HTML and XML reports

## Maven Commands

### Run All Quality Checks
```bash
mvn clean verify
```

### Individual Tool Commands

#### CheckStyle
```bash
# Check code style
mvn checkstyle:check

# Generate report
mvn checkstyle:checkstyle

# View report at: target/site/checkstyle.html
```

#### PMD
```bash
# Run PMD analysis
mvn pmd:check

# Run Copy-Paste Detector
mvn pmd:cpd-check

# Generate reports
mvn pmd:pmd pmd:cpd

# View reports at:
# - target/site/pmd.html
# - target/site/cpd.html
```

#### JaCoCo
```bash
# Run tests with coverage
mvn test

# Generate coverage report
mvn jacoco:report

# Check coverage thresholds
mvn jacoco:check

# View report at: target/site/jacoco/index.html
```

#### PiTest
```bash
# Run mutation testing
mvn org.pitest:pitest-maven:mutationCoverage

# View report at: target/pit-reports/index.html
```

### Combined Quality Check
```bash
# Run all checks in one command
mvn clean verify pmd:check checkstyle:check
```

## CI/CD Integration

To integrate these tools in your CI/CD pipeline:

```bash
# Full build with all quality checks
mvn clean verify \
  checkstyle:check \
  pmd:check \
  pmd:cpd-check \
  jacoco:report \
  jacoco:check
```

### Optional: Run Mutation Tests (slower)
```bash
mvn org.pitest:pitest-maven:mutationCoverage
```

## Configuration Files

- **checkstyle.xml** - CheckStyle configuration
- **pmd-ruleset.xml** - PMD custom ruleset
- **pom.xml** - Maven plugin configurations

## Customization

### Adjusting Coverage Thresholds

Edit the parent `pom.xml` to modify JaCoCo thresholds:

```xml
<limit>
    <counter>LINE</counter>
    <value>COVEREDRATIO</value>
    <minimum>0.70</minimum>  <!-- Change this value -->
</limit>
```

### Modifying CheckStyle Rules

Edit `checkstyle.xml` to add/remove rules or adjust parameters:

```xml
<module name="LineLength">
    <property name="max" value="120"/>  <!-- Adjust max line length -->
</module>
```

### Customizing PMD Rules

Edit `pmd-ruleset.xml` to exclude rules or change thresholds:

```xml
<rule ref="category/java/design.xml/CyclomaticComplexity">
    <properties>
        <property name="methodReportLevel" value="15"/>  <!-- Adjust threshold -->
    </properties>
</rule>
```

### PiTest Configuration

Edit the PiTest plugin configuration in `pom.xml`:

```xml
<configuration>
    <mutationThreshold>60</mutationThreshold>  <!-- Adjust threshold -->
    <excludedClasses>
        <param>com.example.currencyexchange.config.*</param>
        <!-- Add more exclusions -->
    </excludedClasses>
</configuration>
```

## Best Practices

1. **Run checks locally** before pushing code
2. **Fix violations incrementally** rather than disabling rules
3. **Review CheckStyle warnings** during code review
4. **Monitor PMD suggestions** for code improvements
5. **Maintain high test coverage** (aim for >80%)
6. **Run mutation tests periodically** to ensure test quality
7. **Use IDE plugins** for real-time feedback:
   - IntelliJ IDEA: CheckStyle-IDEA, PMD Plugin
   - Eclipse: Eclipse CS Plugin, PMD Plugin
   - VS Code: CheckStyle for Java, PMD for Java

## IDE Integration

### IntelliJ IDEA
1. Install plugins: CheckStyle-IDEA, PMD
2. Configure CheckStyle: Settings → Tools → CheckStyle → Add configuration file
3. Configure PMD: Settings → Tools → PMD → Add ruleset

### VS Code
1. Install extensions:
   - Language Support for Java
   - CheckStyle for Java
   - PMD for Java
2. Configure workspace settings to use custom configurations

## Troubleshooting

### Build fails due to CheckStyle violations
```bash
# Generate report to see violations
mvn checkstyle:checkstyle

# Temporarily skip (not recommended)
mvn clean verify -Dcheckstyle.skip=true
```

### PMD Build Failure
```bash
# View detailed violations
mvn pmd:pmd

# Skip PMD (not recommended)
mvn clean verify -Dpmd.skip=true
```

### JaCoCo Coverage Failure
```bash
# View coverage report
mvn jacoco:report

# Skip coverage check (not recommended)
mvn clean verify -Djacoco.skip=true
```

## Reports Location

After running Maven commands, reports are generated in:

- **CheckStyle**: `target/site/checkstyle.html`
- **PMD**: `target/site/pmd.html`
- **CPD**: `target/site/cpd.html`
- **JaCoCo**: `target/site/jacoco/index.html`
- **PiTest**: `target/pit-reports/index.html`

## Maintenance

- Review and update tool versions quarterly
- Adjust thresholds as code quality improves
- Add project-specific rules as needed
- Document any custom suppressions

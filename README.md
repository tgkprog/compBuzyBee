# BusyBee

A Spring Boot utility to simulate system load (CPU, File I/O, Remote I/O) and monitor system statistics.

**Now using Java 21 with Virtual Threads for efficient concurrent task execution!**

## Project Structure
- `run`: Builds the project and runs it with the default `config.properties`.
- `run2`: Builds the project and runs it with `samples/bzy.properties`.
- `config.properties`: Default configuration file.
- `samples/`: Contains sample configuration (`bzy.properties`) and data output.
- `scripts/`: Utility scripts for monitoring, checking Java version, and quick start.

## Key Features
- **Java 21 Virtual Threads**: Efficiently handles thousands of concurrent tasks
- **Spring Boot Integration**: Proper dependency injection and lifecycle management
- **Real-time Monitoring**: 3-line status output showing remote responses, task counts, and temperature
- **Temperature Monitoring**: Tracks system temperature and auto-stops at configurable limits
- **Thread-Safe**: Uses atomic operations and concurrent collections

## Configuration Format
Configuration files use the standard Java Properties format (`key=value`).
Lines starting with `#` are comments.

### Supported Keys:
- `cpuOnly`: Number of CPU-intensive tasks.
- `file`: Number of File I/O tasks.
- `cpuRemote`: Number of Remote I/O tasks.
- `basePath`: Directory where output and stats will be written.
- `stats`: Command to execute for system status (e.g., `./scripts/cpuget`).
- `stopAfter`: Minutes to run before automatic shutdown.
- `stopAtMaxTemp`: Temperature threshold in Celsius (default: 100.0).

## How to Run
To run with default settings:
```bash
./run
```

To run with sample settings and custom output path:
```bash
./run2
```

To use helper scripts:
```bash
# Check Java 21 and virtual threads support
./scripts/check-vthreads.sh

# Quick build and start
./scripts/quick-start.sh

# Monitor output in real-time
./scripts/monitor.sh /tmp/busybee
```

## Status Output
Every 15 seconds, BusyBee prints a 3-line status:
1. **Remote Task Status**: Last response from any remote task with non-20x status, or any remote task
2. **Task Statistics**: Count and run totals for CPU, File, and Remote tasks
3. **Temperature**: Current time, current high temp, and all-time high temp

Example:
```
Remote[200]: {"status":"ok","timestamp":1234567890}
Tasks: CPU=2(450) File=1(180) Remote=1(90)
2026-02-05T23:08:15.123 | CurrentHigh=62.0°C | AllTimeHigh=65.5°C
```

## Requirements
- Java 21 or higher (for virtual threads support)
- Gradle (wrapper included)

## Architecture Improvements
- **ThreadPoolManager**: Manages virtual thread executor with proper exception handling
- **Shared HttpClient**: Single instance with virtual thread executor for efficient I/O
- **Thread-Safe Counters**: Uses AtomicReference and volatile fields
- **Graceful Shutdown**: Proper Spring lifecycle management with @PreDestroy
- **CopyOnWriteArrayList**: Thread-safe task collection

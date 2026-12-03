# PPD Lab 1: Bank Accounts Synchronization Simulator

A multithreaded C application demonstrating thread synchronization, invariant preservation, deadlock avoidance, and performance evaluation under different lock granularities.

## Project Structure
- [`include/bank.h`](include/bank.h): Declarations of `Account`, `Bank`, lock granularity options, and API prototypes.
- [`src/bank.c`](src/bank.c): Implementation of bank initialization, deadlock-free transfers, periodic auditor thread, and consistency validation.
- [`src/main.c`](src/main.c): Main entry point, CLI parser, thread-local PRNG (SplitMix64), worker lifecycle, timing, and statistics.
- [`Makefile`](Makefile): Build script for GCC / MinGW.
- [`benchmark.ps1`](benchmark.ps1): Automated benchmarking script across thread counts, account quantities, and granularities.
- [`results/benchmark_results.csv`](results/benchmark_results.csv): Raw benchmark measurements and metrics.
- [`DOCUMENTATION.md`](DOCUMENTATION.md): Complete project report detailing synchronization rules, invariants, deadlock prevention proofs, hardware specifications, and experimental analysis.

## Quick Start

### Build
```bash
mingw32-make
# or
gcc -std=c11 -O3 -Wall -Wextra -pthread -Iinclude src/main.c src/bank.c -o bin/bank_sim.exe
```

### Run Fine-Grained Simulation
```bash
.\bin\bank_sim.exe -t 8 -a 1000 -o 5000000 -g fine -i 20
```

### Run Coarse-Grained Simulation
```bash
.\bin\bank_sim.exe -t 8 -a 1000 -o 5000000 -g coarse -i 20
```

### Run Full Benchmarks
```powershell
powershell -ExecutionPolicy Bypass -File .\benchmark.ps1 -Operations 1000000 -IntervalMs 20
```

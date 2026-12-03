# Lab 3 — Matrix multiplication with threads (C#)

The program multiplies two square matrices and divides output-cell work among independently running `Thread` instances. `ComputeElement` calculates one output cell; `ComputeRange` is the thread entry point and calls it for the cells assigned to that worker.

## Work partitioning

- `rows`: consecutive output cells in row-major order, split into nearly equal contiguous ranges. For a 9×9 matrix and four threads, the ranges contain 20, 20, 20, and 21 cells.
- `columns`: consecutive output cells in column-major order, split into nearly equal contiguous ranges.
- `striped`: linear row-major cell indices `threadNumber`, `threadNumber + threadCount`, and so on.

Every cell has exactly one owner, so workers need no locks to write the result. `--debug` prints each cell and its worker number. The output lock only protects complete log lines; it is deliberately disabled during timing runs because console I/O dominates the computation.

## Build and run

Requires the .NET 10 SDK (or a compatible SDK and targeting pack).

```powershell
dotnet build -c Release
dotnet run -c Release -- --size 9 --threads 4 --repeats 1 --partition rows --debug
dotnet run -c Release -- --size 1024 --threads 4 --repeats 7 --partition striped
```

Options: `--size N`, `--threads N`, `--repeats N`, `--partition rows|columns|striped`, and `--debug`. Defaults are a 512×512 matrix, processor-count threads, five repetitions, and row chunks. Inputs use a fixed seed. Each computed parallel result is checked against sequential multiplication. Timed intervals include creating and joining worker threads, but exclude matrix initialization, sequential validation, and console output.

## Experiments and performance

Measurements below were collected in Release mode with .NET SDK 10.0.403 / runtime 10.0.14 on Windows x64. Each value is the median of five runs; the program verifies every result against sequential multiplication. `--debug` was off. Timings include creating and joining the raw threads. They are machine-specific and may vary with load and CPU model.

Tested matrix sizes: 9, 128, and 512. Tested worker counts: 1, 2, 4, and 8. Run each partitioning strategy for every size/thread pair, for example:

```powershell
foreach ($n in 9,128,512) {
  foreach ($t in 1,2,4,8) {
    foreach ($p in 'rows','columns','striped') {
      dotnet run -c Release -- --size $n --threads $t --repeats 5 --partition $p
    }
  }
}
```

| Size | Threads | Rows (ms) | Columns (ms) | Striped (ms) |
|---:|---:|---:|---:|---:|
| 9 | 1 | 0.311 | 0.312 | 0.279 |
| 9 | 2 | 0.489 | 0.322 | 0.443 |
| 9 | 4 | 0.527 | 0.560 | 0.509 |
| 9 | 8 | 0.890 | 0.982 | 1.031 |
| 128 | 1 | 4.069 | 3.934 | 3.762 |
| 128 | 2 | 2.442 | 2.762 | 3.210 |
| 128 | 4 | 2.624 | 2.453 | 2.338 |
| 128 | 8 | 2.688 | 2.823 | 2.993 |
| 512 | 1 | 353.505 | 350.226 | 351.642 |
| 512 | 2 | 189.130 | 184.661 | 189.834 |
| 512 | 4 | 102.469 | 117.215 | 105.308 |
| 512 | 8 | 69.578 | 82.257 | 63.602 |

All 36 measured configurations reported `correctness=OK`. The 9×9 case got slower as threads were added, consistent with thread creation/join overhead outweighing the tiny computation. At 512×512, using more threads reduced elapsed time from about 351–354 ms (one thread) to 64–82 ms (eight threads), though the best partition varied. At 128×128 the differences were small and noisy. Row chunks write adjacent output cells; column chunks and striped scheduling spread writes across rows and can have different cache behavior. These measurements illustrate the trade-offs but are not universal: CPU core count, memory layout, runtime, and other system activity affect the result.

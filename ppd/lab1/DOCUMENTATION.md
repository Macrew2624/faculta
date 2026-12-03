# Lab 1: Multithreading and Synchronization — Bank Accounts Simulator

## 1. Problem Description & Objectives

The purpose of this laboratory assignment is to demonstrate concurrent programming concepts using POSIX threads (`pthreads`) and mutual exclusion locks (`mutexes`) in C. The core problem requires managing a simulated banking system with $N$ accounts where multiple worker threads concurrently execute large volumes of money transfer operations between randomly chosen accounts.

Key requirements addressed:
1. **Concurrent Transfers:** Multiple worker threads execute non-cooperative transfer operations between accounts.
2. **Concurrency of Disjoint Operations:** Two transactions involving distinct accounts must proceed independently in parallel without contending for the same mutex.
3. **Consistency Invariant:** The total sum of money across all accounts must remain invariant (equal to the initial total balance) at all times.
4. **Periodic & Final Audit:** A consistency check must be executed periodically during runtime as well as definitively at the end of the program.
5. **Lock Granularity Comparison:** The system must implement and evaluate both **fine-grained locking** (per-account mutex) and **coarse-grained locking** (bank-wide global mutex) across varied thread counts and account quantities.

---

## 2. Invariants & Synchronization Rules

### 2.1 Defined Invariants

| Invariant | Formal Definition | Description |
| :--- | :--- | :--- |
| **Total Balance Conservation (Global)** | $\sum_{i=0}^{N-1} \text{balance}_i = \text{InitialTotalBalance}$ | The sum of balances of all accounts in the bank is strictly constant; money is neither created nor destroyed. |
| **Account Flow Conservation (Per-Account)** | $\text{balance}_i = \text{initial}_i + \text{total\_in}_i - \text{total\_out}_i$ | For each account, current balance must strictly match initial balance plus all money transferred in minus all money transferred out. |
| **Global Flow Balance** | $\sum_{i=0}^{N-1} \text{total\_in}_i = \sum_{i=0}^{N-1} \text{total\_out}_i$ | Across all completed transfers, total money credited must equal total money debited. |
| **Non-Negative Balance** | $\forall i: \text{balance}_i \ge 0$ | Accounts cannot be overdrawn beyond their available funds. |

---

### 2.2 Mutex Protection Rules

| Mutex | Scope / Level | Protected Data | Invariant Protected | Acquisition Strategy |
| :--- | :--- | :--- | :--- | :--- |
| `Bank.global_mtx` | Coarse-Grained | All accounts' `balance`, `total_in`, `total_out`, `transfer_count` | All global and per-account invariants | Acquired before any transfer or audit; released immediately after. Serializes all operations. |
| `Account[i].mtx` | Fine-Grained | `Account[i].balance`, `Account[i].total_in`, `Account[i].total_out`, `Account[i].transfer_count` | Per-account balance integrity and non-negativity | Acquired in strictly ascending order: $\min(\text{from}, \text{to})$ followed by $\max(\text{from}, \text{to})$. |
| `All Account Mutexes [0..N-1]` | Fine-Grained Audit | Entire bank snapshot | Global balance conservation & flow consistency | Acquired sequentially from index $0$ to $N-1$; released in reverse order from $N-1$ down to $0$. |

---

## 3. Deadlock Prevention Strategy & Formal Proof

### 3.1 The Deadlock Hazard
In fine-grained locking, a transfer from account $A$ to account $B$ requires locking both $\text{Account}[A]$ and $\text{Account}[B]$. If Thread 1 attempts a transfer $A \to B$ while Thread 2 simultaneously attempts $B \to A$:
- Thread 1 locks $A$ and waits for $B$.
- Thread 2 locks $B$ and waits for $A$.
This forms a circular wait condition ($\text{Thread}_1 \to B \to \text{Thread}_2 \to A \to \text{Thread}_1$), resulting in an unrecoverable deadlock.

### 3.2 Global Total Ordering Proof
To eliminate the circular wait condition (one of Coffman's four necessary conditions for deadlock), we define a strict **total order** $\prec$ over all lock acquisitions based on the unique account index:

$$\text{Lock}(i) \prec \text{Lock}(j) \iff i < j$$

#### Transfer Operation Rule:
For any transfer between distinct accounts $A$ and $B$:
$$\text{first} = \min(A, B), \quad \text{second} = \max(A, B)$$
The executing thread must **always** acquire $\text{Account}[\text{first}].\text{mtx}$ prior to acquiring $\text{Account}[\text{second}].\text{mtx}$.

#### Audit Operation Rule:
To verify the global invariant without stopping other non-conflicting threads, the auditor thread acquires all account mutexes in ascending order:
$$\text{Lock}(0) \to \text{Lock}(1) \to \dots \to \text{Lock}(N-1)$$

#### Mathematical Guarantee:
Since every thread (both transfer workers and the auditor) requests locks strictly in monotonically increasing index order, the directed Resource Allocation Graph (RAG) is a Directed Acyclic Graph (DAG). By Dijkstra's resource hierarchy theorem, **no cycle can ever form**, mathematically proving that the system is **completely deadlock-free**.

---

## 4. Hardware Platform & Test Environment

All performance benchmarks were conducted on the following hardware platform:

- **Processor (CPU):** AMD Ryzen 7 8845HS w/ Radeon 780M Graphics
  - Physical Cores: 8
  - Logical Processors (Threads): 16
  - Base Clock: 3.8 GHz (Boost up to 5.1 GHz)
  - L1/L2/L3 Cache: 512 KB L1, 8 MB L2, 16 MB L3
- **Memory (RAM):** 16.0 GB DDR5
- **Operating System:** Microsoft Windows 11 Pro (64-bit)
- **Compiler:** GCC 15.2.0 (MSYS2 UCRT64 / MinGW-w64)
- **Compilation Flags:** `-std=c11 -O3 -Wall -Wextra -pthread -Iinclude`
- **Cache Line Optimization:** `Account` structures are aligned to 64 bytes (`__attribute__((aligned(64)))`) with padding to eliminate cache invalidation overhead caused by false sharing.

---

## 5. Experimental Performance Evaluation

A test suite executing **3,000,000 independent money transfers** was run across combinations of:
- **Locking Granularity:** Coarse-Grained vs. Fine-Grained
- **Worker Threads:** 1, 2, 4, 8, 16 threads
- **Account Bank Sizes:** 10 accounts (High Contention), 100 accounts (Moderate Contention), 1,000 accounts (Low Contention)
- **Periodic Auditor Interval:** 20 ms background consistency checks

### 5.1 Benchmark Results Table (3,000,000 Operations)

| Accounts | Worker Threads | Coarse-Grained Time (ms) | Coarse-Grained Throughput | Fine-Grained Time (ms) | Fine-Grained Throughput | Speedup (Fine / Coarse) | Consistency Check Status |
| :---: | :---: | :---: | :---: | :---: | :---: | :---: | :---: |
| **10** | 1 | 34.30 ms | 87.47 M ops/s | 65.62 ms | 45.72 M ops/s | **0.52x** | PASSED (0 Failures) |
| **10** | 2 | 105.32 ms | 28.48 M ops/s | 161.75 ms | 18.55 M ops/s | **0.65x** | PASSED (0 Failures) |
| **10** | 4 | 83.47 ms | 35.94 M ops/s | 145.17 ms | 20.66 M ops/s | **0.57x** | PASSED (0 Failures) |
| **10** | 8 | 134.45 ms | 22.31 M ops/s | 204.92 ms | 14.64 M ops/s | **0.66x** | PASSED (0 Failures) |
| **10** | 16 | 159.14 ms | 18.85 M ops/s | 208.46 ms | 14.39 M ops/s | **0.76x** | PASSED (0 Failures) |
| **100** | 1 | 59.60 ms | 50.33 M ops/s | 48.47 ms | 61.89 M ops/s | **1.23x** | PASSED (0 Failures) |
| **100** | 2 | 85.95 ms | 34.90 M ops/s | 117.05 ms | 25.63 M ops/s | **0.73x** | PASSED (0 Failures) |
| **100** | 4 | 115.19 ms | 26.04 M ops/s | 120.25 ms | 24.95 M ops/s | **0.96x** | PASSED (0 Failures) |
| **100** | 8 | 182.85 ms | 16.41 M ops/s | 105.50 ms | 28.44 M ops/s | **1.73x** | PASSED (0 Failures) |
| **100** | 16 | 243.97 ms | 12.30 M ops/s | 137.54 ms | 21.81 M ops/s | **1.77x** | PASSED (0 Failures) |
| **1000** | 1 | 34.72 ms | 86.40 M ops/s | 57.49 ms | 52.19 M ops/s | **0.60x** | PASSED (0 Failures) |
| **1000** | 2 | 119.90 ms | 25.02 M ops/s | 87.80 ms | 34.17 M ops/s | **1.37x** | PASSED (0 Failures) |
| **1000** | 4 | 110.39 ms | 27.18 M ops/s | 76.69 ms | 39.12 M ops/s | **1.44x** | PASSED (0 Failures) |
| **1000** | 8 | 152.09 ms | 19.73 M ops/s | 52.17 ms | 57.51 M ops/s | **2.92x** | PASSED (0 Failures) |
| **1000** | 16 | 243.42 ms | 12.32 M ops/s | 33.90 ms | 88.48 M ops/s | **7.18x** | PASSED (0 Failures) |

---

## 6. Analysis & Discussion

### 6.1 Contention vs. Locking Overhead
1. **High Contention (10 Accounts):**
   When only 10 accounts exist, the probability of two concurrent threads picking an overlapping pair of accounts is very high ($\approx 20\% - 40\%$). Under this scenario, fine-grained locking suffers from:
   - Double lock/unlock operations per transfer (locking two mutexes instead of one).
   - High thread suspension and context switching rate due to mutex contention.
   Consequently, coarse-grained locking is faster because a single mutex lock/unlock has lower overhead than two sequential mutex operations when execution is largely serialized anyway.

2. **Low Contention (1,000 Accounts):**
   When 1,000 accounts exist, the probability of collision is minuscule ($< 0.2\%$). Threads operate on disjoint subsets of accounts almost all the time.
   - Fine-grained locking achieves massive true parallelism: as thread count increases from 2 to 16, elapsed time drops from **87.8 ms** down to **33.9 ms** (throughput reaches **88.48 million ops/sec**).
   - Coarse-grained locking exhibits severe contention: as thread count increases, elapsed time deteriorates from **119.9 ms** up to **243.4 ms** because all 16 threads must wait in line for the single global mutex.
   - At 16 threads, fine-grained locking achieves a **7.18x speedup** over coarse-grained locking.

### 6.2 Amdahl's Law in Action
Coarse-grained locking turns the critical section into 100% serialized code. As predicted by Amdahl's Law, adding more CPU cores does not increase throughput; instead, it degrades throughput due to lock convoying, kernel spinlock/futex contention, and cache-line ping-ponging on the single mutex variable.

Fine-grained locking decomposes the shared state into independent partitionable resources, allowing scaling proportional to available hardware concurrency ($8$ physical cores / $16$ logical threads).

---

## 7. Build and Run Instructions

### Compilation
Using `make` or `mingw32-make`:
```bash
mingw32-make
```
Direct GCC command:
```bash
gcc -std=c11 -O3 -Wall -Wextra -pthread -Iinclude src/main.c src/bank.c -o bin/bank_sim.exe
```

### Running the Simulator
```bash
# Fine-grained locking with 8 threads, 1000 accounts, 5,000,000 transfers, 20ms audit
.\bin\bank_sim.exe -t 8 -a 1000 -o 5000000 -g fine -i 20

# Coarse-grained locking comparison
.\bin\bank_sim.exe -t 8 -a 1000 -o 5000000 -g coarse -i 20
```

### Automated Benchmark Suite
Run the automated test runner script:
```powershell
powershell -ExecutionPolicy Bypass -File .\benchmark.ps1 -Operations 1000000 -IntervalMs 20
```
Outputs raw CSV records to `results/benchmark_results.csv` and displays a formatted markdown comparison table in the console.

#include "bank.h"
#include <stdio.h>
#include <stdlib.h>
#include <string.h>
#include <time.h>
#include <windows.h>

static double get_time_sec(void) {
    LARGE_INTEGER freq, counter;
    QueryPerformanceFrequency(&freq);
    QueryPerformanceCounter(&counter);
    return (double)counter.QuadPart / (double)freq.QuadPart;
}

typedef struct {
    uint64_t state;
} FastRng;

static inline void rng_init(FastRng *rng, uint64_t seed) {
    rng->state = seed ? seed : 0x853c49e6748fea9bULL;
}

static inline uint64_t rng_next(FastRng *rng) {
    uint64_t z = (rng->state += 0x9e3779b97f4a7c15ULL);
    z = (z ^ (z >> 30)) * 0xbf58476d1ce4e5b9ULL;
    z = (z ^ (z >> 27)) * 0x94d049bb133111ebULL;
    return z ^ (z >> 31);
}

static inline int rng_range(FastRng *rng, int min_val, int max_val) {
    if (min_val >= max_val) return min_val;
    uint64_t range = (uint64_t)(max_val - min_val + 1);
    return min_val + (int)(rng_next(rng) % range);
}

typedef struct {
    int thread_id;
    Bank *bank;
    long long operations_to_run;
    long long max_transfer;
    long long successful_transfers;
    long long failed_transfers;
    uint64_t seed;
} WorkerContext;

static void *worker_func(void *arg) {
    WorkerContext *ctx = (WorkerContext *)arg;
    FastRng rng;
    rng_init(&rng, ctx->seed);

    int num_accounts = ctx->bank->num_accounts;

    for (long long i = 0; i < ctx->operations_to_run; i++) {
        int from_id = rng_range(&rng, 0, num_accounts - 1);
        int to_id = rng_range(&rng, 0, num_accounts - 2);
        if (to_id >= from_id) {
            to_id++;
        }

        long long amount = (long long)rng_range(&rng, 1, (int)ctx->max_transfer);

        if (bank_transfer(ctx->bank, from_id, to_id, amount)) {
            ctx->successful_transfers++;
        } else {
            ctx->failed_transfers++;
        }
    }

    return NULL;
}

int main(int argc, char *argv[]) {
    int num_threads = 4;
    int num_accounts = 100;
    long long total_ops = 500000LL;
    LockGranularity granularity = LOCK_FINE_GRAINED;
    long long initial_balance = DEFAULT_INITIAL_BALANCE;
    long long max_transfer = DEFAULT_MAX_TRANSFER;
    int audit_interval_ms = 50;
    bool csv_mode = false;

    for (int i = 1; i < argc; i++) {
        if (strcmp(argv[i], "-t") == 0 || strcmp(argv[i], "--threads") == 0) {
            if (++i < argc) num_threads = atoi(argv[i]);
        } else if (strcmp(argv[i], "-a") == 0 || strcmp(argv[i], "--accounts") == 0) {
            if (++i < argc) num_accounts = atoi(argv[i]);
        } else if (strcmp(argv[i], "-o") == 0 || strcmp(argv[i], "--ops") == 0) {
            if (++i < argc) total_ops = atoll(argv[i]);
        } else if (strcmp(argv[i], "-g") == 0 || strcmp(argv[i], "--granularity") == 0) {
            if (++i < argc) {
                if (strcmp(argv[i], "coarse") == 0) {
                    granularity = LOCK_COARSE_GRAINED;
                } else if (strcmp(argv[i], "fine") == 0) {
                    granularity = LOCK_FINE_GRAINED;
                } else {
                    fprintf(stderr, "Invalid granularity: %s (use 'fine' or 'coarse')\n", argv[i]);
                    return EXIT_FAILURE;
                }
            }
        } else if (strcmp(argv[i], "-b") == 0 || strcmp(argv[i], "--balance") == 0) {
            if (++i < argc) initial_balance = atoll(argv[i]);
        } else if (strcmp(argv[i], "-m") == 0 || strcmp(argv[i], "--max-transfer") == 0) {
            if (++i < argc) max_transfer = atoll(argv[i]);
        } else if (strcmp(argv[i], "-i") == 0 || strcmp(argv[i], "--interval") == 0) {
            if (++i < argc) audit_interval_ms = atoi(argv[i]);
        } else if (strcmp(argv[i], "-c") == 0 || strcmp(argv[i], "--csv") == 0) {
            csv_mode = true;
        } else if (strcmp(argv[i], "-h") == 0 || strcmp(argv[i], "--help") == 0) {
            print_usage(argv[0]);
            return EXIT_SUCCESS;
        } else {
            fprintf(stderr, "Unknown option: %s\n", argv[i]);
            print_usage(argv[0]);
            return EXIT_FAILURE;
        }
    }

    if (num_threads <= 0 || num_accounts < 2 || total_ops <= 0) {
        fprintf(stderr, "Error: Invalid parameters (need threads > 0, accounts >= 2, ops > 0).\n");
        return EXIT_FAILURE;
    }

    if (!csv_mode) {
        printf("Lock Granularity:    %s\n", granularity == LOCK_FINE_GRAINED ? "FINE-GRAINED (Per-Account Mutex)" : "COARSE-GRAINED (Global Mutex)");
        printf("Worker Threads:      %d\n", num_threads);
        printf("Number of Accounts:  %d\n", num_accounts);
        printf("Total Operations:    %lld\n", total_ops);
        printf("Initial Balance/Acc: $%lld (Total Bank: $%lld)\n", initial_balance, (long long)num_accounts * initial_balance);
        printf("Max Transfer Amount: $%lld\n", max_transfer);
        printf("Periodic Audit:      %s (%d ms)\n", audit_interval_ms > 0 ? "ENABLED" : "DISABLED", audit_interval_ms);
    }

    Bank *bank = bank_create(num_accounts, initial_balance, granularity, audit_interval_ms);

    pthread_t *threads = (pthread_t *)malloc(sizeof(pthread_t) * (size_t)num_threads);
    WorkerContext *contexts = (WorkerContext *)malloc(sizeof(WorkerContext) * (size_t)num_threads);

    long long ops_per_thread = total_ops / num_threads;
    long long remainder_ops = total_ops % num_threads;

    bank_start_auditor(bank);

    double start_time = get_time_sec();

    for (int t = 0; t < num_threads; t++) {
        contexts[t].thread_id = t;
        contexts[t].bank = bank;
        contexts[t].operations_to_run = ops_per_thread + (t < remainder_ops ? 1 : 0);
        contexts[t].max_transfer = max_transfer;
        contexts[t].successful_transfers = 0;
        contexts[t].failed_transfers = 0;
        contexts[t].seed = ((uint64_t)(t + 1) * 0x5851f42d4c957f2dULL) ^ (uint64_t)time(NULL);

        if (pthread_create(&threads[t], NULL, worker_func, &contexts[t]) != 0) {
            perror("Failed to create worker thread");
            exit(EXIT_FAILURE);
        }
    }

    long long total_successful = 0;
    long long total_failed = 0;
    for (int t = 0; t < num_threads; t++) {
        pthread_join(threads[t], NULL);
        total_successful += contexts[t].successful_transfers;
        total_failed += contexts[t].failed_transfers;
    }

    bank_stop_auditor(bank);

    double end_time = get_time_sec();
    double elapsed_sec = end_time - start_time;
    double elapsed_ms = elapsed_sec * 1000.0;
    double ops_per_sec = (double)total_ops / elapsed_sec;

    AuditResult final_audit = bank_verify_consistency(bank, !csv_mode);

    if (csv_mode) {
        printf("%s,%d,%d,%lld,%.3f,%.2f,%lld,%lld,%d\n",
               granularity == LOCK_FINE_GRAINED ? "fine" : "coarse",
               num_threads,
               num_accounts,
               total_ops,
               elapsed_ms,
               ops_per_sec,
               bank->audit_count,
               bank->audit_failures,
               final_audit.passed ? 1 : 0);
    } else {
        printf("\nEXECUTION & PERFORMANCE SUMMARY\n");
        printf("Execution Time:      %.3f ms (%.4f seconds)\n", elapsed_ms, elapsed_sec);
        printf("Throughput:          %.2f operations/sec\n", ops_per_sec);
        printf("Successful Transfers:%lld (%.2f%%)\n", total_successful, 100.0 * (double)total_successful / (double)total_ops);
        printf("Failed Transfers:    %lld (%.2f%%)\n", total_failed, 100.0 * (double)total_failed / (double)total_ops);
        printf("Periodic Audits Run: %lld (Failures: %lld)\n", bank->audit_count, bank->audit_failures);
        printf("Final Audit Status:  %s\n", final_audit.passed ? "ALL INVARIANTS SATISFIED [PASS]" : "INVARIANT VIOLATION DETECTED [FAIL]");
    }

    free(threads);
    free(contexts);
    bank_destroy(bank);

    return final_audit.passed ? EXIT_SUCCESS : EXIT_FAILURE;
}

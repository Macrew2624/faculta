#ifndef BANK_H
#define BANK_H

#include <pthread.h>
#include <stdbool.h>
#include <stdint.h>

#define CACHE_LINE_SIZE 64
#define DEFAULT_INITIAL_BALANCE 1000LL
#define DEFAULT_MAX_TRANSFER 100LL

typedef enum {
    LOCK_FINE_GRAINED = 0,
    LOCK_COARSE_GRAINED = 1
} LockGranularity;

typedef struct {
    int id;
    long long balance;
    long long initial_balance;
    long long total_in;
    long long total_out;
    long long transfer_count;
    pthread_mutex_t mtx;
    char _padding[CACHE_LINE_SIZE];
} __attribute__((aligned(CACHE_LINE_SIZE))) Account;

typedef struct {
    int num_accounts;
    Account *accounts;
    long long initial_total_balance;
    LockGranularity granularity;

    pthread_mutex_t global_mtx;

    volatile bool is_running;
    int audit_interval_ms;
    long long audit_count;
    long long audit_failures;
    pthread_t auditor_thread;
    pthread_mutex_t auditor_mtx;

    long long total_transfers_attempted;
    long long total_transfers_successful;
    long long total_transfers_insufficient_funds;
} Bank;

typedef struct {
    bool passed;
    long long current_total_balance;
    long long expected_total_balance;
    long long total_in;
    long long total_out;
    long long accounts_checked;
    int first_failing_account_id;
} AuditResult;

Bank *bank_create(int num_accounts, long long initial_balance, LockGranularity granularity, int audit_interval_ms);
void bank_destroy(Bank *bank);

void bank_start_auditor(Bank *bank);
void bank_stop_auditor(Bank *bank);

bool bank_transfer(Bank *bank, int from_id, int to_id, long long amount);
AuditResult bank_verify_consistency(Bank *bank, bool print_details);

#endif

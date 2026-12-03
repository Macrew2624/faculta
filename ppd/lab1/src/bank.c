#include "bank.h"
#include <stdio.h>
#include <stdlib.h>
#include <string.h>
#include <windows.h>

static void platform_sleep_ms(int ms) {
    Sleep(ms);
}

static void *auditor_worker(void *arg) {
    Bank *bank = (Bank *)arg;
    while (bank->is_running) {
        platform_sleep_ms(bank->audit_interval_ms);
        if (!bank->is_running) break;

        AuditResult res = bank_verify_consistency(bank, false);
        bank->audit_count++;
        if (!res.passed) {
            bank->audit_failures++;
            fprintf(stderr, "[AUDIT WARNING] Periodic consistency check FAILED! (Total: %lld, Expected: %lld)\n",
                    res.current_total_balance, res.expected_total_balance);
        }
    }
    return NULL;
}

Bank *bank_create(int num_accounts, long long initial_balance, LockGranularity granularity, int audit_interval_ms) {
    Bank *bank = (Bank *)calloc(1, sizeof(Bank));
    if (!bank) {
        perror("Failed to allocate Bank");
        exit(EXIT_FAILURE);
    }

    bank->num_accounts = num_accounts;
    bank->granularity = granularity;
    bank->audit_interval_ms = audit_interval_ms;
    bank->initial_total_balance = (long long)num_accounts * initial_balance;
    bank->is_running = false;
    bank->audit_count = 0;
    bank->audit_failures = 0;
    bank->total_transfers_attempted = 0;
    bank->total_transfers_successful = 0;
    bank->total_transfers_insufficient_funds = 0;

    pthread_mutex_init(&bank->global_mtx, NULL);
    pthread_mutex_init(&bank->auditor_mtx, NULL);

    size_t accounts_size = (size_t)num_accounts * sizeof(Account);
    bank->accounts = (Account *)_aligned_malloc(accounts_size, CACHE_LINE_SIZE);
    if (!bank->accounts) {
        bank->accounts = (Account *)malloc(accounts_size);
        if (!bank->accounts) {
            perror("Failed to allocate accounts");
            free(bank);
            exit(EXIT_FAILURE);
        }
    }

    memset(bank->accounts, 0, accounts_size);
    for (int i = 0; i < num_accounts; i++) {
        bank->accounts[i].id = i;
        bank->accounts[i].balance = initial_balance;
        bank->accounts[i].initial_balance = initial_balance;
        bank->accounts[i].total_in = 0;
        bank->accounts[i].total_out = 0;
        bank->accounts[i].transfer_count = 0;
        pthread_mutex_init(&bank->accounts[i].mtx, NULL);
    }

    return bank;
}

void bank_destroy(Bank *bank) {
    if (!bank) return;

    if (bank->is_running) {
        bank_stop_auditor(bank);
    }

    for (int i = 0; i < bank->num_accounts; i++) {
        pthread_mutex_destroy(&bank->accounts[i].mtx);
    }

    _aligned_free(bank->accounts);

    pthread_mutex_destroy(&bank->global_mtx);
    pthread_mutex_destroy(&bank->auditor_mtx);
    free(bank);
}

void bank_start_auditor(Bank *bank) {
    if (bank->audit_interval_ms <= 0) return;
    bank->is_running = true;
    if (pthread_create(&bank->auditor_thread, NULL, auditor_worker, bank) != 0) {
        perror("Failed to start auditor thread");
        bank->is_running = false;
    }
}

void bank_stop_auditor(Bank *bank) {
    if (!bank->is_running) return;
    bank->is_running = false;
    pthread_join(bank->auditor_thread, NULL);
}

bool bank_transfer(Bank *bank, int from_id, int to_id, long long amount) {
    if (from_id == to_id || from_id < 0 || from_id >= bank->num_accounts ||
        to_id < 0 || to_id >= bank->num_accounts || amount <= 0) {
        return false;
    }

    bool success = false;

    if (bank->granularity == LOCK_COARSE_GRAINED) {
        pthread_mutex_lock(&bank->global_mtx);

        if (bank->accounts[from_id].balance >= amount) {
            bank->accounts[from_id].balance -= amount;
            bank->accounts[from_id].total_out += amount;
            bank->accounts[from_id].transfer_count++;

            bank->accounts[to_id].balance += amount;
            bank->accounts[to_id].total_in += amount;
            bank->accounts[to_id].transfer_count++;
            success = true;
        }

        pthread_mutex_unlock(&bank->global_mtx);
    } else {
        int first_id = (from_id < to_id) ? from_id : to_id;
        int second_id = (from_id < to_id) ? to_id : from_id;

        pthread_mutex_lock(&bank->accounts[first_id].mtx);
        pthread_mutex_lock(&bank->accounts[second_id].mtx);

        if (bank->accounts[from_id].balance >= amount) {
            bank->accounts[from_id].balance -= amount;
            bank->accounts[from_id].total_out += amount;
            bank->accounts[from_id].transfer_count++;

            bank->accounts[to_id].balance += amount;
            bank->accounts[to_id].total_in += amount;
            bank->accounts[to_id].transfer_count++;
            success = true;
        }

        pthread_mutex_unlock(&bank->accounts[second_id].mtx);
        pthread_mutex_unlock(&bank->accounts[first_id].mtx);
    }

    return success;
}

AuditResult bank_verify_consistency(Bank *bank, bool print_details) {
    AuditResult res;
    memset(&res, 0, sizeof(AuditResult));
    res.passed = true;
    res.expected_total_balance = bank->initial_total_balance;
    res.first_failing_account_id = -1;

    if (bank->granularity == LOCK_COARSE_GRAINED) {
        pthread_mutex_lock(&bank->global_mtx);
    } else {
        for (int i = 0; i < bank->num_accounts; i++) {
            pthread_mutex_lock(&bank->accounts[i].mtx);
        }
    }

    for (int i = 0; i < bank->num_accounts; i++) {
        Account *acc = &bank->accounts[i];
        res.current_total_balance += acc->balance;
        res.total_in += acc->total_in;
        res.total_out += acc->total_out;
        res.accounts_checked++;

        /* Invariant: Balance must equal Initial Balance + Total In - Total Out */
        long long expected_acc_balance = acc->initial_balance + acc->total_in - acc->total_out;
        if (acc->balance != expected_acc_balance) {
            res.passed = false;
            if (res.first_failing_account_id == -1) {
                res.first_failing_account_id = acc->id;
            }
        }

        if (acc->balance < 0) {
            res.passed = false;
            if (res.first_failing_account_id == -1) {
                res.first_failing_account_id = acc->id;
            }
        }
    }

    if (res.current_total_balance != res.expected_total_balance) {
        res.passed = false;
    }

    if (res.total_in != res.total_out) {
        res.passed = false;
    }

    if (bank->granularity == LOCK_COARSE_GRAINED) {
        pthread_mutex_unlock(&bank->global_mtx);
    } else {
        for (int i = bank->num_accounts - 1; i >= 0; i--) {
            pthread_mutex_unlock(&bank->accounts[i].mtx);
        }
    }

    if (print_details) {
        printf("\nAUDIT RESULT\n");
        printf("Status:                     %s\n", res.passed ? "PASSED [OK]" : "FAILED [VIOLATION]");
        printf("Accounts Checked:           %lld\n", res.accounts_checked);
        printf("Initial Total Balance:      $%lld\n", res.expected_total_balance);
        printf("Current Total Balance:      $%lld\n", res.current_total_balance);
        printf("Difference:                 $%lld\n", res.current_total_balance - res.expected_total_balance);
        printf("Total Money Transferred In: $%lld\n", res.total_in);
        printf("Total Money Transferred Out:$%lld\n", res.total_out);
        printf("Conservation Discrepancy:   $%lld\n", res.total_in - res.total_out);
        if (!res.passed && res.first_failing_account_id != -1) {
            printf("First Failing Account ID:   #%d\n", res.first_failing_account_id);
        }
    }

    return res;
}

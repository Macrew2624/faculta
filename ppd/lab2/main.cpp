#include <iostream>
#include <vector>
#include <queue>
#include <thread>
#include <mutex>
#include <condition_variable>
#include <chrono>
#include <numeric>
#include <random>
#include <iomanip>

using namespace std;

template <typename T>
class BoundedQueue {
private:
    queue<T> queue_;
    size_t capacity_;
    bool finished_ = false;

    mutex mtx_;
    condition_variable cv_not_full_;
    condition_variable cv_not_empty_;

public:
    explicit BoundedQueue(size_t capacity) : capacity_(capacity) {}

    void push(T value) {
        unique_lock<mutex> lock(mtx_);
        cv_not_full_.wait(lock, [this]() { return queue_.size() < capacity_; });

        queue_.push(move(value));

        cv_not_empty_.notify_one();
    }

    bool pop(T& value) {
        unique_lock<mutex> lock(mtx_);
        cv_not_empty_.wait(lock, [this]() { return !queue_.empty() || finished_; });

        if (queue_.empty() && finished_) {
            return false;
        }

        value = queue_.front();
        queue_.pop();

        cv_not_full_.notify_one();
        return true;
    }

    void set_finished() {
        unique_lock<mutex> lock(mtx_);
        finished_ = true;

        cv_not_empty_.notify_all();
    }
};

long long compute_sequential(const vector<int>& a, const vector<int>& b) {
    long long sum = 0;
    for (size_t i = 0; i < a.size(); ++i) {
        sum += static_cast<long long>(a[i]) * b[i];
    }
    return sum;
}

void producer_thread(const vector<int>& a, const vector<int>& b, BoundedQueue<long long>& queue) {
    for (size_t i = 0; i < a.size(); ++i) {
        long long product = static_cast<long long>(a[i]) * b[i];
        queue.push(product);
    }
    queue.set_finished();
}

void consumer_thread(BoundedQueue<long long>& queue, long long& total_sum) {
    long long partial_product = 0;
    long long sum = 0;
    while (queue.pop(partial_product)) {
        sum += partial_product;  
    }
    total_sum = sum;
}

long long run_producer_consumer(const vector<int>& a, const vector<int>& b, size_t queue_size, double& elapsed_ms) {
    BoundedQueue<long long> queue(queue_size);
    long long total_sum = 0;

    auto start = chrono::high_resolution_clock::now();

    thread producer(producer_thread, cref(a), cref(b), ref(queue));
    thread consumer(consumer_thread, ref(queue), ref(total_sum));

    producer.join();
    consumer.join();

    auto end = chrono::high_resolution_clock::now();
    elapsed_ms = chrono::duration<double, milli>(end - start).count();

    return total_sum;
}

int main() {
    constexpr size_t N = 1'000'000;
    cout << "Generating vectors of size " << N << "...\n" << flush;

    vector<int> a(N);
    vector<int> b(N);

    mt19937 rng(42);
    uniform_int_distribution<int> dist(1, 10);
    for (size_t i = 0; i < N; ++i) {
        a[i] = dist(rng);
        b[i] = dist(rng);
    }

    auto start_seq = chrono::high_resolution_clock::now();
    long long expected_sum = compute_sequential(a, b);
    auto end_seq = chrono::high_resolution_clock::now();
    double seq_ms = chrono::duration<double, milli>(end_seq - start_seq).count();

    cout << "Sequential result : " << expected_sum << " in " << fixed << setprecision(2) << seq_ms << " ms\n\n";

    vector<size_t> test_queue_sizes = {1, 10, 50, 100, 500, 1000, 5000, 10000, 50000, 100000};

    cout << setw(15) << "Queue Capacity   " 
         << setw(18) << "Execution Time (ms)" 
         << setw(12) << "Correct?" << "\n";

    for (size_t q_size : test_queue_sizes) {
        double elapsed_ms = 0.0;
        long long result = run_producer_consumer(a, b, q_size, elapsed_ms);
        bool is_correct = (result == expected_sum);

        cout << setw(15) << q_size 
             << setw(18) << fixed << setprecision(2) << elapsed_ms 
             << setw(12) << (is_correct ? "OK" : "FAILED") << "\n" << flush;
    }

    return 0;
}

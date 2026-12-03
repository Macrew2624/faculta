using System.Diagnostics;

enum Partition { RowChunks, ColumnChunks, Striped }

sealed class Work
{
    public required double[,] A { get; init; }
    public required double[,] B { get; init; }
    public required double[,] C { get; init; }
    public required int ThreadNumber { get; init; }
    public required int ThreadCount { get; init; }
    public required Partition Partition { get; init; }
    public required bool Debug { get; init; }
}

static class Program
{
    static void ComputeElement(double[,] a, double[,] b, double[,] c, int row, int column)
    {
        double sum = 0;
        for (int k = 0; k < a.GetLength(1); k++) sum += a[row, k] * b[k, column];
        c[row, column] = sum;
    }
  
    static void ComputeRange(object? state)
    {
        var w = (Work)state!;
        int rows = w.C.GetLength(0), columns = w.C.GetLength(1);
        int total = checked(rows * columns);

        void ComputeAt(int index)
        {
            int row, column;
            if (w.Partition == Partition.ColumnChunks)
            {
                row = index % rows;
                column = index / rows;
            }
            else
            {
                row = index / columns;
                column = index % columns;
            }
            if (w.Debug)
                lock (Console.Out) Console.WriteLine($"row={row}, column={column}, thread={w.ThreadNumber}");
            ComputeElement(w.A, w.B, w.C, row, column);
        }

        if (w.Partition == Partition.Striped)
        {
            for (int index = w.ThreadNumber; index < total; index += w.ThreadCount) ComputeAt(index);
        }
        else
        {
            int start = (int)((long)total * w.ThreadNumber / w.ThreadCount);
            int end = (int)((long)total * (w.ThreadNumber + 1) / w.ThreadCount);
            for (int index = start; index < end; index++) ComputeAt(index);
        }
    }

    static Partition ParsePartition(string value) => value.ToLowerInvariant() switch
    {
        "rows" => Partition.RowChunks,
        "columns" => Partition.ColumnChunks,
        "striped" => Partition.Striped,
        _ => throw new ArgumentException("Partition must be rows, columns, or striped.")
    };

    static double[,] Multiply(double[,] a, double[,] b, int threadCount, Partition partition, bool debug, out double elapsedMs)
    {
        var c = new double[a.GetLength(0), b.GetLength(1)];
        var threads = new Thread[threadCount];
        var watch = Stopwatch.StartNew();
        for (int id = 0; id < threadCount; id++)
        {
            var work = new Work { A = a, B = b, C = c, ThreadNumber = id,
                ThreadCount = threadCount, Partition = partition, Debug = debug };
            threads[id] = new Thread(ComputeRange);
            threads[id].Start(work);
        }
        foreach (var thread in threads) thread.Join();
        watch.Stop();
        elapsedMs = watch.Elapsed.TotalMilliseconds;
        return c;
    }

    static double[,] MultiplySequential(double[,] a, double[,] b)
    {
        var c = new double[a.GetLength(0), b.GetLength(1)];
        for (int r = 0; r < c.GetLength(0); r++)
            for (int col = 0; col < c.GetLength(1); col++) ComputeElement(a, b, c, r, col);
        return c;
    }

    static bool Same(double[,] x, double[,] y)
    {
        for (int r = 0; r < x.GetLength(0); r++)
            for (int c = 0; c < x.GetLength(1); c++)
                if (Math.Abs(x[r, c] - y[r, c]) > 1e-9) return false;
        return true;
    }

    static void Main(string[] args)
    {
        try
        {
            int size = 512, threads = Environment.ProcessorCount, repeats = 5;
            bool debug = false;
            Partition partition = Partition.RowChunks;
            for (int i = 0; i < args.Length; i++)
            {
                switch (args[i])
                {
                    case "--size": size = int.Parse(args[++i]); break;
                    case "--threads": threads = int.Parse(args[++i]); break;
                    case "--repeats": repeats = int.Parse(args[++i]); break;
                    case "--partition": partition = ParsePartition(args[++i]); break;
                    case "--debug": debug = true; break;
                    case "--help":
                        Console.WriteLine("Usage: dotnet run -c Release -- [--size N] [--threads N] [--repeats N] [--partition rows|columns|striped] [--debug]");
                        return;
                    default: throw new ArgumentException($"Unknown argument: {args[i]}");
                }
            }
            if (size < 1 || threads < 1 || repeats < 1) throw new ArgumentException("Size, threads, and repeats must be positive.");

            var random = new Random(12345);
            var a = new double[size, size];
            var b = new double[size, size];
            for (int r = 0; r < size; r++)
                for (int c = 0; c < size; c++) { a[r, c] = random.Next(0, 10); b[r, c] = random.Next(0, 10); }

            var expected = MultiplySequential(a, b);
            var times = new double[repeats];
            for (int i = 0; i < repeats; i++)
            {
                var result = Multiply(a, b, threads, partition, debug, out times[i]);
                if (!Same(expected, result)) throw new InvalidOperationException("Result differs from sequential multiplication.");
            }
            Array.Sort(times);
            string partitionName = partition switch
            {
                Partition.RowChunks => "rows",
                Partition.ColumnChunks => "columns",
                _ => "striped"
            };
            Console.WriteLine($"partition={partitionName}, size={size}x{size}, threads={threads}, repeats={repeats}, median_ms={times[times.Length / 2]:F3}, correctness=OK");
        }
        catch (Exception e)
        {
            Console.Error.WriteLine(e.Message);
            Environment.ExitCode = 1;
        }
    }
}

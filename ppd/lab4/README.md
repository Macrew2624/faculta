# Lab 4 — HTTP downloads with socket callbacks and TPL

The console application downloads multiple HTTP resources concurrently using `Socket.BeginConnect`/`EndConnect`, `BeginSend`/`EndSend`, and `BeginReceive`/`EndReceive`.

It provides three implementations:

- `callbacks`: callback-driven connect, partial-send handling, incremental header parsing, and receive loop.
- `continuations`: callback-backed `TaskCompletionSource` wrappers joined with `ContinueWith`.
- `async`: the same wrappers composed with `async`/`await`.

The parser prints response headers, reads `Content-Length` case-insensitively, decodes chunked transfer encoding, and supports bodies delimited by connection close. The request uses `Connection: close`, so chunked and lengthless responses are read until the server closes the connection. HTTPS and redirects are not implemented. Supply one or more URLs; `--output` changes the filename for the immediately preceding URL.

## Build and run

Requires the .NET 10 SDK.

```powershell
cd lab4
dotnet build -c Release
dotnet run -c Release -- --mode callbacks --url http://example.com/ --output example.html --url http://example.org/
dotnet run -c Release -- --mode continuations --url http://example.com/
dotnet run -c Release -- --mode async --url http://example.com/
```

Only `Main` calls `Task.WaitAll`, after all download tasks have been created. The callback and task wrappers use completion sources to signal external socket events.

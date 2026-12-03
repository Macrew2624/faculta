using System.Net;
using System.Net.Sockets;
using System.Text;

sealed record Download(string Url, string Output);

sealed class ResponseReader
{
    private readonly MemoryStream header = new();
    private readonly MemoryStream body = new();
    private bool gotHeader;
    private int? contentLength;
    private bool chunked;
    public bool Complete { get; private set; }
    public byte[] Body { get; private set; } = Array.Empty<byte>();

    public void Add(byte[] data, int count)
    {
        int offset = 0;
        if (!gotHeader)
        {
            for (; offset < count; offset++)
            {
                header.WriteByte(data[offset]);
                if (header.Length >= 4)
                {
                    var bytes = header.GetBuffer();
                    int n = (int)header.Length;
                    if (bytes[n - 4] == 13 && bytes[n - 3] == 10 && bytes[n - 2] == 13 && bytes[n - 1] == 10)
                    {
                        ParseHeader(Encoding.ASCII.GetString(bytes, 0, n));
                        gotHeader = true;
                        offset++;
                        break;
                    }
                }
            }
        }
        if (gotHeader && offset < count)
            body.Write(data, offset, count - offset);
        if (gotHeader && contentLength is int length && body.Length >= length)
        {
            Body = body.ToArray().AsSpan(0, length).ToArray();
            Complete = true;
        }
    }

    private void ParseHeader(string text)
    {
        Console.WriteLine(text.TrimEnd());
        foreach (var line in text.Split("\r\n", StringSplitOptions.RemoveEmptyEntries).Skip(1))
        {
            int colon = line.IndexOf(':');
            if (colon > 0 && line[..colon].Trim().Equals("Content-Length", StringComparison.OrdinalIgnoreCase))
                contentLength = int.Parse(line[(colon + 1)..].Trim());
            if (colon > 0 && line[..colon].Trim().Equals("Transfer-Encoding", StringComparison.OrdinalIgnoreCase))
                chunked = line[(colon + 1)..].Contains("chunked", StringComparison.OrdinalIgnoreCase);
        }
    }

    public void Finish()
    {
        if (Complete) return;
        byte[] bytes = body.ToArray();
        if (chunked) Body = DecodeChunked(bytes);
        else if (contentLength is int length)
        {
            if (bytes.Length < length) throw new EndOfStreamException("Response ended before Content-Length bytes arrived.");
            Body = bytes.AsSpan(0, length).ToArray();
        }
        else Body = bytes;
        Complete = true;
    }

    private static byte[] DecodeChunked(byte[] bytes)
    {
        using var output = new MemoryStream();
        int offset = 0;

        while (true)
        {
            int lineEnd = FindCrlf(bytes, offset);
            if (lineEnd < 0) throw new InvalidDataException("Incomplete chunk size.");

            string sizeText = Encoding.ASCII.GetString(bytes, offset, lineEnd - offset).Split(';')[0];
            if (!int.TryParse(sizeText, System.Globalization.NumberStyles.HexNumber, null, out int size))
                throw new InvalidDataException("Invalid chunk size.");

            offset = lineEnd + 2;
            if (size == 0) return output.ToArray();

            if (offset + size + 2 > bytes.Length || bytes[offset + size] != 13 || bytes[offset + size + 1] != 10)
                throw new InvalidDataException("Incomplete chunk data.");

            output.Write(bytes, offset, size);
            offset += size + 2;
        }
    }

    private static int FindCrlf(byte[] bytes, int start)
    {
        for (int i = start; i + 1 < bytes.Length; i++)
            if (bytes[i] == 13 && bytes[i + 1] == 10) return i;
        return -1;
    }
}

sealed class DownloadState
{
    public required Download Item;
    public required Socket Socket;
    public required EndPoint Endpoint;
    public required byte[] Request;
    public required ResponseReader Reader;
    public byte[] Buffer = new byte[8192];
    public int Sent;
    public Action<DownloadState, Exception?>? Finished;
}

static class Program
{
    static List<Download> ParseDownloads(string[] args, out string mode)
    {
        mode = "callbacks";
        var result = new List<Download>();
        for (int i = 0; i < args.Length; i++)
        {
            if (args[i] == "--mode") mode = args[++i].ToLowerInvariant();
            else if (args[i] == "--url")
            {
                var url = args[++i];
                string name = Path.GetFileName(new Uri(url).AbsolutePath);
                if (string.IsNullOrWhiteSpace(name)) name = $"download-{result.Count + 1}.bin";
                result.Add(new Download(url, name));
            }
            else if (args[i] == "--output")
            {
                if (result.Count == 0) throw new ArgumentException("--output must follow --url.");
                result[^1] = result[^1] with { Output = args[++i] };
            }
            else if (args[i] == "--help")
            {
                Console.WriteLine("Usage: dotnet run -c Release -- --mode callbacks|continuations|async --url URL [--output FILE] [--url URL ...]");
                return new();
            }
            else throw new ArgumentException($"Unknown argument: {args[i]}");
        }
        if (mode is not ("callbacks" or "continuations" or "async")) throw new ArgumentException("Mode must be callbacks, continuations, or async.");
        if (result.Count == 0) throw new ArgumentException("Specify at least one --url.");
        return result;
    }

    static (Socket socket, EndPoint endpoint, byte[] request) Prepare(Download item)
    {
        var uri = new Uri(item.Url);
        if (uri.Scheme != "http") throw new ArgumentException("Only plain HTTP URLs are supported.");
        int port = uri.IsDefaultPort ? 80 : uri.Port;
        var addresses = Dns.GetHostAddresses(uri.Host);
        var address = addresses.FirstOrDefault(a => a.AddressFamily == AddressFamily.InterNetwork) ?? addresses[0];
        var endpoint = new IPEndPoint(address, port);
        var socket = new Socket(address.AddressFamily, SocketType.Stream, ProtocolType.Tcp);
        string path = string.IsNullOrEmpty(uri.PathAndQuery) ? "/" : uri.PathAndQuery;
        string request = $"GET {path} HTTP/1.1\r\nHost: {uri.Host}\r\nConnection: close\r\nAccept: */*\r\n\r\n";
        return (socket, endpoint, Encoding.ASCII.GetBytes(request));
    }

    static void Save(Download item, ResponseReader reader)
    {
        File.WriteAllBytes(item.Output, reader.Body);
        Console.WriteLine($"Saved {reader.Body.Length} bytes to {item.Output}");
    }


    static Task DownloadCallbacks(Download item)
    {
        var tcs = new TaskCompletionSource(TaskCreationOptions.RunContinuationsAsynchronously);
        try
        {
            var (socket, endpoint, request) = Prepare(item);
            var state = new DownloadState { Item = item, Socket = socket, Endpoint = endpoint, Request = request, Reader = new ResponseReader() };
            state.Finished = (_, error) => { socket.Dispose(); if (error is null) tcs.SetResult(); else tcs.SetException(error); };
            socket.BeginConnect(endpoint, ConnectCallback, state);
        }
        catch (Exception ex) { tcs.SetException(ex); }
        return tcs.Task;
    }

    static void ConnectCallback(IAsyncResult ar)
    {
        var s = (DownloadState)ar.AsyncState!;
        try { s.Socket.EndConnect(ar); SendNext(s); }
        catch (Exception ex) { s.Finished!(s, ex); }
    }
    static void SendNext(DownloadState s)
    {
        try
        {
            if (s.Sent == s.Request.Length) { 
                s.Socket.BeginReceive(s.Buffer, 0, s.Buffer.Length, SocketFlags.None, ReceiveCallback, s); 
                return; 
            }
            s.Socket.BeginSend(s.Request, s.Sent, s.Request.Length - s.Sent, SocketFlags.None, SendCallback, s);
        }
        catch (Exception ex) { s.Finished!(s, ex); }
    }
    static void SendCallback(IAsyncResult ar)
    {
        var s = (DownloadState)ar.AsyncState!;
        try { int sent = s.Socket.EndSend(ar); if (sent == 0) throw new IOException("Socket closed while sending."); s.Sent += sent; SendNext(s); }
        catch (Exception ex) { s.Finished!(s, ex); }
    }
    static void ReceiveCallback(IAsyncResult ar)
    {
        var s = (DownloadState)ar.AsyncState!;
        try
        {
            int received = s.Socket.EndReceive(ar);
            if (received == 0)
            {
                s.Reader.Finish();
                Save(s.Item, s.Reader); s.Finished!(s, null); return;
            }
            s.Reader.Add(s.Buffer, received);
            if (s.Reader.Complete) { Save(s.Item, s.Reader); s.Finished!(s, null); }
            else s.Socket.BeginReceive(s.Buffer, 0, s.Buffer.Length, SocketFlags.None, ReceiveCallback, s);
        }
        catch (Exception ex) { s.Finished!(s, ex); }
    }


    static Task ConnectAsync(Socket socket, EndPoint endpoint)
    {
        var tcs = new TaskCompletionSource(TaskCreationOptions.RunContinuationsAsynchronously);
        try { socket.BeginConnect(endpoint, ar => { try { socket.EndConnect(ar); tcs.SetResult(); } catch (Exception e) { tcs.SetException(e); } }, null); }
        catch (Exception e) { tcs.SetException(e); }
        return tcs.Task;
    }
    static Task<int> SendAsync(Socket socket, byte[] data, int offset, int count)
    {
        var tcs = new TaskCompletionSource<int>(TaskCreationOptions.RunContinuationsAsynchronously);
        try { socket.BeginSend(data, offset, count, SocketFlags.None, ar => { try { tcs.SetResult(socket.EndSend(ar)); } catch (Exception e) { tcs.SetException(e); } }, null); }
        catch (Exception e) { tcs.SetException(e); }
        return tcs.Task;
    }
    static Task<int> ReceiveAsync(Socket socket, byte[] data)
    {
        var tcs = new TaskCompletionSource<int>(TaskCreationOptions.RunContinuationsAsynchronously);
        try { socket.BeginReceive(data, 0, data.Length, SocketFlags.None, ar => { try { tcs.SetResult(socket.EndReceive(ar)); } catch (Exception e) { tcs.SetException(e); } }, null); }
        catch (Exception e) { tcs.SetException(e); }
        return tcs.Task;
    }


    static Task DownloadContinuations(Download item)
    {
        (Socket socket, EndPoint endpoint, byte[] request) setup;
        try { setup = Prepare(item); } catch (Exception e) { return Task.FromException(e); }
        var (socket, endpoint, request) = setup;
        var reader = new ResponseReader(); var buffer = new byte[8192];
        Task chain = ConnectAsync(socket, endpoint).ContinueWith(connect =>
        {
            connect.GetAwaiter().GetResult();
            Task<int> SendAt(int offset) => offset == request.Length ? Task.FromResult(0) : SendAsync(socket, request, offset, request.Length - offset).ContinueWith(send =>
            {
                int count = send.GetAwaiter().GetResult();
                if (count == 0) throw new IOException("Socket closed while sending.");
                return SendAt(offset + count);
            }).Unwrap();
            return SendAt(0);
        }).Unwrap().ContinueWith(previous =>
        {
            previous.GetAwaiter().GetResult();
            Task ReadMore() => ReceiveAsync(socket, buffer).ContinueWith(receive =>
            {
                int count = receive.GetAwaiter().GetResult();
                if (count == 0) { reader.Finish(); return Task.CompletedTask; }
                reader.Add(buffer, count);
                return reader.Complete ? Task.CompletedTask : ReadMore();
            }).Unwrap();
            return ReadMore();
        }).Unwrap().ContinueWith(done =>
        {
            try { done.GetAwaiter().GetResult(); Save(item, reader); }
            finally { socket.Dispose(); }
        });
        return chain;
    }


    static async Task DownloadAsync(Download item)
    {
        var (socket, endpoint, request) = Prepare(item);
        try
        {
            await ConnectAsync(socket, endpoint);
            int sent = 0;
            while (sent < request.Length)
            {
                int count = await SendAsync(socket, request, sent, request.Length - sent);
                if (count == 0) throw new IOException("Socket closed while sending.");
                sent += count;
            }
            var reader = new ResponseReader(); var buffer = new byte[8192];
            while (!reader.Complete)
            {
                int count = await ReceiveAsync(socket, buffer);
                if (count == 0) { reader.Finish(); break; }
                reader.Add(buffer, count);
            }
            Save(item, reader);
        }
        finally { socket.Dispose(); }
    }

    static void Main(string[] args)
    {
        try
        {
            var items = ParseDownloads(args, out string mode);
            if (items.Count == 0) return;

            Task[] tasks = mode switch
            {
                "callbacks" => items.Select(DownloadCallbacks).ToArray(),
                "continuations" => items.Select(DownloadContinuations).ToArray(),
                _ => items.Select(DownloadAsync).ToArray()
            };
            Task.WaitAll(tasks);
            Console.WriteLine($"Completed {tasks.Length} download(s) using {mode}.");
        }
        catch (Exception e) { Console.Error.WriteLine(e.GetBaseException().Message); Environment.ExitCode = 1; }
    }
}

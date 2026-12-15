# gRPC – Fragestellungen

## 1. What is gRPC, and how does its communication model differ from the REST interface in the previous exercise?

gRPC is a remote procedure call (RPC) framework. A client calls a named operation on a remote service, for example `ListStations` or `GetLatestMeasurement`, as if it were calling a method. The `.proto` contract defines the service operations and the structure of requests and responses. In this project, the Python client talks directly to the Java gRPC server on port `9090`.

The previous REST interface exposes resources through URLs and HTTP methods, for example `GET /api/v1/stations`. REST commonly exchanges JSON or XML. gRPC uses generated client and server code and Protocol Buffers by default. It also supports streaming as part of the RPC model. The REST interface remains available separately on port `8080`; the gRPC client does not call REST as an intermediary.

## 2. What role does HTTP/2 play in gRPC?

Native gRPC uses HTTP/2 as its transport. HTTP/2 carries the gRPC request and response data in framed messages, supports multiple concurrent calls over one connection, and supports streaming in both directions. gRPC also uses HTTP/2 trailers to return its status code and optional error description when a call ends.

HTTP/2 is the transport, while gRPC defines the RPC behavior, message encoding, and status model. The project uses the `grpc-netty-shaded` transport. Its local server uses an insecure channel by default; production deployments that cross an untrusted network should configure transport security such as TLS.

## 3. What are Protocol Buffers, and what is the purpose of a `.proto` file?

Protocol Buffers (Protobuf) are a language-neutral way to describe structured data and encode it compactly for transmission or storage. A `.proto` file is the schema: it defines message fields, their types and field numbers, enums, and service methods.

This project defines its contract in [`src/main/proto/flood_monitor.proto`](src/main/proto/flood_monitor.proto). It declares the `floodmonitor.v1` package, request and response messages, timestamps, enums, and all six RPC methods. The build invokes the Protocol Buffer compiler so the Java code can use generated message classes and service definitions.

## 4. Which parts of the Java code are generated, and which parts must developers implement?

The Gradle Protobuf plugin runs `protoc` and the gRPC Java generator. Generated Java sources include:

- Protobuf message classes such as `ListStationsRequest`, `Station`, and `Measurement`;
- enum classes such as `WarningLevel` and `StationStatus`;
- `FloodMonitorServiceGrpc`, including the client stubs and the server base class.

Generated sources live under Gradle's `build` output and should not be edited by hand. Developers implement the application behavior: [`FloodMonitorGrpcService.java`](src/main/java/com/example/floodmonitor/grpc/FloodMonitorGrpcService.java) handles RPCs and delegates to `SimulationService`; [`GrpcMapper.java`](src/main/java/com/example/floodmonitor/grpc/GrpcMapper.java) maps domain objects to Protobuf messages; [`GrpcServer.java`](src/main/java/com/example/floodmonitor/grpc/GrpcServer.java) starts the transport server. The Python modules `flood_monitor_pb2.py` and `flood_monitor_pb2_grpc.py` are generated locally from the same `.proto` file with `grpc_tools.protoc`.

## 5. How do unary, server-streaming, client-streaming, and bidirectional-streaming RPCs differ?

- **Unary:** one request produces one response. This is like a normal request/response call. `ListStations`, `GetStation`, `GetLatestMeasurement`, `ListMeasurements`, and `ListAlerts` are unary RPCs in this project.
- **Server-streaming:** one request produces a sequence of responses from the server. `SubscribeMeasurements` uses this form to send newly generated measurements to a client.
- **Client-streaming:** a sequence of client messages produces one response. This project does not define a client-streaming RPC.
- **Bidirectional-streaming:** both sides can send sequences of messages independently during the same call. This project does not define a bidirectional-streaming RPC.

## 6. Why must Protocol Buffer field numbers remain stable?

The field number is the identifier written on the Protobuf wire; the field name is not used as that identifier. Keeping numbers stable lets newer and older program versions interpret compatible messages. Changing the number of an existing field makes it look like a different field and can cause data to be ignored or misinterpreted.

Do not reuse a number after removing a field. Mark removed numbers and names as `reserved` in the `.proto` file. Add new fields with new numbers. For example, `Measurement.station_id` currently has field number `1`; that number must not be reassigned to a different meaning.

## 7. How do an omitted scalar field and a field containing its default value differ? How can field presence be represented?

For a regular proto3 scalar field, the API normally returns a default when the field is absent: `false` for a boolean, `0` for a number, and an empty string for a string. Without explicit presence, a receiver cannot tell whether the sender omitted the field or explicitly sent that default.

Use the `optional` label when that distinction matters. The generated API then provides a presence check such as `hasIsActive()`. This project declares `optional bool is_active`, so an omitted filter means “do not filter by activity,” while `is_active = false` means “return inactive stations.” Singular message fields, such as `google.protobuf.Timestamp from`, already track presence and have `hasFrom()` without needing `optional`.

## 8. How do gRPC status codes differ from HTTP status codes?

HTTP status codes describe the result of the HTTP transport request. gRPC has its own status codes, such as `OK`, `INVALID_ARGUMENT`, `NOT_FOUND`, `CANCELLED`, `DEADLINE_EXCEEDED`, and `INTERNAL`. A gRPC call's final status is carried in HTTP/2 trailers; it is not an HTTP response body containing a success message or an HTTP status code such as `404`.

The service maps missing stations to `NOT_FOUND`, invalid input to `INVALID_ARGUMENT`, and unexpected failures to `INTERNAL`. HTTP/2 is still used underneath, but clients should interpret the gRPC status for the RPC result.

## 9. What are deadlines and cancellation, and why are they important for long-running streams?

A **deadline** is the latest time by which a call should finish. It prevents a client from waiting forever when a server or network is slow. **Cancellation** tells the server that the client no longer wants the result. The server should stop work, release resources, and avoid sending more responses after cancellation.

Unary calls in the Python client have a finite timeout of 10 seconds by default; `--timeout` changes it. The subscription has an explicit cancellation mechanism: press `Ctrl+C` to stop it. The server registers a context listener and removes the subscriber when the call is cancelled or its deadline expires. A stream may remain open without messages while its station is inactive or in maintenance; that is different from the connection failing.

## 10. What are the responsibilities of a channel, a stub, and a server interceptor?

- A **channel** manages communication to a server target, including the underlying connection and transport. Applications generally reuse channels instead of opening one for every call. The Python CLI opens its channels once for the command and closes them on exit.
- A **stub** is generated client-side code exposing the service methods with typed Protobuf requests and responses. The project uses a blocking stub for unary calls and a gRPC AsyncIO stub for the live stream.
- A **server interceptor** wraps calls to apply shared behavior, such as authentication, logging, metrics, or centralized exception handling. This project does **not** currently implement a gRPC interceptor. Its RPC implementation uses a shared helper for unary calls and maps known application exceptions to gRPC statuses; streaming errors are validated and mapped in the streaming method.

## 11. Why is a native gRPC service not consumed from browser JavaScript in exactly the same way as a REST endpoint?

Browser JavaScript can make ordinary HTTP requests to REST endpoints, commonly exchanging JSON. Native gRPC depends on the gRPC framing and HTTP/2 features that browsers do not expose through the ordinary browser request APIs in the same way as a native gRPC library. A browser therefore cannot simply import the generated native gRPC client and call this service directly.

To call gRPC from a browser, a system typically adds **gRPC-Web** support and a compatible proxy or gateway. This project has no gRPC-Web adapter; its browser dashboard continues to use REST on port `8080`, while the Python gRPC client calls port `9090`.

Opening `http://localhost:9090` in a browser is not a valid gRPC test. It sends a browser web request, not a gRPC call. If no server is listening, the browser reports `ERR_CONNECTION_REFUSED`; if the gRPC server is listening, it still will not display a normal web page. Use the Python CLI to test the RPCs.

## 12. What must change when a new RPC is added to this project?

1. Add the RPC and its request/response messages to `src/main/proto/flood_monitor.proto`. Give each new field a unique, stable field number.
2. Rebuild with Gradle so Java generated sources are refreshed: `./gradlew clean build` (Windows PowerShell: `./gradlew.bat clean build`).
3. Implement the RPC in `FloodMonitorGrpcService` and delegate business rules and storage access to the service/repository layer.
4. Update mappers if the new message contains domain data that needs conversion.
5. Add or update the Python CLI to construct the request, call the generated stub, and display the result. Regenerate Python modules from the `.proto` file.
6. Add automated tests through generated stubs, document the new behavior, and check relevant gRPC error codes and cancellation behavior for streaming methods.

Do not edit generated Java or Python source by hand: regenerate it from the `.proto` contract.

## 13. Is gRPC always faster or more suitable than REST? Explain which workload and measurement conditions matter.

No. Protobuf messages can be smaller and cheaper to encode than JSON for some payloads, and HTTP/2 multiplexing and streaming can suit services with many calls or continuous updates. Those advantages do not mean every gRPC deployment is faster. Small requests may be dominated by network latency, connection setup, server work, or serialization overhead. REST can be simpler for public APIs, browser clients, caching, debugging, and integrations where JSON support matters most.

A fair comparison should use the same hardware, network, payload data, security settings, server logic, and concurrency. Measure both latency and throughput, include connection reuse and warm-up, test realistic message sizes and call patterns, and repeat the measurements. The right choice depends on the workload and client environment, not only on the protocol.

## Project quick check

Start the application from the project root and leave the terminal open:

```powershell
.\gradlew.bat bootRun
```

The REST dashboard is at `http://localhost:8080/`. The gRPC endpoint listens on port `9090` by default; change it with the `grpc.server.port` property or the `GRPC_SERVER_PORT` environment variable. In a second PowerShell window, from the project root, install the Python dependencies and generate the Python modules:

```powershell
py -m pip install -r client/requirements.txt
py -m grpc_tools.protoc -I src/main/proto --python_out=client --grpc_python_out=client src/main/proto/flood_monitor.proto
py client/floodmonitor_cli.py stations
py client/floodmonitor_cli.py latest 1
py client/floodmonitor_cli.py subscribe 1
```

Press `Ctrl+C` to cancel the stream. If the selected station is in `MAINTENANCE`, it produces no new measurements, so the accepted subscription can remain open without output. The simulator decreases each station's battery by 0.1–0.5 percentage points per simulation interval. Below 10%, the station changes to `MAINTENANCE`; the simulator then stops producing measurements for it and sets its warning level to `UNKNOWN` on a later tick. The simulator does not recharge batteries or automatically resume those stations. Restarting the application creates new in-memory stations with full batteries.

Run the automated tests with:

```powershell
.\gradlew.bat test
```

The REST Spring test context uses a random gRPC port (`grpc.server.port=0`) so tests can run while the development server occupies port `9090`. The gRPC integration tests use an in-process server and generated stubs.

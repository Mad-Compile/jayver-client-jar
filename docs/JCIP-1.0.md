# JCIP/1.0 — Jayver Client IPC Protocol

**Status:** Stable
**Transport:** WebSocket over localhost
**Endpoint:** `ws://127.0.0.1:<port>/ipc`
**Authentication:** `Authorization: Bearer <token>` request header on the WebSocket upgrade
**Encoding:** UTF-8 JSON, one message per WebSocket text frame

JCIP (Jayver Client IPC Protocol) is the private control channel between the Jayver
launcher (the *host*) and the Jayver client mod running inside Minecraft (the *peer*).
It is carried entirely on loopback; neither side ever binds or contacts a non-local
interface.

---

## 1. Connection lifecycle

1. The Jayver launcher generates a **one-time bearer token** and starts Minecraft with:

   ```
   -Dfabric.addMods=<path-to-jayver-client.jar>
   -Djayver.ipc.port=<localhost_port>
   -Djayver.ipc.token=<one_time_bearer_token>
   -Djayver.instance.id=<uuid>
   -Djayver.launcher.version=<semver>
   ```

2. The client mod reads the system properties. If `jayver.ipc.port` or
   `jayver.ipc.token` is absent the client runs in **standalone mode**: one info line
   (`Standalone mode — Jayver IPC disabled`) is logged and no socket is ever opened.

3. The client opens `ws://127.0.0.1:<port>/ipc` with the bearer header and, as soon as
   the socket is open, sends a single `client/hello` frame.

4. Both sides may then exchange messages at any time. Every frame is a complete JSON
   object carrying a `type` field.

5. If the socket drops, the client retries silently with exponential backoff
   (`2s -> 5s -> 15s -> 30s`, capped at 30s). The backoff resets after a successful
   connection. Reconnects never block the render thread and never surface in-game
   error popups.

6. On JVM shutdown the client closes the socket and stops its daemon thread.

---

## 2. Envelope

Every message is a JSON object:

| Field    | Type   | Required | Notes                                   |
|----------|--------|----------|-----------------------------------------|
| `type`   | string | yes      | Message discriminator, `domain/action`  |
| …        | varies |          | Type-specific fields                    |

Unknown `type` values MUST be ignored by the receiver (forward compatibility).

---

## 3. Client → Jayver messages

### 3.1 `client/hello`

Sent exactly once, immediately after the socket opens. Declares the protocol
revision, the instance identity and the current module states.

```json
{
  "type": "client/hello",
  "protocol": "jcip/1.0",
  "instanceId": "5f2c8f9e-2a44-4f4e-9a1b-7f6d2c1e0b3a",
  "mcVersion": "1.21.11",
  "clientVersion": "0.1.0",
  "modules": [
    { "id": "fps", "enabled": true },
    { "id": "fullbright", "enabled": false }
  ]
}
```

| Field           | Type   | Notes                                             |
|-----------------|--------|---------------------------------------------------|
| `protocol`      | string | Always `jcip/1.0` for this revision               |
| `instanceId`    | string | UUID echoed from `-Djayver.instance.id`           |
| `mcVersion`     | string | Minecraft version the client is running in        |
| `clientVersion` | string | Semver of the Jayver client jar                   |
| `modules`       | array  | Snapshot of every registered module               |
| `modules[].id`  | string | Stable module identifier                          |
| `modules[].enabled` | bool | Current enabled state                            |

If the host replies with an unsupported `protocol` value the peer treats the session
as incompatible and closes the socket.

### 3.2 `telemetry/frame`

Emitted at most once per second while the client is running. All timing values are
computed from the client's lock-free frame ring buffer.

```json
{
  "type": "telemetry/frame",
  "fps": 240,
  "fps1PctLow": 182,
  "frameTimeMs": 4.16,
  "heapUsedMb": 1420,
  "heapMaxMb": 4096,
  "serverAddress": "play.example.net",
  "dimension": "minecraft:overworld"
}
```

| Field            | Type    | Notes                                          |
|------------------|---------|------------------------------------------------|
| `fps`            | number  | Frames per second over the recent lookback     |
| `fps1PctLow`     | number  | 1% low FPS (slowest 1% of frame times inverted)|
| `frameTimeMs`    | number  | Average frame time, milliseconds               |
| `heapUsedMb`     | number  | JVM heap in use, megabytes                     |
| `heapMaxMb`      | number  | JVM heap maximum, megabytes                    |
| `serverAddress`  | string  | Omitted (`null`) when in singleplayer          |
| `dimension`      | string  | e.g. `minecraft:overworld`                    |

---

## 4. Jayver → Client messages

### 4.1 `module/set`

Sets the enabled state of a module and optionally replaces its settings map.

```json
{
  "type": "module/set",
  "moduleId": "fullbright",
  "enabled": true,
  "settings": {}
}
```

`settings` is an object of arbitrary key/value pairs; when present the host replaces
the module's stored settings wholesale. When absent the current settings are kept.
Modules locked by `FairPlayManager` on the current server ignore `enabled: true`.

### 4.2 `hud/openEditor`

Opens the drag-and-drop HUD editor overlay.

```json
{ "type": "hud/openEditor" }
```

---

## 5. Error handling

| Condition                        | Behaviour                                       |
|----------------------------------|-------------------------------------------------|
| Missing port/token properties    | Standalone mode, one info log, no socket        |
| Malformed JSON received          | Frame dropped, connection kept alive            |
| Missing `type` field             | Frame dropped                                    |
| Socket closes mid-game           | Silent reconnect with capped backoff            |
| Token rejected (401 on upgrade)  | Treated as a normal disconnect, backoff applies |
| Send while disconnected          | Frame dropped, no queueing, no exceptions       |

No JCIP failure is ever allowed to interrupt gameplay, freeze the render thread or
produce an in-game error popup.

---

## 6. Versioning

The protocol string is `jcip/1.0`. Minor, backwards-compatible additions do not
bump the version. Breaking changes bump the minor version (`jcip/1.1`, `jcip/2.0`)
and MUST be negotiated through `client/hello`.

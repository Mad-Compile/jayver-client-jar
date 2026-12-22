package dev.jayver.client.core.ipc;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.JsonSyntaxException;

/**
 * Encoder / decoder for the {@code JCIP/1.0} JSON envelope described in
 * {@code docs/JCIP-1.0.md}. Gson is the only dependency and it already ships
 * with Minecraft's classpath.
 */
public final class JcipCodec {

    public static final String PROTOCOL = "jcip/1.0";

    public static final String TYPE_CLIENT_HELLO = "client/hello";
    public static final String TYPE_TELEMETRY_FRAME = "telemetry/frame";
    public static final String TYPE_MODULE_SET = "module/set";
    public static final String TYPE_HUD_OPEN_EDITOR = "hud/openEditor";

    private static final Gson GSON = new GsonBuilder().disableHtmlEscaping().serializeNulls().create();

    private JcipCodec() {
    }

    /** One entry of the {@code client/hello} module snapshot. */
    public record ModuleState(String id, boolean enabled) {
    }

    /** Outbound telemetry sample for {@code telemetry/frame}. */
    public record FrameSample(
            double fps,
            double fps1PctLow,
            double frameTimeMs,
            long heapUsedMb,
            long heapMaxMb,
            String serverAddress,
            String dimension) {
    }

    // ---------------------------------------------------------------------
    // Encoding (client → Jayver)
    // ---------------------------------------------------------------------

    public static String hello(String instanceId, String mcVersion, String clientVersion,
                               Iterable<ModuleState> modules) {
        JsonObject message = new JsonObject();
        message.addProperty("type", TYPE_CLIENT_HELLO);
        message.addProperty("protocol", PROTOCOL);
        message.addProperty("instanceId", instanceId == null ? "" : instanceId);
        message.addProperty("mcVersion", mcVersion == null ? "" : mcVersion);
        message.addProperty("clientVersion", clientVersion == null ? "" : clientVersion);
        JsonArray moduleArray = new JsonArray();
        if (modules != null) {
            for (ModuleState state : modules) {
                JsonObject entry = new JsonObject();
                entry.addProperty("id", state.id());
                entry.addProperty("enabled", state.enabled());
                moduleArray.add(entry);
            }
        }
        message.add("modules", moduleArray);
        return GSON.toJson(message);
    }

    public static String frame(FrameSample sample) {
        JsonObject message = new JsonObject();
        message.addProperty("type", TYPE_TELEMETRY_FRAME);
        message.addProperty("fps", sample.fps());
        message.addProperty("fps1PctLow", sample.fps1PctLow());
        message.addProperty("frameTimeMs", sample.frameTimeMs());
        message.addProperty("heapUsedMb", sample.heapUsedMb());
        message.addProperty("heapMaxMb", sample.heapMaxMb());
        if (sample.serverAddress() != null) {
            message.addProperty("serverAddress", sample.serverAddress());
        } else {
            message.add("serverAddress", com.google.gson.JsonNull.INSTANCE);
        }
        message.addProperty("dimension", sample.dimension() == null ? "" : sample.dimension());
        return GSON.toJson(message);
    }

    // ---------------------------------------------------------------------
    // Decoding (Jayver → client)
    // ---------------------------------------------------------------------

    /**
     * Parses one inbound frame and validates the envelope.
     *
     * @throws JcipException on malformed JSON or a missing {@code type}
     */
    public static JsonObject parse(String json) throws JcipException {
        if (json == null || json.isBlank()) {
            throw new JcipException("empty frame");
        }
        JsonElement element;
        try {
            element = JsonParser.parseString(json);
        } catch (JsonSyntaxException ex) {
            throw new JcipException("malformed JSON", ex);
        }
        if (element == null || !element.isJsonObject()) {
            throw new JcipException("frame is not a JSON object");
        }
        JsonObject object = element.getAsJsonObject();
        JsonElement type = object.get("type");
        if (type == null || !type.isJsonPrimitive() || !type.getAsJsonPrimitive().isString()) {
            throw new JcipException("missing string 'type'");
        }
        return object;
    }

    public static String requireString(JsonObject message, String key) throws JcipException {
        JsonElement element = message.get(key);
        if (element == null || !element.isJsonPrimitive() || !element.getAsJsonPrimitive().isString()) {
            throw new JcipException("missing string field '" + key + "'");
        }
        return element.getAsString();
    }

    public static String optionalString(JsonObject message, String key, String fallback) {
        JsonElement element = message.get(key);
        if (element == null || element.isJsonNull()) {
            return fallback;
        }
        try {
            return element.getAsString();
        } catch (RuntimeException ex) {
            return fallback;
        }
    }

    public static boolean optionalBoolean(JsonObject message, String key, boolean fallback) {
        JsonElement element = message.get(key);
        if (element == null || element.isJsonNull() || !element.isJsonPrimitive()) {
            return fallback;
        }
        try {
            return element.getAsBoolean();
        } catch (RuntimeException ex) {
            return fallback;
        }
    }

    /** Validates that a {@code client/hello} reply carries our protocol revision. */
    public static boolean isSupportedProtocol(JsonObject message) {
        return PROTOCOL.equals(optionalString(message, "protocol", ""));
    }

    /** Serializes any JSON element (used for tests and debug logging). */
    public static String toJson(JsonElement element) {
        return GSON.toJson(element);
    }
}

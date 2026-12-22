package dev.jayver.client.core.ipc;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class JcipCodecTest {

    @Test
    void encodesHelloWithProtocolAndModuleSnapshot() throws Exception {
        String json = JcipCodec.hello(
                "5f2c8f9e-2a44-4f4e-9a1b-7f6d2c1e0b3a",
                "1.21.11",
                "0.1.0",
                List.of(new JcipCodec.ModuleState("fps", true),
                        new JcipCodec.ModuleState("fullbright", false)));

        JsonObject message = JcipCodec.parse(json);
        assertEquals("client/hello", message.get("type").getAsString());
        assertEquals("jcip/1.0", message.get("protocol").getAsString());
        assertEquals("5f2c8f9e-2a44-4f4e-9a1b-7f6d2c1e0b3a", message.get("instanceId").getAsString());
        assertEquals("1.21.11", message.get("mcVersion").getAsString());
        assertEquals("0.1.0", message.get("clientVersion").getAsString());
        assertTrue(JcipCodec.isSupportedProtocol(message));

        JsonArray modules = message.getAsJsonArray("modules");
        assertEquals(2, modules.size());
        assertEquals("fps", modules.get(0).getAsJsonObject().get("id").getAsString());
        assertTrue(modules.get(0).getAsJsonObject().get("enabled").getAsBoolean());
        assertFalse(modules.get(1).getAsJsonObject().get("enabled").getAsBoolean());
    }

    @Test
    void encodesFrameTelemetrySample() throws Exception {
        String json = JcipCodec.frame(new JcipCodec.FrameSample(
                240, 182, 4.16, 1420, 4096, "play.example.net", "minecraft:overworld"));

        JsonObject message = JcipCodec.parse(json);
        assertEquals("telemetry/frame", message.get("type").getAsString());
        assertEquals(240, message.get("fps").getAsDouble(), 1e-9);
        assertEquals(182, message.get("fps1PctLow").getAsDouble(), 1e-9);
        assertEquals(4.16, message.get("frameTimeMs").getAsDouble(), 1e-9);
        assertEquals(1420, message.get("heapUsedMb").getAsLong());
        assertEquals(4096, message.get("heapMaxMb").getAsLong());
        assertEquals("play.example.net", message.get("serverAddress").getAsString());
        assertEquals("minecraft:overworld", message.get("dimension").getAsString());
    }

    @Test
    void singleplayerFrameOmitsServerAddressAsNull() throws Exception {
        String json = JcipCodec.frame(new JcipCodec.FrameSample(
                60, 55, 16.6, 512, 4096, null, "minecraft:the_nether"));

        JsonObject message = JcipCodec.parse(json);
        assertTrue(message.has("serverAddress"));
        assertTrue(message.get("serverAddress").isJsonNull());
        assertEquals("minecraft:the_nether", message.get("dimension").getAsString());
    }

    @Test
    void decodesModuleSetMessage() throws Exception {
        JsonObject message = JcipCodec.parse(
                "{\"type\":\"module/set\",\"moduleId\":\"fullbright\",\"enabled\":true,"
                        + "\"settings\":{\"gamma\":10.0,\"smooth\":false}}");

        assertEquals("module/set", message.get("type").getAsString());
        assertEquals("fullbright", JcipCodec.requireString(message, "moduleId"));
        assertTrue(JcipCodec.optionalBoolean(message, "enabled", false));
        assertTrue(message.getAsJsonObject("settings").has("gamma"));
        assertEquals(10.0, message.getAsJsonObject("settings").get("gamma").getAsDouble(), 1e-9);
    }

    @Test
    void moduleSetWithoutSettingsKeepsExistingOnes() throws Exception {
        JsonObject message = JcipCodec.parse(
                "{\"type\":\"module/set\",\"moduleId\":\"zoom\",\"enabled\":false}");

        assertFalse(message.has("settings"));
        assertFalse(JcipCodec.optionalBoolean(message, "enabled", true));
        assertEquals("zoom", JcipCodec.requireString(message, "moduleId"));
    }

    @Test
    void decodesHudOpenEditorMessage() throws Exception {
        JsonObject message = JcipCodec.parse("{\"type\":\"hud/openEditor\"}");
        assertEquals("hud/openEditor", message.get("type").getAsString());
    }

    @Test
    void rejectsMalformedJson() {
        assertThrows(JcipException.class, () -> JcipCodec.parse("not json at all {{{"));
        assertThrows(JcipException.class, () -> JcipCodec.parse(""));
        assertThrows(JcipException.class, () -> JcipCodec.parse(null));
    }

    @Test
    void rejectsNonObjectFrames() {
        assertThrows(JcipException.class, () -> JcipCodec.parse("[1,2,3]"));
        assertThrows(JcipException.class, () -> JcipCodec.parse("\"hello\""));
    }

    @Test
    void rejectsMissingType() {
        assertThrows(JcipException.class, () -> JcipCodec.parse("{\"moduleId\":\"x\"}"));
    }

    @Test
    void rejectsNonStringType() {
        assertThrows(JcipException.class, () -> JcipCodec.parse("{\"type\":42}"));
        assertThrows(JcipException.class, () -> JcipCodec.parse("{\"type\":true}"));
        assertThrows(JcipException.class, () -> JcipCodec.parse("{\"type\":null}"));
        assertThrows(JcipException.class, () -> JcipCodec.parse("{\"type\":{}}"));
        assertThrows(JcipException.class, () -> JcipCodec.parse("{\"type\":[]}"));
    }

    @Test
    void unsupportedProtocolIsDetected() throws Exception {
        JsonObject foreign = JcipCodec.parse(
                "{\"type\":\"client/hello\",\"protocol\":\"jcip/2.0\"}");
        assertFalse(JcipCodec.isSupportedProtocol(foreign));

        JsonObject ours = JcipCodec.parse(
                "{\"type\":\"client/hello\",\"protocol\":\"jcip/1.0\"}");
        assertTrue(JcipCodec.isSupportedProtocol(ours));
    }

    @Test
    void requireStringFailsOnWrongType() throws Exception {
        JsonObject message = JcipCodec.parse("{\"type\":\"module/set\",\"moduleId\":42}");
        assertThrows(JcipException.class, () -> JcipCodec.requireString(message, "moduleId"));
    }
}

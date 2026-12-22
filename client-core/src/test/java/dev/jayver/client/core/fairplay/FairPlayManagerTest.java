package dev.jayver.client.core.fairplay;

import dev.jayver.client.core.modules.ClientModule;
import dev.jayver.client.core.modules.ModuleRegistry;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FairPlayManagerTest {

    private ModuleRegistry registry;
    private ClientModule freelook;
    private ClientModule fullbright;
    private FairPlayManager fairPlay;

    private static final class StubModule extends ClientModule {
        StubModule(String id) {
            super(id, id, "");
        }
    }

    @BeforeEach
    void setUp() {
        registry = new ModuleRegistry();
        freelook = new StubModule("freelook");
        fullbright = new StubModule("fullbright");
        freelook.setEnabled(true);
        fullbright.setEnabled(true);
        registry.register(freelook);
        registry.register(fullbright);

        fairPlay = new FairPlayManager(registry);
        fairPlay.addRule(new ServerRule("hypixel.net", Set.of("freelook"), "Competitive server policy"));
    }

    @Test
    void restrictsMatchingModulesOnJoin() {
        assertTrue(fairPlay.onJoin("mc.hypixel.net"));

        assertFalse(freelook.isEnabled(), "restricted module must be forced off");
        assertTrue(fairPlay.isLocked("freelook"));
        assertTrue(fairPlay.isOnRestrictedServer());
        assertNotNull(fairPlay.notice());
        assertEquals("Competitive server policy", fairPlay.notice());
    }

    @Test
    void leavesUnlistedServersAlone() {
        assertFalse(fairPlay.onJoin("play.example.net"));

        assertTrue(freelook.isEnabled());
        assertFalse(fairPlay.isLocked("freelook"));
        assertFalse(fairPlay.isOnRestrictedServer());
        assertNull(fairPlay.notice());
    }

    @Test
    void onlyTouchesModulesNamedByTheRule() {
        fairPlay.onJoin("mc.hypixel.net");

        assertTrue(fullbright.isEnabled(), "modules outside the rule stay enabled");
        assertFalse(fairPlay.isLocked("fullbright"));
    }

    @Test
    void restoresUserStateOnDisconnect() {
        fairPlay.onJoin("mc.hypixel.net");
        assertFalse(freelook.isEnabled());

        fairPlay.onDisconnect();

        assertTrue(freelook.isEnabled(), "user's original state must be restored");
        assertFalse(fairPlay.isLocked("freelook"));
        assertFalse(fairPlay.isOnRestrictedServer());
        assertNull(fairPlay.notice());
        assertTrue(fairPlay.lockedModules().isEmpty());
    }

    @Test
    void keepsDisabledModulesDisabledThroughTheRoundTrip() {
        freelook.setEnabled(false); // user had it off before joining

        fairPlay.onJoin("mc.hypixel.net");
        fairPlay.onDisconnect();

        assertFalse(freelook.isEnabled(), "restoring must not enable what was off");
    }

    @Test
    void hostMatchingIsSubdomainSafe() {
        assertTrue(fairPlay.onJoin("status.hypixel.net"));
        fairPlay.onDisconnect();

        assertFalse(fairPlay.onJoin("hypixel.net.evil.example"), "suffix spoofing must not match");
        assertFalse(fairPlay.onJoin("not-hypixel.net"));
    }

    @Test
    void addressPortIsStrippedBeforeMatching() {
        assertTrue(fairPlay.onJoin("mc.hypixel.net:25565"));
        assertEquals("mc.hypixel.net", fairPlay.activeAddress());
    }

    @Test
    void rejoiningFromOneRestrictedServerToAnotherStaysConsistent() {
        fairPlay.onJoin("mc.hypixel.net");
        assertFalse(freelook.isEnabled());

        fairPlay.onJoin("play.example.net"); // server transfer to an unrestricted host

        assertTrue(freelook.isEnabled(), "leaving the restricted server restores the module");
        assertFalse(fairPlay.isLocked("freelook"));
    }

    @Test
    void unknownModulesInRulesAreIgnoredGracefully() {
        fairPlay.addRule(new ServerRule("example.org", Set.of("no-such-module"), "test"));

        assertFalse(fairPlay.onJoin("play.example.org"));
        assertTrue(fairPlay.lockedModules().isEmpty());
    }
}

package dev.jayver.client.fabric26.nametags;

import dev.jayver.client.fabric26.modules.JayverNametagsModule;
import dev.jayver.client.fabric26.perf.JayverPulse;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Player;

import java.util.Collection;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Tracks confirmed Jayver Client users and builds cached decorated nametags.
 *
 * <p>The local player is always treated as a Jayver user. Remote lookups use a
 * lightweight cache stub ready to connect to {@code api.jayverclient.xyz}
 * {@code /v1/loadouts/batch}.</p>
 */
public final class JayverUserCache {

    public static final String LOADOUT_BATCH_ENDPOINT = "https://api.jayverclient.xyz/v1/loadouts/batch";

    public static final Identifier BADGE_FONT = Identifier.fromNamespaceAndPath("jayver", "badge");
    public static final FontDescription BADGE_DESC = new FontDescription.Resource(BADGE_FONT);
    public static final Style BADGE_STYLE = Style.EMPTY
            .withFont(BADGE_DESC)
            .withColor(0xFFFFFFFF)
            .withBold(false)
            .withItalic(false)
            .withUnderlined(false)
            .withStrikethrough(false)
            .withObfuscated(false);
    public static final Style BADGE_SPACE_STYLE = Style.EMPTY
            .withBold(false)
            .withItalic(false)
            .withUnderlined(false)
            .withStrikethrough(false)
            .withObfuscated(false);

    private static final Component BADGE_GLYPH = Component.literal("\uE001").setStyle(BADGE_STYLE);
    private static final Component BADGE_SPACE = Component.literal(" ").setStyle(BADGE_SPACE_STYLE);
    private static final Component BADGE_PREFIX = Component.empty().append(BADGE_GLYPH).append(BADGE_SPACE);

    private static final ConcurrentHashMap<UUID, Boolean> REMOTE_USERS = new ConcurrentHashMap<>();
    private static final ConcurrentHashMap<UUID, TabCacheEntry> TAB_CACHE = new ConcurrentHashMap<>();
    private static final Set<UUID> PENDING_BATCH = ConcurrentHashMap.newKeySet();

    private record TabCacheEntry(Component base, Component decorated) {}

    private JayverUserCache() {
    }

    /** Returns {@code true} for the local player or any UUID confirmed as using Jayver Client. */
    public static boolean isJayverUser(UUID uuid) {
        if (uuid == null) {
            return false;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc != null && mc.player != null && uuid.equals(mc.player.getUUID())) {
            return true;
        }
        if (mc != null && mc.getUser() != null && uuid.equals(mc.getUser().getProfileId())) {
            return true;
        }
        Boolean cached = REMOTE_USERS.get(uuid);
        return cached != null && cached;
    }

    /** Explicitly records a remote player's Jayver status (used by future batch responses). */
    public static void put(UUID uuid, boolean isJayver) {
        if (uuid != null) {
            REMOTE_USERS.put(uuid, isJayver);
            TAB_CACHE.remove(uuid);
            PENDING_BATCH.remove(uuid);
        }
    }

    /** Queues unknown UUIDs for a future {@code /v1/loadouts/batch} query against {@link #LOADOUT_BATCH_ENDPOINT}. */
    public static void requestBatch(Collection<UUID> uuids) {
        if (uuids == null || uuids.isEmpty()) {
            return;
        }
        for (UUID id : uuids) {
            if (id != null && !REMOTE_USERS.containsKey(id)) {
                PENDING_BATCH.add(id);
            }
        }
    }

    public static void clearTabCache() {
        TAB_CACHE.clear();
    }

    public static void clear() {
        REMOTE_USERS.clear();
        TAB_CACHE.clear();
        PENDING_BATCH.clear();
    }

    public static Component badgePrefix() {
        return BADGE_PREFIX;
    }

    /** Color-coded latency palette: green <75, lime <150, yellow <300, orange <600, red >=600. */
    public static int latencyColor(int ms) {
        if (ms < 75) {
            return 0xFF22C55E;
        }
        if (ms < 150) {
            return 0xFF84CC16;
        }
        if (ms < 300) {
            return 0xFFEAB308;
        }
        if (ms < 600) {
            return 0xFFF97316;
        }
        return 0xFFEF4444;
    }

    /**
     * Decorates a player's world-space or inventory nametag using a short-TTL cache
     * inside {@link JayverPulse} to avoid rebuilding component trees every frame.
     */
    public static Component decoratePlayerNametag(Minecraft mc, Player player, Component baseName,
                                                  JayverNametagsModule mod) {
        if (mc == null || player == null || baseName == null || mod == null || !mod.isEnabled()) {
            return baseName;
        }
        boolean isSelf = (player == mc.player);
        boolean showBadge = mod.showBadgeHead() && isJayverUser(player.getUUID());
        boolean showPing = mod.showPing() && (isSelf ? mod.ownPing() : mod.otherPing());
        if (!showBadge && !showPing) {
            return baseName;
        }
        int latency = -1;
        if (showPing) {
            ClientPacketListener conn = mc.getConnection();
            if (conn != null) {
                PlayerInfo info = conn.getPlayerInfo(player.getUUID());
                if (info != null) {
                    latency = Math.max(0, info.getLatency());
                }
            }
        }
        int flags = (showBadge ? 1 : 0) | (latency >= 0 ? 2 : 0);
        if (flags == 0) {
            return baseName;
        }
        long nowMs = System.currentTimeMillis();
        Component cached = JayverPulse.getCachedNametag(player.getId(), latency, flags, baseName, nowMs);
        if (cached != null) {
            return cached;
        }
        MutableComponent out = Component.empty();
        if (showBadge) {
            out.append(BADGE_PREFIX);
        }
        out.append(baseName);
        if (latency >= 0) {
            out.append(Component.literal(" [" + latency + "ms]")
                    .setStyle(BADGE_SPACE_STYLE.withColor(latencyColor(latency))));
        }
        JayverPulse.putCachedNametag(player.getId(), latency, flags, baseName, out, nowMs);
        return out;
    }

    /** Prepends the Jayver badge glyph to a tab list display name using a cached component per player UUID. */
    public static Component decorateTabName(PlayerInfo info, Component baseName, JayverNametagsModule mod) {
        if (info == null || baseName == null || mod == null || !mod.isEnabled() || !mod.showBadgeTab()) {
            return baseName;
        }
        UUID uuid = info.getProfile().id();
        if (!isJayverUser(uuid)) {
            return baseName;
        }
        TabCacheEntry entry = TAB_CACHE.get(uuid);
        if (entry != null && (entry.base == baseName || entry.base.equals(baseName))) {
            return entry.decorated;
        }
        Component decorated = Component.empty().append(BADGE_PREFIX).append(baseName);
        TAB_CACHE.put(uuid, new TabCacheEntry(baseName, decorated));
        return decorated;
    }
}

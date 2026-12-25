package dev.jayver.client.fabric26.modules;

import dev.jayver.client.core.config.JayverConfig;
import dev.jayver.client.core.modules.ClientModule;
import dev.jayver.client.core.modules.ModuleCategory;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ServerData;

import java.util.List;

/**
 * Per-server + per-dimension world waypoints with distance labels, color presets,
 * optional automatic Death Waypoint, and FairPlay server-rule compliance.
 */
public final class WaypointsModule extends ClientModule {

    private static final int MAX_WAYPOINTS = 64;
    private boolean wasDead;

    public WaypointsModule() {
        super("waypoints", "Waypoints",
                "Per-server and per-dimension world waypoints with distance beacons and auto death marker.",
                ModuleCategory.QOL);
        settings().defineBoolean("autoDeathWaypoint", true);
        settings().defineBoolean("showDistance", true);
        settings().defineInt("maxDistance", 500, 32, 2000);
        settings().defineColor("defaultColor", 0xFF34D399);
    }

    public boolean autoDeathWaypoint() {
        return settings().getBoolean("autoDeathWaypoint");
    }

    public boolean showDistance() {
        return settings().getBoolean("showDistance");
    }

    public int maxDistance() {
        return settings().getInt("maxDistance");
    }

    public int defaultColor() {
        return settings().getColor("defaultColor");
    }

    public static String currentServerKey(Minecraft client) {
        if (client == null) {
            return "singleplayer";
        }
        ServerData data = client.getCurrentServer();
        if (data != null && data.ip != null && !data.ip.isBlank()) {
            return data.ip.toLowerCase();
        }
        return "singleplayer";
    }

    public static String currentDimensionKey(Minecraft client) {
        if (client == null || client.level == null) {
            return "minecraft:overworld";
        }
        return client.level.dimension().identifier().toString();
    }

    public void addHere(Minecraft client, JayverConfig config, String name, int color) {
        addHere(client, config, name, color, false);
    }

    public void addHere(Minecraft client, JayverConfig config, String name, int color, boolean death) {
        if (client == null || client.player == null || config == null) {
            return;
        }
        String server = currentServerKey(client);
        String dim = currentDimensionKey(client);
        int x = client.player.getBlockX();
        int y = client.player.getBlockY();
        int z = client.player.getBlockZ();
        List<JayverConfig.WaypointEntry> list = config.waypoints;
        if (list.size() >= MAX_WAYPOINTS) {
            list.remove(0);
        }
        list.add(new JayverConfig.WaypointEntry(name, server, dim, x, y, z, color, true, death));
    }

    public boolean tickDeathCheck(Minecraft client, JayverConfig config) {
        if (!isEnabled() || !autoDeathWaypoint() || client == null || client.player == null) {
            wasDead = false;
            return false;
        }
        boolean dead = client.player.isDeadOrDying();
        boolean added = false;
        if (dead && !wasDead) {
            // Replace previous death waypoint on the same server+dimension.
            String server = currentServerKey(client);
            String dim = currentDimensionKey(client);
            config.waypoints.removeIf(w -> w != null
                    && w.death
                    && server.equals(w.server)
                    && dim.equals(w.dimension));
            addHere(client, config, "Last Death", 0xFFEF4444, true);
            added = true;
        }
        wasDead = dead;
        return added;
    }

    public void reset() {
        wasDead = false;
    }
}

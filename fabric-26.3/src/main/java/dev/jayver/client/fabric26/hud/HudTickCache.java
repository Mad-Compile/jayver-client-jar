package dev.jayver.client.fabric26.hud;

import dev.jayver.client.fabric26.JayverClientState;
import net.minecraft.client.Minecraft;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Tick-rate (20 Hz) cache backing {@link HudRenderer} so the per-frame render
 * path performs <b>zero</b> inventory scans, biome lookups, regex splits,
 * {@code LocalTime.now()} calls, effect sorting, or {@code ItemStack} /
 * {@code String.format} allocations.
 */
public final class HudTickCache {

    public static final int MAX_EFFECTS = 6;
    public static final int COOLDOWN_COUNT = 4;
    public static final int PVP_ITEM_COUNT = 5;

    private static final DateTimeFormatter CLOCK_24 = DateTimeFormatter.ofPattern("HH:mm");
    private static final DateTimeFormatter CLOCK_12 = DateTimeFormatter.ofPattern("h:mm a");

    private static final Item[] COOLDOWN_ITEMS = {
            Items.ENDER_PEARL, Items.SHIELD, Items.CHORUS_FRUIT, Items.WIND_CHARGE
    };
    private static final String[] COOLDOWN_LABELS = {"Pearl", "Shield", "Chorus", "Wind"};

    private static final Item[] PVP_ITEMS = {
            Items.TOTEM_OF_UNDYING, Items.GOLDEN_APPLE, Items.ENDER_PEARL, Items.ARROW, Items.END_CRYSTAL
    };

    private static final Comparator<MobEffectInstance> DURATION_COMPARATOR =
            Comparator.comparingInt(MobEffectInstance::getDuration);

    private static ItemStack[] cooldownProbes;
    private static ItemStack[] pvpProbes;

    // Reusable buffers — never allocated in render().
    private final StringBuilder sb = new StringBuilder(64);
    private final List<MobEffectInstance> effectSortBuf = new ArrayList<>(16);

    // Biome cache (updated only when player block X/Z changes).
    private int lastBiomeX = Integer.MIN_VALUE;
    private int lastBiomeZ = Integer.MIN_VALUE;
    private Object lastBiomeLevel;
    private String biomeName;

    // Armor cache (pre-allocated 5-slot array).
    public final ItemStack[] armorSlots = new ItemStack[5];
    public final int[] armorRemain = new int[5];
    public final float[] armorRatio = new float[5];
    public final String[] armorDurStrings = new String[5];
    public int armorPresentCount;

    // PvP item counts (scanned once per tick).
    public final int[] pvpCounts = new int[PVP_ITEM_COUNT];
    public final String[] pvpCountStrings = {"0", "0", "0", "0", "0"};

    // Cooldown cache.
    public final float[] cooldownPcts = new float[COOLDOWN_COUNT];
    public final int[] cooldownIntPcts = new int[COOLDOWN_COUNT];
    public final String[] cooldownTexts = new String[COOLDOWN_COUNT];
    public int activeCooldownCount;

    // Active effects cache (sorted & formatted once per tick / change).
    public final String[] effectLines = new String[MAX_EFFECTS];
    public final int[] effectColors = new int[MAX_EFFECTS];
    public int effectCount;
    private int lastEffectSignature = Integer.MIN_VALUE;

    // Clock cache (checked once per second / 20 ticks).
    private int clockTickCounter = 20;
    private int lastClockMinute = -1;
    private boolean lastClock24h;
    public String clockText = "12:00";

    // Keystrokes CPS string cache.
    private int lastLeftCps = -1;
    private int lastRightCps = -1;
    public String leftCpsText = "0 CPS";
    public String rightCpsText = "0 CPS";

    /** Returns true when the item's built-in registry holder has bound data components. */
    public static boolean areItemComponentsBound(Item item) {
        if (item == null) {
            return false;
        }
        try {
            return item.builtInRegistryHolder().areComponentsBound();
        } catch (NullPointerException | IllegalStateException ignored) {
            return false;
        }
    }

    private static boolean areProbeComponentsBound() {
        for (Item item : COOLDOWN_ITEMS) {
            if (!areItemComponentsBound(item)) {
                return false;
            }
        }
        for (Item item : PVP_ITEMS) {
            if (!areItemComponentsBound(item)) {
                return false;
            }
        }
        return true;
    }

    private static boolean ensureProbes() {
        if (cooldownProbes != null && pvpProbes != null) {
            return true;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc == null || mc.level == null || !areProbeComponentsBound()) {
            return false;
        }
        try {
            ItemStack[] cd = new ItemStack[COOLDOWN_COUNT];
            for (int i = 0; i < COOLDOWN_COUNT; i++) {
                cd[i] = new ItemStack(COOLDOWN_ITEMS[i]);
            }
            ItemStack[] pvp = new ItemStack[PVP_ITEM_COUNT];
            for (int i = 0; i < PVP_ITEM_COUNT; i++) {
                pvp[i] = new ItemStack(PVP_ITEMS[i]);
            }
            cooldownProbes = cd;
            pvpProbes = pvp;
            return true;
        } catch (NullPointerException | IllegalStateException ignored) {
            return false;
        }
    }

    /** Returns pre-allocated cooldown probes, or {@code null} if not in-world / components not bound yet. */
    public static ItemStack[] cooldownProbes() {
        return ensureProbes() ? cooldownProbes : null;
    }

    /** Returns pre-allocated PvP item probes, or {@code null} if not in-world / components not bound yet. */
    public static ItemStack[] pvpProbes() {
        return ensureProbes() ? pvpProbes : null;
    }

    public String biomeName() {
        return biomeName;
    }

    public void update(Minecraft client, JayverClientState state) {
        if (client == null || client.player == null || client.level == null) {
            armorPresentCount = 0;
            activeCooldownCount = 0;
            effectCount = 0;
            lastEffectSignature = Integer.MIN_VALUE;
            biomeName = null;
            lastBiomeLevel = null;
            return;
        }
        ensureProbes();

        Player player = client.player;
        updateBiome(client, player);
        updateArmor(player);
        updatePvpItems(player);
        updateCooldowns(player);
        updateEffects(player);
        updateClock(state.config().client.clock24h);
        updateCpsStrings(state.clicks().leftCps(), state.clicks().rightCps());
    }

    public void updateCpsStrings(int leftCps, int rightCps) {
        if (leftCps != lastLeftCps) {
            lastLeftCps = leftCps;
            leftCpsText = leftCps + " CPS";
        }
        if (rightCps != lastRightCps) {
            lastRightCps = rightCps;
            rightCpsText = rightCps + " CPS";
        }
    }

    private void updateBiome(Minecraft client, Player player) {
        if (client.level == null) {
            biomeName = null;
            lastBiomeLevel = null;
            return;
        }
        int bx = (int) Math.floor(player.getX());
        int bz = (int) Math.floor(player.getZ());
        if (client.level == lastBiomeLevel && bx == lastBiomeX && bz == lastBiomeZ) {
            return;
        }
        lastBiomeLevel = client.level;
        lastBiomeX = bx;
        lastBiomeZ = bz;
        var optKey = client.level.getBiome(player.blockPosition()).unwrapKey();
        if (optKey.isEmpty()) {
            biomeName = null;
            return;
        }
        String raw = optKey.get().identifier().toString();
        biomeName = titleCaseBiomeNoSplit(raw);
    }

    private String titleCaseBiomeNoSplit(String id) {
        int colon = id.indexOf(':');
        int start = colon >= 0 ? colon + 1 : 0;
        int len = id.length();
        sb.setLength(0);
        boolean capNext = true;
        for (int i = start; i < len; i++) {
            char ch = id.charAt(i);
            if (ch == '_') {
                if (sb.length() > 0) {
                    sb.append(' ');
                }
                capNext = true;
            } else {
                sb.append(capNext ? Character.toUpperCase(ch) : ch);
                capNext = false;
            }
        }
        return sb.length() > 0 ? sb.toString() : id;
    }

    private void updateArmor(Player player) {
        armorSlots[0] = player.getItemBySlot(EquipmentSlot.MAINHAND);
        armorSlots[1] = player.getItemBySlot(EquipmentSlot.HEAD);
        armorSlots[2] = player.getItemBySlot(EquipmentSlot.CHEST);
        armorSlots[3] = player.getItemBySlot(EquipmentSlot.LEGS);
        armorSlots[4] = player.getItemBySlot(EquipmentSlot.FEET);

        int present = 0;
        for (int i = 0; i < 5; i++) {
            ItemStack s = armorSlots[i];
            if (s == null || s.isEmpty()) {
                armorRemain[i] = -1;
                armorRatio[i] = 1.0f;
                continue;
            }
            present++;
            if (s.isDamaged() && s.getMaxDamage() > 0) {
                int remain = s.getMaxDamage() - s.getDamageValue();
                armorRatio[i] = (float) remain / s.getMaxDamage();
                if (remain != armorRemain[i]) {
                    armorRemain[i] = remain;
                    armorDurStrings[i] = Integer.toString(remain);
                }
            } else {
                armorRemain[i] = -1;
                armorRatio[i] = 1.0f;
            }
        }
        armorPresentCount = present;
    }

    private void updatePvpItems(Player player) {
        var inv = player.getInventory();
        int totems = 0, gapples = 0, pearls = 0, arrows = 0, crystals = 0;
        int size = inv.getContainerSize();
        for (int i = 0; i < size; i++) {
            ItemStack stack = inv.getItem(i);
            if (stack.isEmpty()) continue;
            int count = stack.getCount();
            if (stack.is(Items.TOTEM_OF_UNDYING)) totems += count;
            else if (stack.is(Items.GOLDEN_APPLE) || stack.is(Items.ENCHANTED_GOLDEN_APPLE)) gapples += count;
            else if (stack.is(Items.ENDER_PEARL)) pearls += count;
            else if (stack.is(Items.ARROW) || stack.is(Items.SPECTRAL_ARROW) || stack.is(Items.TIPPED_ARROW)) arrows += count;
            else if (stack.is(Items.END_CRYSTAL)) crystals += count;
        }
        setPvpCount(0, totems);
        setPvpCount(1, gapples);
        setPvpCount(2, pearls);
        setPvpCount(3, arrows);
        setPvpCount(4, crystals);
    }

    private void setPvpCount(int idx, int count) {
        if (pvpCounts[idx] != count) {
            pvpCounts[idx] = count;
            pvpCountStrings[idx] = Integer.toString(count);
        }
    }

    private void updateCooldowns(Player player) {
        ItemStack[] probes = cooldownProbes();
        if (probes == null) {
            activeCooldownCount = 0;
            return;
        }
        var cooldowns = player.getCooldowns();
        int active = 0;
        for (int i = 0; i < COOLDOWN_COUNT; i++) {
            float pct = cooldowns.getCooldownPercent(probes[i], 0.0f);
            cooldownPcts[i] = pct;
            if (pct > 0.0f) {
                active++;
                int intPct = Math.round(pct * 100.0f);
                if (intPct != cooldownIntPcts[i] || cooldownTexts[i] == null) {
                    cooldownIntPcts[i] = intPct;
                    sb.setLength(0);
                    sb.append(COOLDOWN_LABELS[i]).append("  ").append(intPct).append('%');
                    cooldownTexts[i] = sb.toString();
                }
            } else {
                cooldownIntPcts[i] = 0;
            }
        }
        activeCooldownCount = active;
    }

    private void updateEffects(Player player) {
        var active = player.getActiveEffects();
        if (active.isEmpty()) {
            effectCount = 0;
            lastEffectSignature = 0;
            return;
        }
        // Compute cheap signature (effect identity + amplifier + whole second) to avoid re-formatting every tick.
        int sig = active.size();
        for (MobEffectInstance eff : active) {
            int sec = eff.getDuration() < 0 ? -1 : eff.getDuration() / 20;
            sig = 31 * sig + System.identityHashCode(eff.getEffect().value());
            sig = 31 * sig + eff.getAmplifier();
            sig = 31 * sig + sec;
        }
        if (sig == lastEffectSignature) {
            return;
        }
        lastEffectSignature = sig;

        effectSortBuf.clear();
        effectSortBuf.addAll(active);
        effectSortBuf.sort(DURATION_COMPARATOR);

        int count = Math.min(MAX_EFFECTS, effectSortBuf.size());
        for (int i = 0; i < count; i++) {
            MobEffectInstance effect = effectSortBuf.get(i);
            String name = effect.getEffect().value().getDisplayName().getString();
            int amp = effect.getAmplifier();
            int dur = effect.getDuration();
            boolean low = dur >= 0 && dur < 200;

            sb.setLength(0);
            sb.append(name);
            if (amp > 0) {
                sb.append(' ').append(roman(amp + 1));
            }
            sb.append("  ");
            if (dur < 0) {
                sb.append('\u221e');
            } else {
                int totalSec = Math.max(0, dur / 20);
                int mins = totalSec / 60;
                int secs = totalSec % 60;
                sb.append(mins).append(':');
                if (secs < 10) sb.append('0');
                sb.append(secs);
            }
            effectLines[i] = sb.toString();
            effectColors[i] = low ? (dur < 100 ? 0xFFF87171 : 0xFFFBBF24) : 0xFFFFFFFF;
        }
        effectCount = count;
    }

    private void updateClock(boolean clock24h) {
        clockTickCounter++;
        if (clockTickCounter < 20 && clock24h == lastClock24h && lastClockMinute >= 0) {
            return;
        }
        clockTickCounter = 0;
        LocalTime now = LocalTime.now();
        int minKey = now.getHour() * 60 + now.getMinute();
        if (minKey != lastClockMinute || clock24h != lastClock24h) {
            lastClockMinute = minKey;
            lastClock24h = clock24h;
            clockText = now.format(clock24h ? CLOCK_24 : CLOCK_12);
        }
    }

    private static String roman(int value) {
        return switch (Math.max(1, Math.min(5, value))) {
            case 1 -> "I";
            case 2 -> "II";
            case 3 -> "III";
            case 4 -> "IV";
            default -> "V";
        };
    }
}

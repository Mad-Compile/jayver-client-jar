package dev.jayver.client.fabric26.mixin;

import dev.jayver.client.fabric26.JayverClient26Mod;
import dev.jayver.client.fabric26.JayverClientState;
import dev.jayver.client.fabric26.perf.RenderPerfState;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.WeatherEffectRenderer;
import net.minecraft.client.renderer.state.level.WeatherRenderState;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;

/**
 * Fast weather optimization: when {@code fastWeather} is active (Ultra FPS /
 * Fast Sky &amp; Clouds) and {@code WeatherChangerModule} is not forcing an override,
 * trims distant rain/snow columns (&gt; 16 blocks) and halves remaining column
 * density for major storm fill-rate savings.
 */
@Mixin(WeatherEffectRenderer.class)
public abstract class WeatherEffectRendererMixin {

    @Inject(method = "extractRenderState", at = @At("TAIL"), require = 0)
    private void jayver$trimWeatherColumns(ClientLevel level, float partialTicks, Vec3 camPos,
                                           WeatherRenderState renderState, CallbackInfo ci) {
        if (renderState == null || camPos == null || renderState.intensity <= 0.0f) {
            return;
        }
        JayverClientState state = JayverClient26Mod.state();
        if (state == null || state.weatherChangerModule().isEnabled()) {
            return;
        }
        RenderPerfState perf = state.perf();
        if (!perf.fastWeather) {
            return;
        }
        double maxDistSq = perf.weatherCullDistSq;
        int camX = (int) Math.floor(camPos.x);
        int camZ = (int) Math.floor(camPos.z);
        jayver$compact(renderState.rainColumns, camX, camZ, maxDistSq);
        jayver$compact(renderState.snowColumns, camX, camZ, maxDistSq);
    }

    @Unique
    private static void jayver$compact(List<WeatherEffectRenderer.ColumnInstance> list,
                                       int camX, int camZ, double maxDistSq) {
        int size = list.size();
        if (size == 0) {
            return;
        }
        int write = 0;
        for (int i = 0; i < size; i++) {
            WeatherEffectRenderer.ColumnInstance col = list.get(i);
            // Checkerboard cull halves density while keeping even visual coverage.
            if (((col.x() + col.z()) & 1) != 0) {
                continue;
            }
            int dx = col.x() - camX;
            int dz = col.z() - camZ;
            if ((dx * dx + dz * dz) > maxDistSq) {
                continue;
            }
            list.set(write++, col);
        }
        if (write < size) {
            list.subList(write, size).clear();
        }
    }
}

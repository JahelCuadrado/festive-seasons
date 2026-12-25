package com.einsteinmods.festiveseasons.client.sky;

import com.einsteinmods.festiveseasons.FestiveSeasons;
import com.einsteinmods.festiveseasons.client.FestiveLook;
import com.einsteinmods.festiveseasons.client.FestiveSeasonsState;
import com.einsteinmods.festiveseasons.core.SantaFlight;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.pipeline.BlendFunction;
import com.mojang.renderpearl.api.pipeline.ColorTargetState;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import java.util.Optional;
import java.util.function.Supplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.BindGroupLayouts;
import net.minecraft.client.renderer.texture.TextureHandle;
import net.minecraft.core.Holder;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.clock.ClockInstance;
import net.minecraft.world.clock.WorldClock;
import org.joml.Matrix4f;
import org.joml.Matrix4fStack;
import org.joml.Vector4f;
import org.jspecify.annotations.Nullable;

/**
 * Santa's sleigh and four reindeer, a black silhouette with a glowing red nose, crossing in front
 * of the moon on some nights ({@link SantaFlight} picks when). At Halloween the same flight shows a
 * witch on her broom with three bats instead ({@link #WITCH_TEXTURE}, same frame layout). Drawn by
 * {@code SkyRendererMixin} right after vanilla's sun, moon and stars ({@code
 * SkyRenderer#renderSunMoonAndStars}), in the moon's own frame: vanilla's {@code renderMoon}
 * rotates Y -90 degrees, then X by the moon angle, and draws a textured quad 100 blocks out; the
 * sleigh uses the same transform plus a sideways swing across the moon's path, so at mid-crossing
 * it is centred on the moon.
 *
 * <p>Per client tick: a settings read and, while on, one clock lookup and a few integer operations.
 * Per frame outside a crossing: one int compare and return (no allocation). During a crossing (12
 * seconds on about one night in three): one draw call of a static 3-quad buffer built once, and one
 * transform upload (a fresh matrix and colour, as vanilla's moon does every frame).
 */
public final class SantaSleigh {
  private static final Identifier TEXTURE =
      FestiveSeasons.id("textures/environment/santa_sleigh.png");

  /** {@code sky_witch()}: the sleigh's frame size and leg-frame count, so one mesh draws both. */
  private static final Identifier WITCH_TEXTURE =
      FestiveSeasons.id("textures/environment/halloween_witch.png");

  /** Vanilla's moon: 100 blocks out, its quad 20 blocks to each side ({@code renderMoon}). */
  private static final float SKY_DISTANCE = 100.0F;

  /**
   * Vanilla's bright moon disc is 8 of its sprite's 32 pixels (the rest is a faint halo): 10 blocks
   * of its 40-block quad.
   */
  private static final float MOON_DISC_WIDTH = 10.0F;

  /** Silhouette length in moon widths. */
  private static final float MOON_WIDTHS_LONG = 3.5F;

  /** Texture frame size in pixels ({@code sky_sleigh()} in {@code tools/make_textures.py}). */
  private static final float FRAME_WIDTH = 90.0F;

  private static final float FRAME_HEIGHT = 20.0F;

  private static final float HALF_LENGTH = MOON_DISC_WIDTH * MOON_WIDTHS_LONG / 2.0F;
  private static final float HALF_HEIGHT = HALF_LENGTH * FRAME_HEIGHT / FRAME_WIDTH;

  /** Angle swept across the moon's path during a crossing, centred on the moon. */
  private static final float SWEEP_RADIANS = 50.0F * Mth.DEG_TO_RAD;

  /**
   * Vanilla's sky turn before the celestial bodies' own rotation ({@code renderSunMoonAndStars}).
   */
  private static final float SKY_YAW_RADIANS = -90.0F * Mth.DEG_TO_RAD;

  /** Below this the sleigh is invisible; skip the draw. */
  private static final float INVISIBLE = 0.004F;

  private static final int VERTICES_PER_QUAD = 4;
  private static final int INDICES_PER_QUAD = 6;

  /** Vanilla's celestial pipeline, but alpha-blended so black darkens the moon behind it. */
  private static final RenderPipeline PIPELINE =
      RenderPipeline.builder()
          .withBindGroupLayout(BindGroupLayouts.GLOBALS)
          .withBindGroupLayout(BindGroupLayouts.PROJECTION)
          .withBindGroupLayout(BindGroupLayouts.DYNAMIC_TRANSFORMS)
          .withBindGroupLayout(BindGroupLayouts.SAMPLER0)
          .withLocation(FestiveSeasons.id("pipeline/santa_sleigh"))
          .withVertexShader("core/position_tex")
          .withFragmentShader("core/position_tex")
          .withColorTargetState(new ColorTargetState(BlendFunction.TRANSLUCENT))
          .withVertexBinding(0, DefaultVertexFormat.POSITION_TEX)
          .withPrimitiveTopology(PrimitiveTopology.QUADS)
          // Seen from below whichever way the quad winds: pipelines cull back faces by default.
          .withCull(false)
          .build();

  private static final Supplier<String> DEBUG_LABEL = () -> "Festive Seasons Santa's sleigh";
  private static final Supplier<String> BUFFER_LABEL = () -> "Festive Seasons Santa's sleigh mesh";

  private static int ticksIntoFlight = SantaFlight.NOT_FLYING;
  private static boolean clockRunning;
  private static @Nullable GpuBuffer mesh;
  private static @Nullable TextureHandle texture;

  private SantaSleigh() {}

  /** Client tick: reads the day clock and works out whether, and how far, the sleigh is flying. */
  public static void tick(Minecraft minecraft) {
    ClientLevel level = minecraft.level;
    FestiveLook look = FestiveSeasonsState.look();
    Identifier flier =
        look.santaSleigh() ? TEXTURE : look.halloween().witchFlight() ? WITCH_TEXTURE : null;
    if (level == null || flier == null) {
      ticksIntoFlight = SantaFlight.NOT_FLYING;
      return;
    }
    Optional<Holder<WorldClock>> clock = level.dimensionType().defaultClock();
    if (clock.isEmpty()) {
      ticksIntoFlight = SantaFlight.NOT_FLYING;
      return;
    }
    ClockInstance time = level.clockManager().getInstance(clock.get());
    ticksIntoFlight = SantaFlight.ticksIntoFlight(time.totalTicks());
    clockRunning = !time.isPaused();
    if (ticksIntoFlight >= 0) {
      // Loaded here, never in render: a first load uploads the image, which is not allowed while
      // the sky render pass is open. Fetched each tick of a crossing (one map lookup), so a
      // resource reload never leaves a stale texture behind.
      texture = minecraft.getTextureManager().getTexture(flier);
    }
  }

  /** Whether the sleigh (at Halloween, the witch) is crossing the sky right now. */
  public static boolean isFlying() {
    return ticksIntoFlight >= 0;
  }

  /**
   * Draws the sleigh into the sky pass; {@code moonAngle} and {@code rainBrightness} (the moon's
   * opacity, 0 in full rain) come from vanilla's sky state.
   */
  public static void render(RenderPass renderPass, float moonAngle, float rainBrightness) {
    int ticks = ticksIntoFlight;
    TextureHandle sprite = texture;
    if (ticks < 0 || sprite == null) {
      return;
    }
    float partialTick =
        clockRunning
            ? Minecraft.getInstance().getDeltaTracker().getGameTimeDeltaPartialTick(false)
            : 0.0F;
    float progress = SantaFlight.progress(ticks, partialTick);
    float alpha = rainBrightness * SantaFlight.visibility(progress);
    if (alpha < INVISIBLE) {
      return;
    }
    GpuBuffer vertices = mesh;
    if (vertices == null) {
      vertices = buildMesh();
      mesh = vertices;
    }
    Matrix4fStack modelView = RenderSystem.getModelViewStack();
    modelView.pushMatrix();
    modelView.rotateY(SKY_YAW_RADIANS);
    modelView.rotateX(moonAngle);
    // Towards local +x, where the lead reindeer faces (u = 1); a positive Z turn moves towards -x.
    modelView.rotateZ((0.5F - progress) * SWEEP_RADIANS);
    modelView.translate(0.0F, SKY_DISTANCE, 0.0F);
    modelView.scale(HALF_LENGTH, 1.0F, HALF_HEIGHT);
    GpuBufferSlice transforms =
        RenderSystem.getDynamicUniforms()
            .writeTransform(new Matrix4f(modelView), new Vector4f(1.0F, 1.0F, 1.0F, alpha));
    modelView.popMatrix();
    RenderSystem.AutoStorageIndexBuffer quadIndices =
        RenderSystem.getSequentialBuffer(PrimitiveTopology.QUADS);
    renderPass.pushDebugGroup(DEBUG_LABEL);
    renderPass.setPipeline(RenderSystem.getCompiledPipeline(PIPELINE, renderPass.activeSubpass()));
    RenderSystem.bindDefaultUniforms(renderPass);
    renderPass.setUniform("DynamicTransforms", transforms);
    renderPass.setUniform("Sampler0", sprite.textureView(), sprite.sampler());
    renderPass.setVertexBuffer(0, vertices.slice());
    renderPass.setIndexBuffer(quadIndices.getBuffer(INDICES_PER_QUAD), quadIndices.type());
    renderPass.drawIndexed(
        INDICES_PER_QUAD, 1, 0, SantaFlight.legFrame(ticks) * VERTICES_PER_QUAD, 0);
    renderPass.popDebugGroup();
  }

  /**
   * One unit quad per leg frame (frames stacked top to bottom in the texture), like vanilla's moon
   * phases ({@code SkyRenderer#buildMoonPhases}); built once, on the render thread.
   */
  private static GpuBuffer buildMesh() {
    int size =
        SantaFlight.LEG_FRAMES
            * VERTICES_PER_QUAD
            * DefaultVertexFormat.POSITION_TEX.getVertexSize();
    try (ByteBufferBuilder bytes = ByteBufferBuilder.exactlySized(size)) {
      BufferBuilder builder =
          new BufferBuilder(bytes, PrimitiveTopology.QUADS, DefaultVertexFormat.POSITION_TEX);
      for (int frame = 0; frame < SantaFlight.LEG_FRAMES; frame++) {
        float top = (float) frame / SantaFlight.LEG_FRAMES;
        float bottom = (float) (frame + 1) / SantaFlight.LEG_FRAMES;
        // Local +z points away from the zenith while the moon climbs: the texture's top goes at -z.
        builder.addVertex(-1.0F, 0.0F, -1.0F).setUv(0.0F, bottom);
        builder.addVertex(1.0F, 0.0F, -1.0F).setUv(1.0F, bottom);
        builder.addVertex(1.0F, 0.0F, 1.0F).setUv(1.0F, top);
        builder.addVertex(-1.0F, 0.0F, 1.0F).setUv(0.0F, top);
      }
      try (MeshData meshData = builder.buildOrThrow()) {
        return RenderSystem.getDevice()
            .createBuffer(BUFFER_LABEL, GpuBuffer.USAGE_VERTEX, meshData.vertexBuffer());
      }
    }
  }
}

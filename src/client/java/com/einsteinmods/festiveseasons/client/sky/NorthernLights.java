package com.einsteinmods.festiveseasons.client.sky;

import com.einsteinmods.festiveseasons.FestiveSeasons;
import com.einsteinmods.festiveseasons.client.FestiveSeasonsState;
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
import java.util.function.Supplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BindGroupLayouts;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import org.joml.Vector4f;
import org.jspecify.annotations.Nullable;

/**
 * Soft northern lights in the night sky while the player stands where it snows (a cold biome or
 * high up), in the Overworld only. Drawn by {@code SkyRendererMixin} right after vanilla's sun,
 * moon and stars ({@code SkyRenderer#renderSunMoonAndStars}), in the same sky render pass.
 *
 * <p>The curtains are one static vertex buffer built once (~37 KB of GPU memory); the shader {@code
 * festiveseasons:core/aurora} moves their folds and brightness from the game time, so the CPU never
 * touches a vertex again. Per frame, only while visible: one draw call and one transform upload
 * (the vanilla uniform API takes fresh matrix and colour objects, as vanilla's own sky bodies do).
 * Otherwise one float compare. Per client tick: a counter and a fade step; once a second, one biome
 * lookup at the player.
 */
public final class NorthernLights {
  private static final int CHECK_TICKS = 20;

  /** Fades in or out over five seconds. */
  private static final float FADE_STEP = 1.0F / (5 * 20);

  /** Vanilla's night star brightness is 0.5 ({@code Timelines}, overworld day track). */
  private static final float NIGHT_STAR_BRIGHTNESS = 0.5F;

  /** Below this the lights are invisible; skip the draw. */
  private static final float INVISIBLE = 0.004F;

  /** Overall strength: soft, never brighter than the moonlit sky around it. */
  private static final float PEAK_ALPHA = 0.55F;

  private static final int SEGMENTS = 64;
  private static final int ROWS = 3;
  private static final int VERTICES_PER_QUAD = 4;

  /** Curtain rows, bottom to top: a soft edge, a bright green band, teal, a violet fringe. */
  private static final float[] ROW_HEIGHTS = {0.0F, 4.0F, 20.0F, 46.0F};

  private static final int[] ROW_COLOURS = {0x58FF9A, 0x4CFF96, 0x3CC8C8, 0x9A5AE6};
  private static final float[] ROW_ALPHAS = {0.0F, 1.0F, 0.45F, 0.0F};

  /**
   * Curtains as (first azimuth, last azimuth in degrees from north, distance, bottom height,
   * strength): mostly across the northern sky, overlapping like real arcs.
   */
  private static final float[][] CURTAINS = {
    {-80.0F, 15.0F, 104.0F, 40.0F, 1.0F},
    {-25.0F, 75.0F, 96.0F, 48.0F, 0.85F},
    {-55.0F, 50.0F, 112.0F, 62.0F, 0.6F},
  };

  private static final RenderPipeline PIPELINE =
      RenderPipeline.builder()
          .withBindGroupLayout(BindGroupLayouts.GLOBALS)
          .withBindGroupLayout(BindGroupLayouts.PROJECTION)
          .withBindGroupLayout(BindGroupLayouts.DYNAMIC_TRANSFORMS)
          .withLocation(FestiveSeasons.id("pipeline/northern_lights"))
          .withVertexShader(FestiveSeasons.id("core/aurora"))
          .withFragmentShader("core/position_color")
          .withColorTargetState(new ColorTargetState(BlendFunction.OVERLAY))
          .withVertexBinding(0, DefaultVertexFormat.POSITION_COLOR)
          .withPrimitiveTopology(PrimitiveTopology.QUADS)
          // Seen from below and from either side: pipelines cull back faces by default.
          .withCull(false)
          .build();

  private static final Supplier<String> DEBUG_LABEL = () -> "Festive Seasons northern lights";
  private static final Supplier<String> BUFFER_LABEL = () -> "Festive Seasons northern lights mesh";

  private static float fade;
  private static boolean whereItSnows;
  private static int ticksToCheck;
  private static @Nullable GpuBufferSlice mesh;
  private static int indexCount;

  private NorthernLights() {}

  /** Client tick: checks the biome once a second and moves the fade towards its target. */
  public static void tick(Minecraft minecraft) {
    boolean wanted =
        FestiveSeasonsState.look().northernLights()
            && minecraft.level != null
            && minecraft.player != null
            && minecraft.level.dimension() == Level.OVERWORLD;
    if (!wanted) {
      whereItSnows = false;
      ticksToCheck = 0;
    } else if (--ticksToCheck <= 0) {
      ticksToCheck = CHECK_TICKS;
      // With snow on the ground everywhere ("Snowy ground and roofs"), every biome; else only
      // those cold enough to snow.
      BlockPos position = minecraft.player.blockPosition();
      whereItSnows =
          FestiveSeasonsState.look().snowyRoofs()
              || minecraft
                  .level
                  .getBiome(position)
                  .value()
                  .coldEnoughToSnow(position, minecraft.level.getSeaLevel());
    }
    float target = whereItSnows ? 1.0F : 0.0F;
    if (fade != target) {
      fade = whereItSnows ? Math.min(1.0F, fade + FADE_STEP) : Math.max(0.0F, fade - FADE_STEP);
    }
  }

  /**
   * Draws the curtains into the sky pass; {@code starBrightness} (0 by day, 0.5 at night, 0 in
   * rain) and {@code rainBrightness} come from vanilla's sky state.
   */
  public static void render(RenderPass renderPass, float rainBrightness, float starBrightness) {
    if (fade <= 0.0F) {
      return;
    }
    float night = Math.min(1.0F, starBrightness / NIGHT_STAR_BRIGHTNESS);
    float strength = fade * night * rainBrightness * PEAK_ALPHA;
    if (strength < INVISIBLE) {
      return;
    }
    GpuBufferSlice vertices = mesh;
    if (vertices == null) {
      vertices = buildMesh();
      mesh = vertices;
    }
    GpuBufferSlice transforms =
        RenderSystem.getDynamicUniforms()
            .writeTransform(
                RenderSystem.getModelViewMatrixCopy(), new Vector4f(1.0F, 1.0F, 1.0F, strength));
    RenderSystem.AutoStorageIndexBuffer quadIndices =
        RenderSystem.getSequentialBuffer(PrimitiveTopology.QUADS);
    renderPass.pushDebugGroup(DEBUG_LABEL);
    renderPass.setPipeline(RenderSystem.getCompiledPipeline(PIPELINE, renderPass.activeSubpass()));
    RenderSystem.bindDefaultUniforms(renderPass);
    renderPass.setUniform("DynamicTransforms", transforms);
    renderPass.setVertexBuffer(0, vertices);
    renderPass.setIndexBuffer(quadIndices.getBuffer(indexCount), quadIndices.type());
    renderPass.drawIndexed(indexCount, 1, 0, 0, 0);
    renderPass.popDebugGroup();
  }

  /** Builds the static curtain mesh once, on the render thread. */
  private static GpuBufferSlice buildMesh() {
    int quads = CURTAINS.length * SEGMENTS * ROWS;
    int size = quads * VERTICES_PER_QUAD * DefaultVertexFormat.POSITION_COLOR.getVertexSize();
    try (ByteBufferBuilder bytes = ByteBufferBuilder.exactlySized(size)) {
      BufferBuilder builder =
          new BufferBuilder(bytes, PrimitiveTopology.QUADS, DefaultVertexFormat.POSITION_COLOR);
      for (float[] curtain : CURTAINS) {
        addCurtain(builder, curtain);
      }
      try (MeshData meshData = builder.buildOrThrow()) {
        indexCount = meshData.drawState().indexCount();
        GpuBuffer buffer =
            RenderSystem.getDevice()
                .createBuffer(BUFFER_LABEL, GpuBuffer.USAGE_VERTEX, meshData.vertexBuffer());
        return buffer.slice();
      }
    }
  }

  private static void addCurtain(BufferBuilder builder, float[] curtain) {
    float first = curtain[0] * Mth.DEG_TO_RAD;
    float last = curtain[1] * Mth.DEG_TO_RAD;
    float distance = curtain[2];
    float bottom = curtain[3];
    float strength = curtain[4];
    for (int segment = 0; segment < SEGMENTS; segment++) {
      float startShare = (float) segment / SEGMENTS;
      float endShare = (float) (segment + 1) / SEGMENTS;
      for (int row = 0; row < ROWS; row++) {
        vertex(builder, first, last, distance, bottom, strength, startShare, row);
        vertex(builder, first, last, distance, bottom, strength, startShare, row + 1);
        vertex(builder, first, last, distance, bottom, strength, endShare, row + 1);
        vertex(builder, first, last, distance, bottom, strength, endShare, row);
      }
    }
  }

  private static void vertex(
      BufferBuilder builder,
      float first,
      float last,
      float distance,
      float bottom,
      float strength,
      float share,
      int row) {
    float azimuth = Mth.lerp(share, first, last);
    // A gentle S-bend, so the curtain is not a perfect circle round the player.
    float radius = distance * (1.0F + 0.08F * Mth.sin(share * Mth.TWO_PI * 1.5F));
    float lift = 6.0F * Mth.sin(share * Mth.PI * 2.0F + 1.0F);
    // Soft ends: the curtain fades out towards both of its ends.
    float ends = Mth.sin(share * Mth.PI);
    float alpha = ROW_ALPHAS[row] * ends * ends * strength;
    float x = radius * Mth.sin(azimuth);
    float z = -radius * Mth.cos(azimuth);
    float y = bottom + lift + ROW_HEIGHTS[row];
    int colour = ROW_COLOURS[row];
    builder
        .addVertex(x, y, z)
        .setColor(
            (colour >> 16 & 0xFF) / 255.0F,
            (colour >> 8 & 0xFF) / 255.0F,
            (colour & 0xFF) / 255.0F,
            alpha);
  }
}

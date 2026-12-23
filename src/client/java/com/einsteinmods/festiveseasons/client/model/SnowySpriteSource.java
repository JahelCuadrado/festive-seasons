package com.einsteinmods.festiveseasons.client.model;

import com.einsteinmods.festiveseasons.FestiveSeasons;
import com.einsteinmods.festiveseasons.client.FestiveSeasonsState;
import com.einsteinmods.festiveseasons.core.SnowCalendar;
import com.einsteinmods.festiveseasons.core.SnowCover;
import com.einsteinmods.festiveseasons.core.SnowEdge;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.serialization.MapCodec;
import java.io.IOException;
import java.io.InputStream;
import java.time.MonthDay;
import java.util.Map;
import java.util.Set;
import java.util.function.UnaryOperator;
import net.minecraft.client.renderer.texture.SpriteContents;
import net.minecraft.client.renderer.texture.atlas.SpriteSource;
import net.minecraft.client.resources.metadata.animation.FrameSize;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import org.jspecify.annotations.Nullable;

/**
 * Block-atlas sprite source ({@code assets/minecraft/atlases/blocks.json}) that adds, for every
 * block texture of vanilla, mods and resource packs alike, its snowy copies for today's snow cover
 * ({@link SnowCalendar}, read once per resource reload): the texture mixed towards snow by the
 * cover ({@link SnowCover}); the tops of grass, podzol and mycelium mix towards vanilla's (or the
 * pack's) {@code snow.png} instead, so they end as plain snow. The models paint vanilla's own quads
 * with these copies, so nothing is drawn on top of a block. Every block texture also gets a copy
 * with the snowy edge of vanilla's {@code grass_block_snow} along its top ({@link SnowEdge}), for
 * the sides of blocks with snow on them (blocks that can lie down, such as logs and hay, also get
 * it along the other three sides, for their turned side faces).
 *
 * <p>Only while the look uses them ({@code FestiveLook#usesSnowyCopies}); otherwise models find no
 * copy and keep vanilla's sprites. Runs once per resource reload, off the render thread. Measured
 * on vanilla 26.3: 1300 block textures, 372 736 pixels (about 2 MB of video memory with mipmaps for
 * one full copy), plus the same again for the side edges. An animated texture keeps only its first
 * frame.
 */
public final class SnowySpriteSource implements SpriteSource {
  public static final Identifier TYPE = FestiveSeasons.id("snowy_copies");
  private static final SnowySpriteSource INSTANCE = new SnowySpriteSource();
  public static final MapCodec<SnowySpriteSource> CODEC = MapCodec.unit(INSTANCE);

  private static final String BLOCK = "block/";
  private static final String SNOW_PREFIX = "block/snowy/";
  private static final String EDGE_PREFIX = "block/snowy_edge/";

  /** Folder of the copies with the edge along {@code side} (TOP uses {@link #EDGE_PREFIX}). */
  private static String edgePrefix(SnowEdge.Side side) {
    return switch (side) {
      case TOP -> EDGE_PREFIX;
      case LEFT -> "block/snowy_edge_left/";
      case BOTTOM -> "block/snowy_edge_bottom/";
      case RIGHT -> "block/snowy_edge_right/";
    };
  }

  /** Name ending of tinted side overlays (the grass side's). */
  private static final String OVERLAY = "_overlay";

  /** Vanilla's snowy grass side: the shape and colours of every side's snowy edge. */
  private static final Identifier SNOWY_SIDE =
      Identifier.withDefaultNamespace("textures/block/grass_block_snow.png");

  /** Vanilla's snow: what the tops of {@link #SNOW_GROUND} turn into. */
  private static final Identifier SNOW = Identifier.withDefaultNamespace("textures/block/snow.png");

  /** Ground tops that end as plain snow, like vanilla's snowy grass (user, 2026-12-21). */
  private static final Set<Identifier> SNOW_GROUND =
      Set.of(
          Identifier.withDefaultNamespace("block/grass_block_top"),
          Identifier.withDefaultNamespace("block/podzol_top"),
          Identifier.withDefaultNamespace("block/mycelium_top"));

  /** The snow cover the current atlas was built with; 0 while it holds no copies. */
  private static volatile float coverage;

  /** True when the current block atlas holds the snowy copies (the look used them at reload). */
  private static volatile boolean copiesBuilt;

  private SnowySpriteSource() {}

  /** True when the current block atlas holds the snowy copies. */
  public static boolean copiesBuilt() {
    return copiesBuilt;
  }

  /** True when the current block atlas holds the copies for the snow of {@code day}. */
  public static boolean isBuiltFor(MonthDay day) {
    return copiesBuilt && coverage == SnowCalendar.coverage(day);
  }

  /** The snow cover ({@link SnowCalendar#coverage}) the block atlas holds copies for; 0 = none. */
  public static float coverage() {
    return coverage;
  }

  /** Sprite id of the snowy pixels of block texture {@code texture} ({@code ns:block/name}). */
  static Identifier snowId(Identifier texture) {
    return copyId(SNOW_PREFIX, texture);
  }

  /**
   * Sprite id of {@code texture} with the snowy edge along its {@code side} ({@link
   * SnowEdge#edgedAlong}); only blocks that can lie down ({@link SnowEdge#mayLieDown}) have the
   * sides other than the top.
   */
  static Identifier edgeId(Identifier texture, SnowEdge.Side side) {
    return copyId(edgePrefix(side), texture);
  }

  /** True for a side overlay texture (the grass side's), painted whole like a top. */
  static boolean isOverlay(Identifier texture) {
    return texture.getPath().endsWith(OVERLAY);
  }

  private static Identifier copyId(String prefix, Identifier texture) {
    return FestiveSeasons.id(
        prefix + texture.getNamespace() + "/" + texture.getPath().substring(BLOCK.length()));
  }

  /** True for a block texture id ({@code ns:block/...}) this source makes snowy copies of. */
  static boolean isBlockTexture(Identifier texture) {
    return texture.getPath().startsWith(BLOCK)
        && !texture.getNamespace().equals(FestiveSeasons.MOD_ID);
  }

  @Override
  public void run(ResourceManager resourceManager, SpriteSource.Output output) {
    float cover = SnowCalendar.coverage(FestiveSeasonsState.today());
    boolean wanted = FestiveSeasonsState.look().usesSnowyCopies();
    // Without copies there is no snow: a Christmas that starts while the game runs would otherwise
    // show only the snow layers of fences and roofs over bare ground.
    coverage = wanted ? cover : 0.0F;
    copiesBuilt = wanted;
    if (!wanted) {
      // Outside Christmas (or with snow off) no copies: no load time or video memory for them.
      return;
    }
    @Nullable Pixels snow =
        resourceManager.getResource(SNOW).map(SnowySpriteSource::read).orElse(null);
    @Nullable Pixels snowySide =
        resourceManager.getResource(SNOWY_SIDE).map(SnowySpriteSource::read).orElse(null);
    Map<Identifier, Resource> files =
        resourceManager.listResources("textures/block", file -> file.getPath().endsWith(".png"));
    files.forEach(
        (file, resource) -> {
          Identifier texture = TEXTURE_ID_CONVERTER.fileToId(file);
          if (!isBlockTexture(texture)) {
            return;
          }
          Identifier snowy = snowId(texture);
          @Nullable Pixels target = SNOW_GROUND.contains(texture) ? snow : null;
          output.add(
              snowy, loader -> load(snowy, resource, pixels -> snowPixels(pixels, target, cover)));
          if (snowySide != null) {
            boolean turns = SnowEdge.mayLieDown(baseName(texture));
            for (SnowEdge.Side side : SnowEdge.Side.values()) {
              if (side != SnowEdge.Side.TOP && !turns) {
                continue;
              }
              Identifier edged = edgeId(texture, side);
              output.add(
                  edged,
                  loader -> load(edged, resource, pixels -> edged(pixels, snowySide, cover, side)));
            }
          }
        });
  }

  private static Pixels snowPixels(Pixels pixels, @Nullable Pixels target, float cover) {
    int[] argb =
        target == null
            ? SnowCover.snow(pixels.argb(), cover)
            : SnowCover.toward(pixels.argb(), pixels.size(), target.argb(), target.size(), cover);
    return new Pixels(argb, pixels.size());
  }

  private static Pixels edged(Pixels pixels, Pixels snowySide, float cover, SnowEdge.Side side) {
    int[] edge = SnowEdge.edge(snowySide.argb(), snowySide.size(), pixels.size());
    return new Pixels(
        SnowEdge.edgedAlong(pixels.argb(), pixels.size(), edge, cover, side), pixels.size());
  }

  /** The texture's file name without folders ({@code block/oak_log} gives {@code oak_log}). */
  private static String baseName(Identifier texture) {
    String path = texture.getPath();
    return path.substring(path.lastIndexOf('/') + 1);
  }

  private static @Nullable SpriteContents load(
      Identifier id, Resource resource, UnaryOperator<Pixels> paint) {
    @Nullable Pixels source = read(resource);
    if (source == null) {
      // An unreadable texture gets no copy: those blocks keep their look.
      return null;
    }
    Pixels painted = paint.apply(source);
    int size = painted.size();
    NativeImage image = new NativeImage(size, size, true);
    for (int y = 0; y < size; y++) {
      for (int x = 0; x < size; x++) {
        image.setPixel(x, y, painted.argb()[y * size + x]);
      }
    }
    return new SpriteContents(id, new FrameSize(size, size), image);
  }

  /** The first square frame of {@code resource} as ARGB pixels, or null if it cannot be read. */
  private static @Nullable Pixels read(Resource resource) {
    try (InputStream stream = resource.open();
        NativeImage image = NativeImage.read(stream)) {
      int size = Math.min(image.getWidth(), image.getHeight());
      int[] argb = new int[size * size];
      for (int y = 0; y < size; y++) {
        for (int x = 0; x < size; x++) {
          argb[y * size + x] = image.getPixel(x, y);
        }
      }
      return new Pixels(argb, size);
    } catch (IOException exception) {
      return null;
    }
  }

  @Override
  public MapCodec<SnowySpriteSource> codec() {
    return CODEC;
  }

  /** A square image as ARGB pixels, row by row. */
  private record Pixels(int[] argb, int size) {}
}

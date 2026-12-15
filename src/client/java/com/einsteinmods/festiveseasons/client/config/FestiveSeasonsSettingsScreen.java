package com.einsteinmods.festiveseasons.client.config;

import com.einsteinmods.festiveseasons.client.FestiveSeasonsState;
import com.einsteinmods.festiveseasons.config.FestiveSeasonsSettings;
import com.einsteinmods.festiveseasons.core.BellFrequency;
import com.einsteinmods.festiveseasons.core.SeasonWindow;
import com.einsteinmods.festiveseasons.core.SnowStyle;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractSelectionList;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.components.tabs.MenuTabBar;
import net.minecraft.client.gui.components.tabs.Tab;
import net.minecraft.client.gui.components.tabs.TabManager;
import net.minecraft.client.gui.layouts.FrameLayout;
import net.minecraft.client.gui.layouts.Layout;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.worldselection.CreateWorldScreen;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import org.jspecify.annotations.Nullable;

/**
 * Settings of {@code config/festiveseasons.json}, built from vanilla widgets and laid out like a
 * YACL screen: a tab bar, the options list on the left two thirds, and on the right a description
 * of the hovered option above the Cancel/Reset, Undo and Save/Done buttons. Copied from World Trim
 * (no shared code): fix widget bugs in both.
 *
 * <p>Changes stay pending until "Save Changes", which writes the file and applies them at once.
 */
public final class FestiveSeasonsSettingsScreen extends Screen {
  private static final String KEY_PREFIX = "config.festiveseasons.";
  private static final String DESCRIPTION_SUFFIX = ".description";
  private static final String TOOLTIP_SUFFIX = ".tooltip";

  private static final Component SAVE = Component.translatable(KEY_PREFIX + "save");
  private static final Tooltip SAVE_TOOLTIP = tooltip("save");
  private static final Tooltip DONE_TOOLTIP = tooltip("done");
  private static final Tooltip CANCEL_TOOLTIP = tooltip("cancel");
  private static final Component RESET_ALL = Component.translatable("controls.reset");
  private static final Tooltip RESET_ALL_TOOLTIP = tooltip("reset");
  private static final Component UNDO = Component.translatable(KEY_PREFIX + "undo");
  private static final Tooltip UNDO_TOOLTIP = tooltip("undo");

  /** Darker texture behind the description pane, as YACL. */
  private static final Identifier MENU_LIST_BACKGROUND =
      Identifier.withDefaultNamespace("textures/gui/menu_list_background.png");

  /** Background and separator textures tile in squares of this size. */
  private static final int TEXTURE_SIZE = 32;

  private static final int TAB_HEADER_TEXTURE_SIZE = 16;

  private static final int SEPARATOR_THICKNESS = 2;
  private static final float VERTICAL_RADIANS = (float) Math.toRadians(90.0);

  /** The options list takes two of three columns; the right pane the third. */
  private static final int COLUMNS = 3;

  private static final int LIST_COLUMNS = 2;

  /** Pane padding is this fraction of the column width, as YACL. */
  private static final int PADDING_DIVISOR = 20;

  private static final int MAX_COLUMN_WIDTH = 400;
  private static final int BUTTON_HEIGHT = 20;
  private static final int BUTTON_ROW_GAP = 2;
  private static final int BUTTON_GAP = 4;

  private final @Nullable Screen parent;
  private final CyclingControl<SeasonWindow> season;
  private final TickBoxControl snowyLeaves;
  private final CyclingControl<SnowStyle> snowStyle;
  private final TickBoxControl decoratedTrees;
  private final IntSliderControl treePercent;
  private final TickBoxControl tinsel;
  private final TickBoxControl doorWreaths;
  private final TickBoxControl festiveChests;
  private final TickBoxControl coldColours;
  private final TickBoxControl frostedGlass;
  private final TickBoxControl snowyRoofs;
  private final TickBoxControl garlands;
  private final TickBoxControl warmLight;
  private final TickBoxControl christmasFood;
  private final TickBoxControl poinsettias;
  private final TickBoxControl northernLights;
  private final TickBoxControl santaSleigh;
  private final TickBoxControl christmasMenu;
  private final TickBoxControl snowGolems;
  private final TickBoxControl santaHats;
  private final TickBoxControl santaTrader;
  private final TickBoxControl reindeerGoats;
  private final TickBoxControl christmasSweaters;
  private final TickBoxControl monsterHats;
  private final TickBoxControl horseBells;
  private final TickBoxControl scarves;
  private final TickBoxControl sleighBells;
  private final CyclingControl<BellFrequency> bellFrequency;
  private final TickBoxControl musicBox;
  private final List<OptionControl<?>> controls = new ArrayList<>();

  private final SettingsList list;
  private final OptionDescriptionPanel description;
  private final Button cancelOrReset;
  private final Button undo;
  private final Button saveOrDone;
  private final TabManager tabManager =
      new TabManager(this::addRenderableWidget, this::removeWidget);
  private final CheerTab cheerTab = new CheerTab();
  private @Nullable MenuTabBar tabBar;
  private @Nullable ScreenRectangle descriptionArea;
  private @Nullable ScreenRectangle rightPane;

  public FestiveSeasonsSettingsScreen(@Nullable Screen parent) {
    super(Component.translatable(KEY_PREFIX + "title"));
    this.parent = parent;
    FestiveSeasonsSettings settings = FestiveSeasonsState.settings();
    FestiveSeasonsSettings defaults = FestiveSeasonsSettings.DEFAULTS;
    season =
        cycling(
            "season",
            List.of(SeasonWindow.values()),
            settings.seasonOrDefault(),
            defaults.seasonOrDefault());
    snowyLeaves = tickBox("snowy_leaves", settings.showsSnowyLeaves(), true);
    snowStyle =
        cycling(
            "snow_style",
            List.of(SnowStyle.values()),
            settings.snowStyleOrDefault(),
            defaults.snowStyleOrDefault());
    decoratedTrees = tickBox("decorated_trees", settings.showsDecoratedTrees(), true);
    treePercent =
        slider(
            "decorated_tree_percent",
            FestiveSeasonsSettings.MINIMUM_TREE_PERCENT,
            FestiveSeasonsSettings.MAXIMUM_TREE_PERCENT,
            settings.treePercent(),
            defaults.treePercent());
    tinsel = tickBox("tinsel", settings.showsTinsel(), defaults.showsTinsel());
    doorWreaths = tickBox("door_wreaths", settings.showsDoorWreaths(), true);
    festiveChests = tickBox("festive_chests", settings.showsFestiveChests(), true);
    coldColours = tickBox("cold_colours", settings.showsColdColours(), true);
    frostedGlass = tickBox("frosted_glass", settings.showsFrostedGlass(), true);
    snowyRoofs = tickBox("snowy_roofs", settings.showsSnowyRoofs(), true);
    garlands = tickBox("garlands", settings.showsGarlands(), true);
    warmLight = tickBox("warm_light", settings.showsWarmLight(), true);
    christmasFood = tickBox("christmas_food", settings.showsChristmasFood(), true);
    poinsettias = tickBox("poinsettias", settings.showsPoinsettias(), true);
    northernLights = tickBox("northern_lights", settings.showsNorthernLights(), true);
    santaSleigh = tickBox("santa_sleigh", settings.showsSantaSleigh(), true);
    christmasMenu = tickBox("christmas_menu", settings.showsChristmasMenu(), true);
    scarves = tickBox("scarves", settings.showsScarves(), true);
    snowGolems = tickBox("snow_golems", settings.showsSnowGolems(), true);
    santaHats = tickBox("santa_hats", settings.showsSantaHats(), true);
    santaTrader = tickBox("santa_trader", settings.showsSantaTrader(), true);
    reindeerGoats = tickBox("reindeer_goats", settings.showsReindeerGoats(), true);
    christmasSweaters = tickBox("christmas_sweaters", settings.showsChristmasSweaters(), true);
    monsterHats = tickBox("monster_hats", settings.showsMonsterHats(), true);
    horseBells = tickBox("horse_bells", settings.showsHorseBells(), true);
    sleighBells = tickBox("sleigh_bells", settings.playsSleighBells(), defaults.playsSleighBells());
    bellFrequency =
        cycling(
            "bell_frequency",
            List.of(BellFrequency.values()),
            settings.bellFrequencyOrDefault(),
            defaults.bellFrequencyOrDefault());
    musicBox = tickBox("music_box", settings.playsMusicBox(), true);

    description = new OptionDescriptionPanel(font, season);
    list = new SettingsList(minecraft, description::show);
    list.addGroup(group("season"), groupDescription("season"));
    addControl(season);
    list.addGroup(group("world"), groupDescription("world"));
    addControl(snowyLeaves);
    addControl(snowStyle);
    addControl(decoratedTrees);
    addControl(treePercent);
    addControl(tinsel);
    addControl(doorWreaths);
    addControl(festiveChests);
    addControl(coldColours);
    addControl(frostedGlass);
    addControl(snowyRoofs);
    addControl(garlands);
    addControl(warmLight);
    addControl(christmasFood);
    addControl(poinsettias);
    addControl(northernLights);
    addControl(santaSleigh);
    addControl(christmasMenu);
    list.addGroup(group("creatures"), groupDescription("creatures"));
    addControl(scarves);
    addControl(snowGolems);
    addControl(santaHats);
    addControl(santaTrader);
    addControl(monsterHats);
    addControl(christmasSweaters);
    addControl(reindeerGoats);
    addControl(horseBells);
    list.addGroup(group("sounds"), groupDescription("sounds"));
    addControl(sleighBells);
    addControl(bellFrequency);
    addControl(musicBox);

    cancelOrReset = Button.builder(CommonComponents.GUI_CANCEL, button -> cancelOrReset()).build();
    undo = Button.builder(UNDO, button -> undoAll()).tooltip(UNDO_TOOLTIP).build();
    saveOrDone = Button.builder(CommonComponents.GUI_DONE, button -> saveOrDone()).build();
    updateButtons();
  }

  @Override
  protected void init() {
    MenuTabBar bar = MenuTabBar.builder(tabManager, width).addTabs(cheerTab).build();
    tabBar = bar;
    addRenderableWidget(bar);
    bar.selectTab(0, false);
    repositionElements();
  }

  @Override
  protected void repositionElements() {
    if (tabBar == null) {
      return;
    }
    tabBar.arrangeElements(width);
    int top = tabBar.getRectangle().bottom();
    tabManager.setTabArea(new ScreenRectangle(0, top, width, height - top));
  }

  @Override
  public void onClose() {
    minecraft.gui.setScreen(parent);
  }

  /** Tab header texture above, menu background below, as vanilla tabbed screens. */
  @Override
  protected void extractMenuBackground(GuiGraphicsExtractor graphics) {
    int headerHeight = tabBar == null ? 0 : tabBar.getRectangle().bottom();
    graphics.blit(
        RenderPipelines.GUI_TEXTURED,
        CreateWorldScreen.TAB_HEADER_BACKGROUND,
        0,
        0,
        0.0F,
        0.0F,
        width,
        headerHeight,
        TAB_HEADER_TEXTURE_SIZE,
        TAB_HEADER_TEXTURE_SIZE);
    extractMenuBackground(graphics, 0, headerHeight, width, height - headerHeight);
  }

  /** Darker description pane with a separator along its left edge, as YACL. */
  @Override
  public void extractBackground(
      GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
    super.extractBackground(graphics, mouseX, mouseY, partialTick);
    if (rightPane == null) {
      return;
    }
    graphics.blit(
        RenderPipelines.GUI_TEXTURED,
        minecraft.level == null
            ? MENU_LIST_BACKGROUND
            : AbstractSelectionList.INWORLD_MENU_LIST_BACKGROUND,
        rightPane.left(),
        rightPane.top(),
        rightPane.right(),
        rightPane.bottom(),
        rightPane.width(),
        rightPane.height(),
        TEXTURE_SIZE,
        TEXTURE_SIZE);
    graphics.pose().pushMatrix();
    graphics.pose().translate(rightPane.left(), rightPane.top());
    graphics.pose().rotate(VERTICAL_RADIANS);
    graphics.blit(
        RenderPipelines.GUI_TEXTURED,
        minecraft.level == null ? FOOTER_SEPARATOR : INWORLD_FOOTER_SEPARATOR,
        0,
        0,
        0.0F,
        0.0F,
        rightPane.height(),
        SEPARATOR_THICKNESS,
        TEXTURE_SIZE,
        SEPARATOR_THICKNESS);
    graphics.pose().popMatrix();
  }

  @Override
  public void extractRenderState(
      GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
    super.extractRenderState(graphics, mouseX, mouseY, partialTick);
    if (descriptionArea != null) {
      description.extract(graphics, descriptionArea);
    }
  }

  private void addControl(OptionControl<?> control) {
    controls.add(control);
    list.addOption(control);
  }

  private TickBoxControl tickBox(String key, boolean initial, boolean defaultValue) {
    return new TickBoxControl(
        font,
        Component.translatable(KEY_PREFIX + key),
        Component.translatable(KEY_PREFIX + key + DESCRIPTION_SUFFIX),
        initial,
        defaultValue,
        value -> updateButtons());
  }

  private IntSliderControl slider(String key, int min, int max, int initial, int defaultValue) {
    return new IntSliderControl(
        font,
        Component.translatable(KEY_PREFIX + key),
        Component.translatable(KEY_PREFIX + key + DESCRIPTION_SUFFIX),
        min,
        max,
        initial,
        defaultValue,
        value -> updateButtons());
  }

  private <T extends Enum<T>> CyclingControl<T> cycling(
      String key, List<T> values, T initial, T defaultValue) {
    return new CyclingControl<>(
        font,
        Component.translatable(KEY_PREFIX + key),
        values,
        value -> valueText(key, value),
        value ->
            Component.translatable(KEY_PREFIX + key + "." + lowerName(value) + DESCRIPTION_SUFFIX),
        initial,
        defaultValue,
        value -> updateButtons());
  }

  private static Component valueText(String key, Enum<?> value) {
    return Component.translatable(KEY_PREFIX + key + "." + lowerName(value));
  }

  private static String lowerName(Enum<?> value) {
    return value.name().toLowerCase(Locale.ROOT);
  }

  private static Component group(String key) {
    return Component.translatable(KEY_PREFIX + "group." + key);
  }

  private static Component groupDescription(String key) {
    return Component.translatable(KEY_PREFIX + "group." + key + DESCRIPTION_SUFFIX);
  }

  private static Tooltip tooltip(String button) {
    return Tooltip.create(Component.translatable(KEY_PREFIX + button + TOOLTIP_SUFFIX));
  }

  private FestiveSeasonsSettings pendingSettings() {
    return new FestiveSeasonsSettings(
        FestiveSeasonsSettings.CURRENT_SCHEMA_VERSION,
        season.get(),
        snowyLeaves.get(),
        decoratedTrees.get(),
        treePercent.get(),
        doorWreaths.get(),
        scarves.get(),
        festiveChests.get(),
        coldColours.get(),
        sleighBells.get(),
        bellFrequency.get(),
        frostedGlass.get(),
        snowGolems.get(),
        santaHats.get(),
        snowyRoofs.get(),
        warmLight.get(),
        santaTrader.get(),
        garlands.get(),
        reindeerGoats.get(),
        christmasSweaters.get(),
        monsterHats.get(),
        horseBells.get(),
        christmasFood.get(),
        poinsettias.get(),
        northernLights.get(),
        santaSleigh.get(),
        christmasMenu.get(),
        musicBox.get(),
        tinsel.get(),
        snowStyle.get());
  }

  private boolean hasPendingChanges() {
    return controls.stream().anyMatch(OptionControl::isChanged);
  }

  /** Button labels follow YACL: Save Changes / Done, Cancel / Reset; Undo only with changes. */
  private void updateButtons() {
    boolean pending = hasPendingChanges();
    saveOrDone.setMessage(pending ? SAVE : CommonComponents.GUI_DONE);
    saveOrDone.setTooltip(pending ? SAVE_TOOLTIP : DONE_TOOLTIP);
    cancelOrReset.setMessage(pending ? CommonComponents.GUI_CANCEL : RESET_ALL);
    cancelOrReset.setTooltip(pending ? CANCEL_TOOLTIP : RESET_ALL_TOOLTIP);
    undo.active = pending;
  }

  private void saveOrDone() {
    if (!hasPendingChanges()) {
      onClose();
      return;
    }
    FestiveSeasonsState.update(pendingSettings());
    controls.forEach(OptionControl::markSaved);
    updateButtons();
  }

  private void cancelOrReset() {
    if (hasPendingChanges()) {
      onClose();
      return;
    }
    controls.forEach(OptionControl::resetQuietly);
    updateButtons();
  }

  private void undoAll() {
    controls.forEach(OptionControl::undo);
    updateButtons();
  }

  /**
   * The single category. Lays out YACL's columns: list on the left two thirds; on the right, the
   * description above Cancel/Reset + Undo, with Save/Done along the bottom.
   */
  private final class CheerTab implements Tab {
    private final FrameLayout bounds = new FrameLayout();

    @Override
    public Component getTabTitle() {
      return Component.translatable(KEY_PREFIX + "category.main");
    }

    @Override
    public Component getTabExtraNarration() {
      return Component.empty();
    }

    @Override
    public void visitChildren(Consumer<AbstractWidget> childrenConsumer) {
      childrenConsumer.accept(list);
      childrenConsumer.accept(cancelOrReset);
      childrenConsumer.accept(undo);
      childrenConsumer.accept(saveOrDone);
    }

    @Override
    public void doLayout(ScreenRectangle area) {
      bounds.setPosition(area.left(), area.top());
      bounds.setMinDimensions(area.width(), area.height());
      bounds.arrangeElements();
      int column = area.width() / COLUMNS;
      int padding = column / PADDING_DIVISOR;
      int paneWidth = Math.min(column, MAX_COLUMN_WIDTH) - padding * 2;
      int listWidth = column * LIST_COLUMNS;
      int paneCenter = listWidth + column / 2;
      int paneLeft = paneCenter - paneWidth / 2;

      list.updateSizeAndPosition(listWidth + 1, area.height(), area.left(), area.top());
      rightPane =
          new ScreenRectangle(
              area.left() + listWidth + 1, area.top(), area.width() - listWidth - 1, area.height());

      int saveY = area.bottom() - padding - BUTTON_HEIGHT;
      saveOrDone.setRectangle(paneWidth, BUTTON_HEIGHT, paneLeft, saveY);
      int halfWidth = paneWidth / 2 - BUTTON_GAP / 2;
      int topRowY = saveY - BUTTON_HEIGHT - BUTTON_ROW_GAP;
      cancelOrReset.setRectangle(halfWidth, BUTTON_HEIGHT, paneLeft, topRowY);
      undo.setRectangle(halfWidth, BUTTON_HEIGHT, paneLeft + halfWidth + BUTTON_GAP, topRowY);

      int descriptionTop = area.top() + padding;
      descriptionArea =
          new ScreenRectangle(
              paneLeft, descriptionTop, paneWidth, Math.max(0, topRowY - padding - descriptionTop));
    }

    @Override
    public Layout getLayout() {
      return bounds;
    }
  }
}

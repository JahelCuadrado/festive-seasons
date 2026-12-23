package com.einsteinmods.festiveseasons.client.config;

import com.einsteinmods.festiveseasons.client.FestiveSeasonsState;
import com.einsteinmods.festiveseasons.config.FestiveSeasonsSettings;
import com.einsteinmods.festiveseasons.core.HolidayChoice;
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
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import org.jspecify.annotations.Nullable;

/**
 * Settings of {@code config/festiveseasons.json}, built from vanilla widgets and laid out like a
 * YACL screen: a tab bar (General, Christmas, Halloween), the options list on the left two thirds,
 * and on the right a description of the hovered option above the Cancel/Reset, Undo and Save/Done
 * buttons. Copied from World Trim (no shared code): fix widget bugs in both.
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
  private final CyclingControl<HolidayChoice> season;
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
  private final TickBoxControl pumpkinFaces;
  private final TickBoxControl fenceCobwebs;
  private final TickBoxControl villagerCostumes;
  private final TickBoxControl mobCostumes;
  private final TickBoxControl spookyTrees;
  private final TickBoxControl witchFlight;
  private final TickBoxControl batFlocks;
  private final TickBoxControl nightSpirits;
  private final TickBoxControl coffinChests;
  private final TickBoxControl leafWreaths;
  private final TickBoxControl petCostumes;
  private final TickBoxControl bloodMoon;
  private final TickBoxControl reaperTrader;
  private final TickBoxControl paperGarlands;
  private final TickBoxControl watchingEyes;
  private final TickBoxControl halloweenMenu;
  private final TickBoxControl halloweenSounds;
  private final TickBoxControl sleighBells;
  private final List<OptionControl<?>> controls = new ArrayList<>();

  private final OptionDescriptionPanel description;
  private final Button cancelOrReset;
  private final Button undo;
  private final Button saveOrDone;
  private final TabManager tabManager =
      new TabManager(this::addRenderableWidget, this::removeWidget, this::describeFirst, tab -> {});
  private final List<SettingsTab> tabs;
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
            List.of(HolidayChoice.values()),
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
    pumpkinFaces = tickBox("pumpkin_faces", settings.showsPumpkinFaces(), true);
    fenceCobwebs = tickBox("fence_cobwebs", settings.showsFenceCobwebs(), true);
    villagerCostumes = tickBox("villager_costumes", settings.showsVillagerCostumes(), true);
    mobCostumes = tickBox("mob_costumes", settings.showsMobCostumes(), true);
    spookyTrees = tickBox("spooky_trees", settings.showsSpookyTrees(), true);
    witchFlight = tickBox("witch_flight", settings.showsWitchFlight(), true);
    batFlocks = tickBox("bat_flocks", settings.showsBatFlocks(), true);
    nightSpirits = tickBox("night_spirits", settings.showsNightSpirits(), true);
    coffinChests = tickBox("coffin_chests", settings.showsCoffinChests(), true);
    leafWreaths = tickBox("leaf_wreaths", settings.showsLeafWreaths(), true);
    petCostumes = tickBox("pet_costumes", settings.showsPetCostumes(), true);
    bloodMoon = tickBox("blood_moon", settings.showsBloodMoon(), true);
    reaperTrader = tickBox("reaper_trader", settings.showsReaperTrader(), true);
    paperGarlands = tickBox("paper_garlands", settings.showsPaperGarlands(), true);
    watchingEyes = tickBox("watching_eyes", settings.showsWatchingEyes(), true);
    halloweenMenu = tickBox("halloween_menu", settings.showsHalloweenMenu(), true);
    halloweenSounds = tickBox("halloween_sounds", settings.playsHalloweenSounds(), true);
    sleighBells = tickBox("sleigh_bells", settings.playsSleighBells(), true);

    description = new OptionDescriptionPanel(font, season);
    SettingsList general = new SettingsList(minecraft, description::show);
    addGroup(general, "season", season);
    addGroup(general, "trees", treePercent);
    SettingsList christmas = new SettingsList(minecraft, description::show);
    addGroup(christmas, "snow", snowyRoofs, snowyLeaves, snowStyle, frostedGlass, coldColours);
    addGroup(
        christmas,
        "homes",
        decoratedTrees,
        tinsel,
        garlands,
        doorWreaths,
        festiveChests,
        warmLight);
    addGroup(
        christmas,
        "creatures",
        santaHats,
        christmasSweaters,
        santaTrader,
        reindeerGoats,
        horseBells,
        snowGolems,
        scarves,
        monsterHats);
    addGroup(christmas, "food", christmasFood, poinsettias);
    addGroup(christmas, "sky", northernLights, santaSleigh, sleighBells, christmasMenu);
    SettingsList halloween = new SettingsList(minecraft, description::show);
    addGroup(
        halloween,
        "halloween_world",
        spookyTrees,
        pumpkinFaces,
        fenceCobwebs,
        coffinChests,
        leafWreaths,
        paperGarlands,
        villagerCostumes,
        reaperTrader,
        mobCostumes,
        petCostumes);
    addGroup(
        halloween,
        "halloween_night",
        bloodMoon,
        witchFlight,
        batFlocks,
        nightSpirits,
        watchingEyes,
        halloweenSounds,
        halloweenMenu);
    tabs =
        List.of(
            new SettingsTab("general", general, season),
            new SettingsTab("christmas", christmas, snowyRoofs),
            new SettingsTab("halloween", halloween, spookyTrees));

    cancelOrReset = Button.builder(CommonComponents.GUI_CANCEL, button -> cancelOrReset()).build();
    undo = Button.builder(UNDO, button -> undoAll()).tooltip(UNDO_TOOLTIP).build();
    saveOrDone = Button.builder(CommonComponents.GUI_DONE, button -> saveOrDone()).build();
    updateButtons();
  }

  @Override
  protected void init() {
    MenuTabBar bar =
        MenuTabBar.builder(tabManager, width).addTabs(tabs.toArray(Tab[]::new)).build();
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

  /** Ctrl+Tab and Ctrl+number change tab, as in vanilla's tabbed screens. */
  @Override
  public boolean keyPressed(KeyEvent event) {
    return (tabBar != null && tabBar.keyPressed(event)) || super.keyPressed(event);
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

  /** Adds the group {@code key} with its options to {@code list}, in the order shown. */
  private void addGroup(SettingsList list, String key, OptionControl<?>... options) {
    list.addGroup(group(key), groupDescription(key));
    for (OptionControl<?> option : options) {
      controls.add(option);
      list.addOption(option);
    }
  }

  /** A tab just opened: describe its first option, not one of the tab left behind. */
  private void describeFirst(Tab tab) {
    if (tab instanceof SettingsTab opened) {
      description.show(opened.first);
    }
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
        tinsel.get(),
        snowStyle.get(),
        pumpkinFaces.get(),
        fenceCobwebs.get(),
        villagerCostumes.get(),
        mobCostumes.get(),
        spookyTrees.get(),
        witchFlight.get(),
        batFlocks.get(),
        nightSpirits.get(),
        coffinChests.get(),
        leafWreaths.get(),
        petCostumes.get(),
        bloodMoon.get(),
        reaperTrader.get(),
        paperGarlands.get(),
        watchingEyes.get(),
        halloweenMenu.get(),
        halloweenSounds.get(),
        sleighBells.get());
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
   * One category with its own list; the buttons are shared and act on every tab. Lays out YACL's
   * columns: list on the left two thirds; on the right, the description above Cancel/Reset + Undo,
   * with Save/Done along the bottom.
   */
  private final class SettingsTab implements Tab {
    private final FrameLayout bounds = new FrameLayout();
    private final Component title;
    private final SettingsList list;
    private final DescribedOption first;

    private SettingsTab(String key, SettingsList list, DescribedOption first) {
      this.title = Component.translatable(KEY_PREFIX + "tab." + key);
      this.list = list;
      this.first = first;
    }

    @Override
    public Component getTabTitle() {
      return title;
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

/*
 * Decompiled with CFR 0.152.
 */
package ddlc.yuri.api.gui.click.atmosphere.config;

import ddlc.yuri.utils.render.glass.GlassWidgets;
import ddlc.yuri.utils.render.glass.LiquidGlass;
import ddlc.yuri.utils.render.glass.Shape;
import ddlc.yuri.api.config.Config;
import ddlc.yuri.api.config.ConfigManager;
import ddlc.yuri.api.config.GithubConfigFetcher;
import ddlc.yuri.api.font.CustomFontRenderer;
import ddlc.yuri.api.gui.click.atmosphere.AtmosphereDraw;
import ddlc.yuri.api.gui.click.atmosphere.AtmosphereLayout;
import ddlc.yuri.api.gui.click.atmosphere.AtmospherePalette;
import ddlc.yuri.api.gui.click.atmosphere.CategoryTab;
import ddlc.yuri.api.gui.click.atmosphere.config.ConfigButton;
import ddlc.yuri.api.gui.click.atmosphere.config.ConfigEntry;
import ddlc.yuri.api.gui.click.atmosphere.config.ConfigItem;
import ddlc.yuri.api.gui.click.atmosphere.config.ConfigTextField;
import ddlc.yuri.managers.impl.ColorManager;
import ddlc.yuri.utils.misc.Timer;
import java.awt.Color;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;

public class ConfigTab
extends CategoryTab {
    private static final int OPTION_SAVE = 0;
    private static final int OPTION_LOAD = 1;
    private static final int OPTION_DELETE = 2;
    private static final Color MENU_BG = new Color(12, 12, 14, 240);
    private static final Color DANGER = new Color(255, 90, 90);
    private static final double STATUS_MS = 1600.0;
    private static String currentConfig = "default";
    private static String statusConfig;
    private static String statusText;
    private static final Timer statusTimer;
    private final List<ConfigEntry> configs = new ArrayList<ConfigEntry>();
    private ConfigTextField newConfigName;
    private ConfigEntry selectedConfig;
    private ConfigItem menuTarget;
    private float menuX;
    private float menuY;
    private int menuHover = -1;
    private boolean confirmDelete;
    private float tabX;
    private float tabWidth;
    private float screenHeight = Float.MAX_VALUE;

    public ConfigTab() {
        super(null);
        this.refreshConfigs();
    }

    private void add(ConfigEntry configEntry) {
        this.configs.add(configEntry);
        this.rows.add(configEntry);
        if (this.getLayout() != null) {
            configEntry.setLayout(this.getLayout());
        }
    }

    public void refreshConfigs() {
        this.configs.clear();
        this.rows.clear();
        this.selectedConfig = null;
        this.closeMenu();
        ArrayList<String> arrayList = new ArrayList<String>();
        for (Config object : ConfigManager.getInstance().getElements()) {
            arrayList.add(object.getName());
        }
        arrayList.sort(String.CASE_INSENSITIVE_ORDER);
        for (String string : arrayList) {
            this.add(new ConfigItem(string, this));
        }
        this.newConfigName = new ConfigTextField("New config", this, this::createConfig);
        this.add(this.newConfigName);
        this.addRemoteConfigs();
    }

    private void addRemoteConfigs() {
        List<String> list2 = GithubConfigFetcher.getCachedConfigList();
        if (list2 != null) {
            this.appendRemote(list2);
            return;
        }
        GithubConfigFetcher.fetchConfigListAsync(list -> {
            Minecraft minecraft = Minecraft.getMinecraft();
            if (minecraft == null) {
                return;
            }
            minecraft.addScheduledTask(() -> this.appendRemote((List<String>)list));
        });
    }

    private void appendRemote(List<String> list) {
        if (list == null || list.isEmpty()) {
            return;
        }
        for (String string : list) {
            this.add(new ConfigButton("\u21b3 " + string, this, string2 -> new Thread(() -> {
                boolean bl = GithubConfigFetcher.downloadAndLoadConfig(string);
                if (bl) {
                    Minecraft.getMinecraft().addScheduledTask(() -> {
                        ConfigTab.setStatus(string, "loaded");
                        currentConfig = string;
                        this.refreshConfigs();
                    });
                }
            }, "github-config-download").start()));
        }
    }

    private void createConfig(String string) {
        String string2 = string.trim();
        if (string2.isEmpty()) {
            return;
        }
        Config config = ConfigManager.getInstance().findConfig(string2);
        this.save(config != null ? config.getName() : string2);
        this.refreshConfigs();
    }

    private void save(String string) {
        boolean bl = ConfigManager.getInstance().saveConfig(string);
        if (bl) {
            currentConfig = string;
        }
        ConfigTab.setStatus(string, bl ? "saved" : "save failed");
    }

    private void load(String string) {
        boolean bl = ConfigManager.getInstance().loadConfig(string);
        if (bl) {
            currentConfig = string;
        }
        ConfigTab.setStatus(string, bl ? "loaded" : "load failed");
    }

    private void delete(String string) {
        ConfigManager.getInstance().deleteConfig(string);
        if (string.equalsIgnoreCase(currentConfig)) {
            currentConfig = null;
        }
        this.refreshConfigs();
    }

    private static void setStatus(String string, String string2) {
        statusConfig = string;
        statusText = string2;
        statusTimer.reset();
    }

    public boolean isCurrent(String string) {
        return currentConfig != null && currentConfig.equalsIgnoreCase(string);
    }

    public String getStatus(String string) {
        if (statusConfig == null || !statusConfig.equalsIgnoreCase(string) || statusTimer.hasTimeElapsed(1600.0)) {
            return null;
        }
        return statusText;
    }

    public ConfigItem getMenuTarget() {
        return this.menuTarget;
    }

    public void openMenu(ConfigItem configItem, int n, int n2) {
        this.menuTarget = configItem;
        this.confirmDelete = false;
        this.menuHover = -1;
        AtmosphereLayout atmosphereLayout = this.getLayout();
        if (atmosphereLayout == null) {
            return;
        }
        float f = this.menuWidth();
        float f2 = this.menuHeight();
        this.menuX = Math.max(this.tabX + 1.0f, Math.min((float)n, this.tabX + this.tabWidth - f - 1.0f));
        this.menuY = Math.max(0.0f, Math.min((float)n2, this.screenHeight - f2 - 2.0f));
    }

    private void closeMenu() {
        this.menuTarget = null;
        this.confirmDelete = false;
        this.menuHover = -1;
    }

    private String optionLabel(int n) {
        switch (n) {
            case 0: {
                return "Save";
            }
            case 1: {
                return "Load";
            }
        }
        return this.confirmDelete ? "Click again to delete" : "Delete";
    }

    private float menuWidth() {
        AtmosphereLayout atmosphereLayout = this.getLayout();
        CustomFontRenderer customFontRenderer = atmosphereLayout.font();
        float f = customFontRenderer.getStringWidth("Click again to delete");
        if (this.menuTarget != null) {
            f = Math.max(f, (float)customFontRenderer.getStringWidth(this.menuTarget.getName()));
        }
        return Math.min(this.tabWidth - 2.0f, f + atmosphereLayout.padX * 2.0f);
    }

    private float menuHeight() {
        return this.getLayout().rowHeight * 4.0f;
    }

    private int menuOptionAt(int n, int n2) {
        AtmosphereLayout atmosphereLayout = this.getLayout();
        if ((float)n < this.menuX || (float)n >= this.menuX + this.menuWidth()) {
            return -1;
        }
        int n3 = (int)Math.floor(((float)n2 - this.menuY) / atmosphereLayout.rowHeight);
        return n3 >= 1 && n3 <= 3 ? n3 - 1 : -1;
    }

    private boolean insideMenu(int n, int n2) {
        return (float)n >= this.menuX && (float)n < this.menuX + this.menuWidth() && (float)n2 >= this.menuY && (float)n2 < this.menuY + this.menuHeight();
    }

    @Override
    public void applyLayout(AtmosphereLayout atmosphereLayout, float f, float f2) {
        super.applyLayout(atmosphereLayout, f, f2);
        this.tabX = f;
        this.tabWidth = atmosphereLayout.panelWidth;
        this.closeMenu();
    }

    @Override
    public void render(int n, int n2, float f, float f2, float f3) {
        this.screenHeight = f;
        boolean bl = this.menuTarget != null;
        super.render(bl ? -1 : n, bl ? -1 : n2, f, f2, f3);
        if (bl && f2 >= 1.0f) {
            this.renderMenu(n, n2, f3);
        }
    }

    private void renderMenu(int n, int n2, float f) {
        if (this.getLayout().glass) {
            this.renderGlassMenu(n, n2, f);
            return;
        }
        AtmosphereLayout atmosphereLayout = this.getLayout();
        CustomFontRenderer customFontRenderer = atmosphereLayout.font();
        int n3 = ColorManager.getColor().getRGB();
        float f2 = this.menuWidth();
        float f3 = this.menuX + f2;
        float f4 = this.menuY + this.menuHeight();
        this.menuHover = this.menuOptionAt(n, n2);
        AtmosphereDraw.fill(this.menuX, this.menuY, f3, f4, AtmospherePalette.argb(MENU_BG, f));
        AtmosphereDraw.fill(this.menuX, this.menuY, f3, this.menuY + atmosphereLayout.rowHeight, AtmospherePalette.argb(AtmospherePalette.HEADER, f));
        String string = AtmosphereDraw.truncate(customFontRenderer, this.menuTarget.getName(), f2 - atmosphereLayout.padX * 2.0f);
        customFontRenderer.drawString(string, this.menuX + atmosphereLayout.padX, AtmosphereDraw.labelY(customFontRenderer, this.menuY, atmosphereLayout.rowHeight), AtmospherePalette.fade(n3, f));
        float f5 = this.menuY + atmosphereLayout.rowHeight - atmosphereLayout.headerLineHeight;
        AtmosphereDraw.fill(this.menuX + 1.0f, f5, f3 - 1.0f, f5 + atmosphereLayout.headerLineHeight, AtmospherePalette.fade(n3, f));
        for (int i = 0; i < 3; ++i) {
            boolean bl;
            float f6 = this.menuY + atmosphereLayout.rowHeight * (float)(i + 1);
            boolean bl2 = bl = i == this.menuHover;
            if (bl) {
                AtmosphereDraw.fill(this.menuX, f6, f3, f6 + atmosphereLayout.rowHeight, AtmospherePalette.argb(AtmospherePalette.ROW_HOVER, f));
                AtmosphereDraw.fill(this.menuX, f6, this.menuX + atmosphereLayout.railWidth, f6 + atmosphereLayout.rowHeight, AtmospherePalette.fade(n3, f));
            }
            int n4 = i == 2 ? AtmospherePalette.argb(DANGER) : (bl ? AtmospherePalette.argb(AtmospherePalette.TEXT_TITLE) : AtmospherePalette.argb(AtmospherePalette.TEXT));
            String string2 = AtmosphereDraw.truncate(customFontRenderer, this.optionLabel(i), f2 - atmosphereLayout.padX * 2.0f);
            customFontRenderer.drawString(string2, this.menuX + atmosphereLayout.padX, AtmosphereDraw.labelY(customFontRenderer, f6, atmosphereLayout.rowHeight), AtmospherePalette.fade(n4, f));
        }
        AtmosphereDraw.outline(this.menuX, this.menuY, f3, f4, AtmospherePalette.argb(AtmospherePalette.BORDER, f));
    }

    /** lg-menu: glass card with a title, divider and pill-highlighted items (Delete in danger red). */
    private void renderGlassMenu(int mouseX, int mouseY, float alpha) {
        AtmosphereLayout l = this.getLayout();
        CustomFontRenderer font = l.font();
        float w = this.menuWidth();
        float h = this.menuHeight();
        float s = l.scale;
        this.menuHover = this.menuOptionAt(mouseX, mouseY);
        LiquidGlass.invalidate();
        LiquidGlass.surface(this.menuX, this.menuY, w, h, 12.0f * s, alpha);
        String title = AtmosphereDraw.truncate(font, this.menuTarget.getName(), w - l.padX * 2.0f);
        l.titleFont().drawString(title, this.menuX + l.padX - 3.0f * s, AtmosphereDraw.labelY(l.titleFont(), this.menuY, l.rowHeight), AtmospherePalette.argb(AtmospherePalette.TEXT_TITLE, alpha));
        LiquidGlass.shape(this.menuX + 6.0f * s, this.menuY + l.rowHeight - 0.5f * s, w - 12.0f * s, Math.max(0.5f, 0.75f * s), 0.0f, Shape.DIVIDER, alpha);
        for (int i = 0; i < 3; ++i) {
            float rowY = this.menuY + l.rowHeight * (float)(i + 1);
            boolean hovered = i == this.menuHover;
            float hv = GlassWidgets.hover("config-menu-" + i, hovered);
            if (hv > 0.01f) {
                LiquidGlass.shape(this.menuX + 3.0f * s, rowY + 1.0f * s, w - 6.0f * s, l.rowHeight - 2.0f * s, (l.rowHeight - 2.0f * s) / 2.0f, Shape.HOVER, alpha * hv);
            }
            int color = i == 2 ? LiquidGlass.DANGER : AtmospherePalette.argb(hovered ? AtmospherePalette.TEXT_TITLE : AtmospherePalette.TEXT);
            String label = AtmosphereDraw.truncate(font, this.optionLabel(i), w - l.padX * 2.0f);
            font.drawString(label, this.menuX + l.padX - 3.0f * s, AtmosphereDraw.labelY(font, rowY, l.rowHeight), AtmospherePalette.fade(color, alpha));
        }
    }

    @Override
    public void mouseClicked(int n, int n2, int n3) {
        if (this.menuTarget == null) {
            super.mouseClicked(n, n2, n3);
            return;
        }
        if (!this.insideMenu(n, n2)) {
            this.closeMenu();
            super.mouseClicked(n, n2, n3);
            return;
        }
        if (n3 != 0 && n3 != 1) {
            return;
        }
        String string = this.menuTarget.getName();
        switch (this.menuOptionAt(n, n2)) {
            case 0: {
                this.closeMenu();
                this.save(string);
                break;
            }
            case 1: {
                this.closeMenu();
                this.load(string);
                break;
            }
            case 2: {
                if (!this.confirmDelete) {
                    this.confirmDelete = true;
                    break;
                }
                this.closeMenu();
                this.delete(string);
            }
        }
    }

    @Override
    public void scrollBy(float f) {
        this.closeMenu();
        super.scrollBy(f);
    }

    @Override
    public boolean cancelInteraction() {
        if (this.menuTarget != null) {
            this.closeMenu();
            return true;
        }
        return super.cancelInteraction();
    }

    public List<ConfigEntry> getConfigs() {
        return new ArrayList<ConfigEntry>(this.configs);
    }

    public ConfigEntry getSelectedConfig() {
        return this.selectedConfig;
    }

    public void setSelectedConfig(ConfigEntry configEntry) {
        this.selectedConfig = configEntry;
    }

    static {
        statusTimer = new Timer();
    }
}


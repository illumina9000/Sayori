/*
 * Decompiled with CFR 0.152.
 */
package ddlc.yuri.api.gui.click.atmosphere;

import ddlc.yuri.Yuri;
import ddlc.yuri.api.font.CustomFontRenderer;
import ddlc.yuri.utils.render.glass.GlassWidgets;
import ddlc.yuri.utils.render.glass.LiquidGlass;
import ddlc.yuri.utils.render.glass.Shape;
import ddlc.yuri.api.gui.click.atmosphere.AtmosphereClickGui;
import ddlc.yuri.api.gui.click.atmosphere.AtmosphereDraw;
import ddlc.yuri.api.gui.click.atmosphere.AtmosphereLayout;
import ddlc.yuri.api.gui.click.atmosphere.AtmospherePalette;
import ddlc.yuri.api.gui.click.atmosphere.ColumnRow;
import ddlc.yuri.api.gui.click.atmosphere.ModuleEntry;
import ddlc.yuri.api.gui.click.atmosphere.PropertyEntry;
import ddlc.yuri.api.properties.Property;
import ddlc.yuri.api.properties.impl.DescriptorProperty;
import ddlc.yuri.api.properties.impl.ModeProperty;
import ddlc.yuri.api.properties.impl.MultiModeProperty;
import ddlc.yuri.api.properties.impl.NumberProperty;
import ddlc.yuri.managers.impl.ColorManager;
import ddlc.yuri.modules.Module;
import ddlc.yuri.modules.ModuleCategory;
import ddlc.yuri.modules.impl.render.ClickGUIModule;
import ddlc.yuri.utils.client.KeyUtil;
import ddlc.yuri.utils.misc.Timer;
import ddlc.yuri.utils.render.RenderUtils;
import ddlc.yuri.utils.render.ScaleUtils;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.client.Minecraft;
import org.lwjgl.input.Keyboard;
import org.lwjgl.opengl.GL11;

public class CategoryTab {
    private static final float SCROLL_EASE = 0.35f;
    private static final float SETTINGS_EASE = 0.3f;
    private final ModuleCategory category;
    protected final List<ColumnRow> rows = new ArrayList<ColumnRow>();
    private final Set<Property<?>> openModes = new HashSet();
    private final List<PropertyEntry> settingRows = new ArrayList<PropertyEntry>();
    private Property<?> editing;
    private Property<?> listening;
    private final Timer backSpace = new Timer();
    private AtmosphereLayout layout;
    private float x;
    private float y;
    private float width;
    private float boxHeight;
    private float contentHeight;
    private ModuleEntry openModule;
    private float settingsProgress;
    private float scroll;
    private float scrollTarget;
    private NumberProperty dragging;
    private float settingsTop;
    private float contentTop;
    private float viewBottom;

    public CategoryTab(ModuleCategory category) {
        this.category = category;
        this.rows.addAll(this.createRows());
    }

    protected List<ColumnRow> createRows() {
        if (this.category == null) {
            return Collections.emptyList();
        }
        ArrayList<ColumnRow> created = new ArrayList<ColumnRow>();
        for (Module module : Yuri.INSTANCE.getModuleManager().getModulesForCategory(this.category)) {
            created.add(new ModuleEntry(this, module));
        }
        return created;
    }

    public String getTitle() {
        return this.category == null ? "Configs" : this.category.getName();
    }

    public ModuleCategory getCategory() {
        return this.category;
    }

    protected AtmosphereLayout getLayout() {
        return this.layout;
    }

    public void applyLayout(AtmosphereLayout layout, float x, float y) {
        this.layout = layout;
        this.x = x;
        this.y = y;
        this.width = layout.panelWidth;
        for (ColumnRow row : this.rows) {
            row.setLayout(layout);
        }
    }

    private void buildSettingRows() {
        this.settingRows.clear();
        if (this.openModule == null) {
            this.openModes.clear();
            return;
        }
        List<Property> settings = (List)this.openModule.getModule().getElements();
        int previousDepth = 0;
        for (Property property : settings) {
            if (!property.isAvailable()) continue;
            PropertyEntry row = new PropertyEntry(property);
            row.setLayout(this.layout);
            row.setGapBefore(previousDepth > 0);
            row.setModeOpen(this.openModes.contains(property));
            row.setFocused(this.editing == property);
            row.setListening(this.listening == property);
            this.settingRows.add(row);
            previousDepth = 0;
            if (!CategoryTab.isMode(property) || !this.openModes.contains(property)) continue;
            previousDepth = 1;
            for (Enum<?> option : CategoryTab.options(property)) {
                PropertyEntry optionRow = new PropertyEntry(property, option, 1);
                optionRow.setLayout(this.layout);
                this.settingRows.add(optionRow);
            }
        }
        this.openModes.retainAll(settings);
        if (this.editing != null && !settings.contains(this.editing)) {
            this.editing = null;
        }
        if (this.listening != null && !settings.contains(this.listening)) {
            this.listening = null;
        }
    }

    private float settingsHeight() {
        float height = 0.0f;
        for (PropertyEntry row : this.settingRows) {
            height += (row.isGapBefore() ? this.layout.groupGap : 0.0f) + row.height();
        }
        return height;
    }

    private float sectionHeight(float rowsHeight, float progress) {
        float gap = this.layout.groupGap;
        return gap + 1.0f + gap + rowsHeight + gap * progress;
    }

    private float contentHeight(float progress) {
        float height = this.layout.headerHeight + (float)this.rows.size() * this.layout.rowHeight;
        if (this.openModule != null && !this.settingRows.isEmpty()) {
            height += this.sectionHeight(this.settingsHeight() * progress, progress);
        }
        return height;
    }

    private void measure(float screenHeight, float progress) {
        AtmosphereLayout l = this.layout;
        this.contentHeight = this.contentHeight(progress);
        float room = screenHeight - this.y - l.rowHeight - l.bottomPad;
        float viewport = Math.max(l.rowHeight, (float)Math.floor((room - l.headerHeight) / l.rowHeight) * l.rowHeight);
        this.boxHeight = Math.min(this.contentHeight, l.headerHeight + viewport);
    }

    public void render(int mouseX, int mouseY, float screenHeight, float progress, float alpha) {
        this.buildSettingRows();
        this.measure(screenHeight, this.settingsProgress);
        AtmosphereLayout l = this.layout;
        float height = this.boxHeight * progress;
        this.viewBottom = this.y + height;
        float header = Math.min(l.headerHeight, height);
        this.contentTop = this.y + header;
        if (height <= 0.0f) {
            return;
        }
        if (!l.glass) {
            this.renderClassic(mouseX, mouseY, header, alpha);
            return;
        }
        // colourless glass: "accent" for text is plain white; state is carried by switches and pills
        int accent = -1;
        LiquidGlass.surface(this.x, this.y, this.width, height + l.bottomPad * Math.min(1.0f, progress), l.radius, alpha);
        CustomFontRenderer title = l.titleFont();
        title.drawCenteredString(this.getTitle(), this.x + this.width / 2.0f, AtmosphereDraw.labelY(title, this.y, header) + 0.5f * l.scale, AtmospherePalette.argb(AtmospherePalette.TEXT_TITLE, alpha));
        if (height > header + 1.0f) {
            float lineY = this.y + header - l.headerLineHeight * 1.5f;
            LiquidGlass.shape(this.x + l.inset * 2.0f, lineY, this.width - l.inset * 4.0f, Math.max(0.5f, l.headerLineHeight * 0.75f), 0.0f, Shape.DIVIDER, alpha);
        }
        GL11.glEnable(3089);
        ScaleUtils.applyScissor(Minecraft.getMinecraft(), this.x, this.y + header, this.x + this.width, this.viewBottom);
        float cursor = this.y + header - this.scroll;
        for (ColumnRow row : this.rows) {
            boolean hovered = this.hovered(mouseX, mouseY, cursor, row.height());
            row.setLayoutY(cursor);
            this.renderRow(row, cursor, hovered, accent, alpha);
            if (hovered && CategoryTab.tooltips() && row.description() != null) {
                AtmosphereClickGui.toolTip = row.description();
            }
            cursor += row.height();
            if (row != this.openModule || this.settingRows.isEmpty()) continue;
            this.settingsTop = cursor;
            cursor = this.renderSettings(mouseX, mouseY, cursor, accent, alpha);
        }
        GL11.glDisable(3089);
        this.renderScrollbar(alpha);
    }

    private void renderRow(ColumnRow row, float rowY, boolean hovered, int accent, float alpha) {
        AtmosphereLayout l = this.layout;
        float rowHeight = row.height();
        float ix = this.x + l.inset;
        float iw = this.width - l.inset * 2.0f;
        if (row == this.openModule) {
            // the expanded module and its settings share one inset group
            float section = this.settingRows.isEmpty() ? 0.0f : this.sectionHeight(this.settingsHeight() * this.settingsProgress, this.settingsProgress);
            LiquidGlass.shape(ix, rowY + 0.5f * l.scale, iw, rowHeight + section - 1.0f * l.scale, Math.min(l.radius - l.inset, rowHeight / 2.0f), Shape.GROUP, alpha);
        } else {
            float hover = GlassWidgets.hover(row, hovered);
            if (hover > 0.01f) {
                LiquidGlass.shape(ix, rowY + 0.5f * l.scale, iw, rowHeight - 1.0f * l.scale, (rowHeight - 1.0f * l.scale) / 2.0f, Shape.HOVER, alpha * hover);
            }
        }
        row.render(this.x, rowY, this.width, hovered, accent, alpha);
    }

    private float renderSettings(int mouseX, int mouseY, float top, int accent, float alpha) {
        AtmosphereLayout l = this.layout;
        float shown = this.settingsHeight() * this.settingsProgress;
        float dividerTop = top + l.groupGap;
        float rowsTop = dividerTop + 1.0f + l.groupGap;
        float end = top + this.sectionHeight(shown, this.settingsProgress);
        if (shown <= 0.0f) {
            return end;
        }
        LiquidGlass.shape(this.x + l.padX, dividerTop, this.width - l.padX * 2.0f, Math.max(0.5f, 0.75f * l.scale), 0.0f, Shape.DIVIDER, alpha * this.settingsProgress);
        float cursor = rowsTop;
        for (PropertyEntry row : this.settingRows) {
            if (row.isGapBefore()) {
                cursor += l.groupGap;
            }
            if (cursor >= rowsTop + shown) {
                return end;
            }
            row.render(this.x, cursor, this.width, this.hovered(mouseX, mouseY, cursor, row.height()), accent, alpha * Math.min(1.0f, this.settingsProgress * 1.4f));
            cursor += row.height();
        }
        return end;
    }

    private void renderScrollbar(float alpha) {
        AtmosphereLayout l = this.layout;
        float top = this.y + Math.min(l.headerHeight, this.boxHeight) + l.inset;
        float viewport = this.viewBottom - l.inset - top;
        float max = this.maxScroll();
        if (viewport <= 2.0f || max <= 0.0f) {
            return;
        }
        float content = Math.max(viewport, this.contentHeight - l.headerHeight);
        float thumb = Math.max(14.0f * l.scale, viewport * (viewport / content));
        float travel = viewport - thumb;
        if (travel <= 0.0f) {
            return;
        }
        float bar = 2.5f * l.scale;
        float position = this.scroll / max * travel;
        LiquidGlass.shape(this.x + this.width - l.inset * 0.5f - bar, top + position, bar, thumb, bar / 2.0f, Shape.SCROLL_THUMB, alpha);
    }

    // ===================================================================== classic (pre-glass) look

    private void renderClassic(int mouseX, int mouseY, float header, float alpha) {
        AtmosphereLayout l = this.layout;
        int accent = ColorManager.getColor().getRGB();
        AtmosphereDraw.fill(this.x, this.y, this.x + this.width, this.viewBottom, AtmospherePalette.argb(AtmospherePalette.PANEL, alpha));
        AtmosphereDraw.fill(this.x, this.y, this.x + this.width, this.y + header, AtmospherePalette.argb(AtmospherePalette.HEADER, alpha));
        l.font().drawCenteredString(this.getTitle(), this.x + this.width / 2.0f, AtmosphereDraw.labelY(l.font(), this.y, header), AtmospherePalette.argb(AtmospherePalette.TEXT_TITLE, alpha));
        float lineY = this.y + header - l.headerLineHeight;
        AtmosphereDraw.fill(this.x + 1.0f, lineY, this.x + this.width - 1.0f, lineY + l.headerLineHeight, AtmospherePalette.fade(accent, alpha));
        GL11.glEnable(3089);
        ScaleUtils.applyScissor(Minecraft.getMinecraft(), this.x, this.y + header, this.x + this.width, this.viewBottom);
        float cursor = this.y + header - this.scroll;
        for (ColumnRow row : this.rows) {
            boolean hovered = this.hovered(mouseX, mouseY, cursor, row.height());
            row.setLayoutY(cursor);
            this.renderRowClassic(row, cursor, hovered, accent, alpha);
            if (hovered && CategoryTab.tooltips() && row.description() != null) {
                AtmosphereClickGui.toolTip = row.description();
            }
            cursor += row.height();
            if (row != this.openModule || this.settingRows.isEmpty()) continue;
            this.settingsTop = cursor;
            cursor = this.renderSettingsClassic(mouseX, mouseY, cursor, accent, alpha);
        }
        GL11.glDisable(3089);
        this.renderScrollbarClassic(alpha);
        AtmosphereDraw.outline(this.x, this.y, this.x + this.width, this.viewBottom, AtmospherePalette.argb(AtmospherePalette.BORDER, alpha));
    }

    private void renderRowClassic(ColumnRow row, float rowY, boolean hovered, int accent, float alpha) {
        AtmosphereLayout l = this.layout;
        float rowHeight = row.height();
        boolean active = row.isActive();
        if (active) {
            AtmosphereDraw.fadeRight(this.x, rowY, rowHeight, l.washWidth, AtmospherePalette.fade(AtmospherePalette.fade(accent, 0.22f), alpha), Math.max(2, Math.round(l.washWidth)));
        }
        if (hovered) {
            AtmosphereDraw.fill(this.x, rowY, this.x + this.width, rowY + rowHeight, AtmospherePalette.argb(AtmospherePalette.ROW_HOVER, alpha));
        }
        if (row == this.openModule) {
            AtmosphereDraw.fill(this.x, rowY, this.x + this.width, rowY + rowHeight, AtmospherePalette.argb(AtmospherePalette.ROW_OPEN, alpha));
            AtmosphereDraw.outline(this.x, rowY, this.x + this.width, rowY + rowHeight, AtmospherePalette.fade(accent, alpha));
        }
        AtmosphereDraw.fill(this.x, rowY, this.x + l.railWidth, rowY + rowHeight, active ? AtmospherePalette.fade(accent, alpha) : AtmospherePalette.argb(AtmospherePalette.ROW_RAIL_OFF, alpha));
        row.render(this.x, rowY, this.width, hovered, accent, alpha);
    }

    private float renderSettingsClassic(int mouseX, int mouseY, float top, int accent, float alpha) {
        AtmosphereLayout l = this.layout;
        float shown = this.settingsHeight() * this.settingsProgress;
        float dividerTop = top + l.groupGap;
        float rowsTop = dividerTop + 1.0f + l.groupGap;
        float end = top + this.sectionHeight(shown, this.settingsProgress);
        if (shown <= 0.0f) {
            return end;
        }
        AtmosphereDraw.fill(this.x + 1.0f, dividerTop, this.x + this.width - 1.0f, dividerTop + 1.0f, AtmospherePalette.argb(AtmospherePalette.DIVIDER, alpha));
        float cursor = rowsTop;
        for (PropertyEntry row : this.settingRows) {
            if (row.isGapBefore()) {
                cursor += l.groupGap;
            }
            if (cursor >= rowsTop + shown) {
                return end;
            }
            row.render(this.x, cursor, this.width, this.hovered(mouseX, mouseY, cursor, row.height()), accent, alpha);
            cursor += row.height();
        }
        return end;
    }

    private void renderScrollbarClassic(float alpha) {
        AtmosphereLayout l = this.layout;
        float top = this.y + Math.min(l.headerHeight, this.boxHeight);
        float viewport = this.viewBottom - top;
        if (viewport <= 2.0f) {
            return;
        }
        float x = this.x + this.width - 2.0f;
        AtmosphereDraw.fill(x, top + 1.0f, x + 1.0f, this.viewBottom - 1.0f, AtmospherePalette.argb(AtmospherePalette.TRACK, alpha));
        float max = this.maxScroll();
        if (max <= 0.0f) {
            return;
        }
        float content = Math.max(viewport, this.contentHeight - l.headerHeight);
        float thumb = Math.max(10.0f * l.scale, viewport * (viewport / content));
        float travel = viewport - thumb - 2.0f;
        if (travel <= 0.0f) {
            return;
        }
        float position = this.scroll / max * travel;
        AtmosphereDraw.fill(x, top + 1.0f + position, x + 1.0f, top + 1.0f + position + thumb, AtmospherePalette.argb(AtmospherePalette.SCROLLBAR, alpha));
    }

    public void update(int mouseX, int mouseY) {
        if (this.dragging != null) {
            this.applyDrag(mouseX);
        }
        float target = this.openModule == null || this.settingRows.isEmpty() ? 0.0f : 1.0f;
        this.settingsProgress += (target - this.settingsProgress) * 0.3f;
        if (Math.abs(target - this.settingsProgress) < 0.01f) {
            this.settingsProgress = target;
        }
        this.scrollTarget = Math.max(0.0f, Math.min(this.maxScroll(), this.scrollTarget));
        this.scroll += (this.scrollTarget - this.scroll) * 0.35f;
        if (Math.abs(this.scrollTarget - this.scroll) < 0.1f) {
            this.scroll = this.scrollTarget;
        }
        this.editBackSpace();
    }

    private void editBackSpace() {
        if (this.editing == null || !(this.editing.getValue() instanceof String)) {
            return;
        }
        String value = (String)this.editing.getValue();
        if (!Keyboard.isKeyDown(14) || value.isEmpty()) {
            return;
        }
        if (this.backSpace.hasTimeElapsed(100.0, true)) {
            ((Property)this.editing).setValue(value.substring(0, value.length() - 1));
        }
    }

    public void mouseClicked(int mouseX, int mouseY, int mouseButton) {
        if (this.dragging != null) {
            this.applyDrag(mouseX);
            return;
        }
        if (this.cancelBind()) {
            return;
        }
        if (!this.contains(mouseX, mouseY)) {
            return;
        }
        this.clickRow(mouseX, mouseY, mouseButton);
    }

    private void clickRow(int mouseX, int mouseY, int mouseButton) {
        if (this.openModule != null && !this.settingRows.isEmpty()) {
            for (PropertyEntry propertyEntry : this.settingRows) {
                if (!this.hovered(mouseX, mouseY, this.rowY(propertyEntry), propertyEntry.height())) continue;
                if (this.editing != propertyEntry.getProperty()) {
                    this.editing = null;
                }
                if (this.listening != propertyEntry.getProperty()) {
                    this.listening = null;
                }
                this.clickSetting(propertyEntry, mouseX, mouseButton);
                return;
            }
        }
        for (ColumnRow columnRow : this.rows) {
            if (!this.hovered(mouseX, mouseY, columnRow.layoutY(), columnRow.height())) continue;
            this.editing = null;
            this.listening = null;
            columnRow.mouseClicked(mouseX, mouseY, mouseButton);
            return;
        }
        this.editing = null;
        this.listening = null;
    }

    private void clickSetting(PropertyEntry row, int mouseX, int mouseButton) {
        Property<?> property = row.getProperty();
        if (row.isOption()) {
            if (mouseButton != 0) {
                return;
            }
            int index = CategoryTab.indexOfOption(property, row.getOption());
            if (index < 0) {
                return;
            }
            if (property instanceof ModeProperty) {
                ((ModeProperty)property).setValue(index);
                this.openModes.remove(property);
            } else if (property instanceof MultiModeProperty) {
                ((MultiModeProperty)property).setValue(index);
            }
            return;
        }
        if (property instanceof DescriptorProperty) {
            return;
        }
        Object value = property.getValue();
        if (value instanceof Boolean) {
            if (mouseButton == 0) {
                ((Property)property).setValue((Boolean)value == false);
            }
            return;
        }
        if (CategoryTab.isMode(property)) {
            if (mouseButton == 0 && !this.openModes.add(property)) {
                this.openModes.remove(property);
            }
            return;
        }
        if (property instanceof NumberProperty) {
            if (mouseButton != 0) {
                return;
            }
            this.dragging = (NumberProperty)property;
            this.applyDrag(mouseX);
            return;
        }
        if (value instanceof Integer) {
            if (this.listening == property) {
                ((Property)property).setValue(KeyUtil.mouseButtonToKeyCode(mouseButton));
                this.listening = null;
            } else if (mouseButton == 0 || mouseButton == 2) {
                this.listening = property;
            }
            return;
        }
        if (value instanceof String) {
            this.editing = this.editing == property ? null : property;
        }
    }

    private void applyDrag(int mouseX) {
        if (this.dragging == null) {
            return;
        }
        AtmosphereLayout l = this.layout;
        float left = PropertyEntry.trackLeft(l, this.x);
        float right = PropertyEntry.trackRight(l, this.x, this.width);
        float percent = Math.max(0.0f, Math.min(1.0f, ((float)mouseX - left) / Math.max(1.0f, right - left)));
        double span = this.dragging.getMax() - this.dragging.getMin();
        double raw = this.dragging.getMin() + span * (double)percent;
        this.dragging.setValue(RenderUtils.incValue(raw, this.dragging.getIncrement()));
    }

    public void mouseReleased(int state) {
        if (state == 0) {
            this.dragging = null;
        }
    }

    public void scrollBy(float amount) {
        this.scroll = this.scrollTarget = Math.max(0.0f, Math.min(this.maxScroll(), this.scrollTarget + amount));
    }

    private float maxScroll() {
        return Math.max(0.0f, this.contentHeight - this.boxHeight);
    }

    public boolean isHovered(int mouseX, int mouseY) {
        return this.contains(mouseX, mouseY);
    }

    public boolean cancelInteraction() {
        if (this.cancelBind()) {
            return true;
        }
        if (this.editing != null) {
            this.editing = null;
            return true;
        }
        if (this.listening != null) {
            this.listening = null;
            return true;
        }
        return false;
    }

    private boolean cancelBind() {
        for (ColumnRow row : this.rows) {
            if (!row.cancelInteraction()) continue;
            return true;
        }
        return false;
    }

    public void keyTyped(char typedChar, int keyCode) {
        if (this.editing != null && this.editing.getValue() instanceof String) {
            if (keyCode == 1 || keyCode == 28) {
                this.editing = null;
            } else if (!CategoryTab.isIgnoredKey(keyCode)) {
                ((Property)this.editing).setValue((String)this.editing.getValue() + typedChar);
            }
            return;
        }
        if (this.listening != null && this.listening.getValue() instanceof Integer) {
            ((Property)this.listening).setValue(CategoryTab.bindableKey(keyCode));
            this.listening = null;
            return;
        }
        for (ColumnRow row : this.rows) {
            ModuleEntry moduleRow;
            if (!(row instanceof ModuleEntry) || !(moduleRow = (ModuleEntry)row).isListeningForKey()) continue;
            moduleRow.setListeningForKey(false);
            moduleRow.getModule().setKey(CategoryTab.bindableKey(keyCode));
            return;
        }
        for (ColumnRow row : this.rows) {
            row.keyTyped(typedChar, keyCode);
        }
    }

    public void openModule(ModuleEntry row) {
        ModuleEntry next;
        this.openModule = next = this.openModule == row ? null : row;
        this.openModes.clear();
        this.editing = null;
        this.listening = null;
        this.settingsProgress = 0.0f;
        for (ColumnRow other : this.rows) {
            if (!(other instanceof ModuleEntry)) continue;
            ((ModuleEntry)other).setOpen(other == next);
        }
    }

    // for tabs whose rows change (Search): forget the expanded module once its row is gone
    protected void closeMissingModule() {
        if (this.openModule != null && !this.rows.contains(this.openModule)) {
            this.openModule(this.openModule);
        }
    }

    protected boolean isRowHovered(int mouseX, int mouseY, ColumnRow row) {
        return this.hovered(mouseX, mouseY, row.layoutY(), row.height());
    }

    private float rowY(PropertyEntry row) {
        AtmosphereLayout l = this.layout;
        float cursor = this.settingsTop + l.groupGap + 1.0f + l.groupGap;
        for (PropertyEntry other : this.settingRows) {
            if (other == row) {
                return cursor;
            }
            if (other.isGapBefore()) {
                cursor += l.groupGap;
            }
            cursor += other.height();
        }
        return cursor;
    }

    private boolean hovered(int mouseX, int mouseY, float rowY, float height) {
        int top = Math.round(rowY);
        int bottom = Math.round(rowY + height);
        int visibleTop = Math.round(this.contentTop);
        return (float)mouseX > this.x && (float)mouseX < this.x + this.width && mouseY >= top && mouseY < bottom && mouseY >= visibleTop && (float)mouseY < this.viewBottom;
    }

    private boolean contains(float mouseX, float mouseY) {
        return mouseX > this.x && mouseX < this.x + this.width && mouseY > this.y && mouseY < this.viewBottom;
    }

    private static boolean tooltips() {
        return ClickGUIModule.tooltips.getValue();
    }

    private static boolean isMode(Property<?> property) {
        return property instanceof ModeProperty || property instanceof MultiModeProperty;
    }

    private static Enum<?>[] options(Property<?> property) {
        return property instanceof ModeProperty ? ((ModeProperty)property).getValues() : ((MultiModeProperty)property).getValues();
    }

    private static int indexOfOption(Property<?> property, Enum<?> option) {
        Enum<?>[] values = CategoryTab.options(property);
        for (int i = 0; i < values.length; ++i) {
            if (!values[i].equals(option)) continue;
            return i;
        }
        return -1;
    }

    private static int bindableKey(int keyCode) {
        return KeyUtil.getBindableKey(keyCode);
    }

    private static boolean isIgnoredKey(int keyCode) {
        return keyCode == 14 || keyCode == 157 || keyCode == 29 || keyCode == 54 || keyCode == 42 || keyCode == 15 || keyCode == 58 || keyCode == 211 || keyCode == 199 || keyCode == 210 || keyCode == 200 || keyCode == 208 || keyCode == 205 || keyCode == 203 || keyCode == 56 || keyCode == 184;
    }
}


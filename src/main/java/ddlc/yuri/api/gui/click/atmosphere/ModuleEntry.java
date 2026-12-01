/*
 * Decompiled with CFR 0.152.
 */
package ddlc.yuri.api.gui.click.atmosphere;

import ddlc.yuri.api.font.CustomFontRenderer;
import ddlc.yuri.api.gui.click.atmosphere.AtmosphereDraw;
import ddlc.yuri.api.gui.click.atmosphere.AtmosphereLayout;
import ddlc.yuri.api.gui.click.atmosphere.AtmospherePalette;
import ddlc.yuri.api.gui.click.atmosphere.CategoryTab;
import ddlc.yuri.api.gui.click.atmosphere.ColumnRow;
import ddlc.yuri.modules.Module;
import ddlc.yuri.modules.impl.render.ClickGUIModule;
import ddlc.yuri.utils.client.KeyUtil;
import ddlc.yuri.utils.render.glass.GlassWidgets;
import ddlc.yuri.utils.render.glass.LiquidGlass;
import ddlc.yuri.utils.render.glass.Shape;
import org.lwjgl.input.Mouse;

public class ModuleEntry
implements ColumnRow {
    private final CategoryTab tab;
    private final Module module;
    private boolean open;
    private boolean listeningForKey;
    private float layoutY;
    private AtmosphereLayout layout;

    public ModuleEntry(CategoryTab tab, Module module) {
        this.tab = tab;
        this.module = module;
    }

    public Module getModule() {
        return this.module;
    }

    public boolean hasSettings() {
        return !this.module.getElements().isEmpty();
    }

    public boolean isOpen() {
        return this.open;
    }

    public void setOpen(boolean open) {
        this.open = open;
    }

    public boolean isListeningForKey() {
        return this.listeningForKey;
    }

    public void setListeningForKey(boolean listeningForKey) {
        this.listeningForKey = listeningForKey;
    }

    @Override
    public float layoutY() {
        return this.layoutY;
    }

    @Override
    public void setLayoutY(float layoutY) {
        this.layoutY = layoutY;
    }

    @Override
    public void setLayout(AtmosphereLayout layout) {
        this.layout = layout;
    }

    @Override
    public float height() {
        return this.layout.rowHeight;
    }

    @Override
    public boolean isActive() {
        return this.module.isEnabled();
    }

    @Override
    public String description() {
        String description = ddlc.yuri.modules.impl.render.YuriChatModule.displayDescription(this.module);
        return description == null || description.isEmpty() ? null : description;
    }

    @Override
    public boolean cancelInteraction() {
        if (!this.listeningForKey) {
            return false;
        }
        this.listeningForKey = false;
        return true;
    }

    @Override
    public void render(float panelX, float rowY, float width, boolean hovered, int accent, float alpha) {
        if (this.layout.glass) {
            this.renderGlass(panelX, rowY, width, hovered, alpha);
        } else {
            this.renderClassic(panelX, rowY, width, hovered, accent, alpha);
        }
    }

    private void renderClassic(float panelX, float rowY, float width, boolean hovered, int accent, float alpha) {
        boolean showBind;
        AtmosphereLayout l = this.layout;
        CustomFontRenderer font = l.font();
        String name = this.listeningForKey ? "..." : ddlc.yuri.modules.impl.render.YuriChatModule.displayName(this.module);
        String bind = this.bindText();
        float right = panelX + width - l.indicatorInset - l.indicatorWidth;
        boolean bl = showBind = bind != null && ClickGUIModule.keybinds.getValue() != false;
        if (showBind) {
            right -= Math.min((float)font.getStringWidth(bind), (width - 2.0f * l.padX) / 3.0f);
        }
        float textY = AtmosphereDraw.labelY(font, rowY, l.rowHeight);
        int nameColor = this.module.isEnabled() ? accent : AtmospherePalette.argb(AtmospherePalette.TEXT);
        font.drawString(AtmosphereDraw.truncate(font, name, Math.max(0.0f, right - panelX - l.padX)), panelX + l.padX, textY, AtmospherePalette.fade(nameColor, alpha));
        if (showBind) {
            AtmosphereDraw.value(font, bind, right, textY, AtmospherePalette.fade(AtmospherePalette.argb(AtmospherePalette.TEXT_VALUE), alpha));
        }
        if (this.hasSettings()) {
            AtmosphereDraw.triangleUp(panelX + width - l.indicatorInset - l.indicatorWidth / 2.0f, rowY + (l.rowHeight - l.indicatorHeight) / 2.0f, l.indicatorWidth, l.indicatorHeight, AtmospherePalette.fade(AtmospherePalette.argb(AtmospherePalette.INDICATOR), alpha));
        }
    }

    private void renderGlass(float panelX, float rowY, float width, boolean hovered, float alpha) {
        AtmosphereLayout l = this.layout;
        CustomFontRenderer font = l.font();
        String name = this.listeningForKey ? "Press a key..." : ddlc.yuri.modules.impl.render.YuriChatModule.displayName(this.module);
        String bind = this.bindText();
        boolean showBind = bind != null && ClickGUIModule.keybinds.getValue() != false;
        float switchH = l.switchHeight;
        float switchW = GlassWidgets.switchWidth(switchH);
        float switchX = panelX + width - l.padX - switchW + 2.0f * l.scale;
        float switchY = rowY + (l.rowHeight - switchH) / 2.0f;
        boolean held = hovered && Mouse.isButtonDown(0);
        GlassWidgets.toggle(this, switchX, switchY, switchH, this.module.isEnabled(), held, alpha);
        float right = switchX - 5.0f * l.scale;
        if (this.hasSettings()) {
            float size = 4.0f * l.scale;
            float cx = right - size / 2.0f;
            int chevron = AtmospherePalette.fade(AtmospherePalette.argb(this.open ? AtmospherePalette.TEXT_TITLE : AtmospherePalette.ROW_RAIL_OFF), alpha);
            if (this.open) {
                GlassWidgets.chevron(cx, rowY + l.rowHeight / 2.0f, size, true, chevron, 1.0f);
            } else {
                GlassWidgets.chevronRight(cx, rowY + l.rowHeight / 2.0f, size, chevron, 1.0f);
            }
            right -= size + 4.0f * l.scale;
        }
        CustomFontRenderer small = l.smallFont();
        // the module name has priority: the bind pill only gets the room the full name leaves over
        float nameRoom = right - panelX - l.padX;
        float spare = nameRoom - (float)font.getStringWidth(name) - 6.0f * l.scale - 10.0f * l.scale - 4.0f * l.scale;
        String shown = showBind ? ModuleEntry.shortKey(bind) : null;
        if (shown != null && (float)small.getStringWidth(shown) > spare) {
            shown = spare >= (float)small.getStringWidth("W...") ? AtmosphereDraw.truncate(small, shown, spare) : null;
        }
        if (shown != null && !shown.isEmpty()) {
            float pillW = small.getStringWidth(shown) + 10.0f * l.scale;
            float pillH = l.rowHeight - 6.0f * l.scale;
            float pillX = right - pillW;
            float pillY = rowY + (l.rowHeight - pillH) / 2.0f;
            LiquidGlass.shape(pillX, pillY, pillW, pillH, pillH / 2.0f, Shape.FIELD, alpha);
            small.drawString(shown, pillX + 5.0f * l.scale, AtmosphereDraw.labelY(small, rowY, l.rowHeight), AtmospherePalette.argb(AtmospherePalette.TEXT_VALUE, alpha));
            right = pillX - 4.0f * l.scale;
        }
        float textY = AtmosphereDraw.labelY(font, rowY, l.rowHeight);
        int nameColor = this.module.isEnabled() || hovered || this.listeningForKey ? AtmospherePalette.argb(AtmospherePalette.TEXT_TITLE) : AtmospherePalette.argb(AtmospherePalette.TEXT);
        font.drawString(AtmosphereDraw.truncate(font, name, Math.max(0.0f, right - panelX - l.padX)), panelX + l.padX, textY, AtmospherePalette.fade(nameColor, alpha));
    }

    /** Compact labels for long LWJGL key names so binds fit next to module names. */
    static String shortKey(String key) {
        if (key == null) {
            return null;
        }
        switch (key.toUpperCase()) {
            case "DIVIDE": return "Num /";
            case "MULTIPLY": return "Num *";
            case "SUBTRACT": return "Num -";
            case "ADD": return "Num +";
            case "DECIMAL": return "Num .";
            case "NUMPADENTER": return "Num Ent";
            case "PRIOR": return "PgUp";
            case "NEXT": return "PgDn";
            case "RSHIFT": return "RShift";
            case "LSHIFT": return "LShift";
            case "RCONTROL": return "RCtrl";
            case "LCONTROL": return "LCtrl";
            case "RMENU": return "RAlt";
            case "LMENU": return "LAlt";
            case "BACK": return "Bksp";
            case "RETURN": return "Enter";
            case "CAPITAL": return "Caps";
            case "SCROLL": return "ScrLk";
            case "INSERT": return "Ins";
            case "DELETE": return "Del";
            case "GRAVE": return "`";
        }
        if (key.toUpperCase().startsWith("NUMPAD") && key.length() == 7) {
            return "Num " + key.charAt(6);
        }
        if (key.startsWith("Mouse ") || key.startsWith("MOUSE")) {
            return key.replace("MOUSE", "M").replace("Mouse ", "M");
        }
        return key;
    }

    @Override
    public void mouseClicked(int mouseX, int mouseY, int mouseButton) {
        if (mouseButton == 0) {
            this.module.toggle();
        } else if (mouseButton == 1 && this.hasSettings()) {
            this.tab.openModule(this);
        } else if (mouseButton == 2 && this.hasSettings()) {
            this.listeningForKey = true;
        }
    }

    private String bindText() {
        if (this.listeningForKey) {
            return null;
        }
        int key = this.module.getKey();
        if (key == 0) {
            return null;
        }
        return KeyUtil.getKeyName(key);
    }
}


/*
 * Decompiled with CFR 0.152.
 */
package ddlc.yuri.api.gui.click.atmosphere.config;

import ddlc.yuri.utils.render.glass.LiquidGlass;
import ddlc.yuri.utils.render.glass.Shape;
import ddlc.yuri.api.font.CustomFontRenderer;
import ddlc.yuri.api.gui.click.atmosphere.AtmosphereDraw;
import ddlc.yuri.api.gui.click.atmosphere.AtmospherePalette;
import ddlc.yuri.api.gui.click.atmosphere.config.ConfigEntry;
import ddlc.yuri.api.gui.click.atmosphere.config.ConfigTab;
import ddlc.yuri.utils.misc.Timer;
import java.util.function.Consumer;
import org.lwjgl.input.Keyboard;

public class ConfigTextField
extends ConfigEntry {
    private final Timer backspace = new Timer();
    private final Consumer<String> onSubmit;
    private String value = "";
    private boolean focused;

    public ConfigTextField(String string, ConfigTab configTab, Consumer<String> consumer) {
        super(string, configTab);
        this.onSubmit = consumer;
    }

    public String getValue() {
        return this.value == null ? "" : this.value;
    }

    @Override
    public boolean isActive() {
        return this.focused;
    }

    @Override
    public boolean cancelInteraction() {
        if (!this.focused) {
            return false;
        }
        this.focused = false;
        return true;
    }

    @Override
    protected String label() {
        return this.focused ? "Name:" : "+ " + this.getName();
    }

    @Override
    public void render(float f, float f2, float f3, boolean bl, int n, float f4) {
        if (this.focused && this.layout.glass) {
            float s = this.layout.scale;
            float fh = this.height() - 3.0f * s;
            LiquidGlass.shape(f + this.layout.inset * 1.5f, f2 + 1.5f * s, f3 - this.layout.inset * 3.0f, fh, fh / 2.0f, Shape.FIELD_FOCUS, f4);
        }
        super.render(f, f2, f3, bl, n, f4);
        if (!this.focused) {
            return;
        }
        if (Keyboard.isKeyDown(14) && this.backspace.hasTimeElapsed(100.0, true) && !this.value.isEmpty()) {
            this.value = this.value.substring(0, this.value.length() - 1);
        }
        CustomFontRenderer customFontRenderer = this.layout.font();
        String string = System.currentTimeMillis() / 400L % 2L == 0L ? "|" : "";
        String string2 = this.value.isEmpty() ? "type, Enter to save" + string : this.value + string;
        int n2 = this.value.isEmpty() ? AtmospherePalette.argb(AtmospherePalette.ROW_RAIL_OFF) : AtmospherePalette.argb(AtmospherePalette.TEXT_VALUE);
        AtmosphereDraw.value(customFontRenderer, string2, f + f3 - this.layout.padX, AtmosphereDraw.labelY(customFontRenderer, f2, this.height()), AtmospherePalette.fade(n2, f4));
    }

    @Override
    public void mouseClicked(int n, int n2, int n3) {
        if (n3 != 0) {
            return;
        }
        this.focused = !this.focused;
    }

    @Override
    public void keyTyped(char c, int n) {
        if (!this.focused) {
            return;
        }
        if (n == 28) {
            this.focused = false;
            String string = this.getValue().trim();
            this.value = "";
            if (!string.isEmpty()) {
                this.onSubmit.accept(string);
            }
        } else if (n == 1) {
            this.focused = false;
        } else if (n != 14 && ConfigTextField.isFileNameChar(c)) {
            this.value = this.value + c;
        }
    }

    private static boolean isFileNameChar(char c) {
        return Character.isLetterOrDigit(c) || "-_. ()".indexOf(c) >= 0;
    }
}


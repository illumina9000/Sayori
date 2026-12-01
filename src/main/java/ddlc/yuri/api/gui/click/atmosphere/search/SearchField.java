package ddlc.yuri.api.gui.click.atmosphere.search;

import ddlc.yuri.api.font.CustomFontRenderer;
import ddlc.yuri.api.gui.click.atmosphere.AtmosphereDraw;
import ddlc.yuri.api.gui.click.atmosphere.AtmosphereLayout;
import ddlc.yuri.api.gui.click.atmosphere.AtmospherePalette;
import ddlc.yuri.api.gui.click.atmosphere.ColumnRow;
import ddlc.yuri.utils.render.glass.GlassWidgets;
import ddlc.yuri.utils.render.glass.LiquidGlass;
import ddlc.yuri.utils.render.glass.Shape;
import ddlc.yuri.utils.misc.Timer;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.util.ChatAllowedCharacters;
import org.lwjgl.input.Keyboard;

/** Text input at the top of the Search column. Left-click focuses, right-click clears. */
public class SearchField
implements ColumnRow {
    private static final String PLACEHOLDER = "Query something...";
    private static final int MAX_LENGTH = 32;
    private final Timer backspace = new Timer();
    private AtmosphereLayout layout;
    private float layoutY;
    private String value = "";
    private boolean focused;

    public String getValue() {
        return this.value;
    }

    public boolean isFocused() {
        return this.focused;
    }

    public void setFocused(boolean focused) {
        this.focused = focused;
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
        return this.focused;
    }

    @Override
    public String description() {
        return "Type at least " + SearchTab.MIN_QUERY + " characters of a module's name\nRight-click to clear";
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
    public void render(float panelX, float rowY, float width, boolean hovered, int accent, float alpha) {
        if (this.focused && Keyboard.isKeyDown(14) && !this.value.isEmpty() && this.backspace.hasTimeElapsed(100.0, true)) {
            this.value = this.value.substring(0, this.value.length() - 1);
        }
        CustomFontRenderer font = this.layout.font();
        if (this.layout.glass) {
            float s = this.layout.scale;
            float fh = this.height() - 3.0f * s;
            LiquidGlass.shape(panelX + this.layout.inset * 1.5f, rowY + 1.5f * s, width - this.layout.inset * 3.0f, fh, fh / 2.0f, this.focused ? Shape.FIELD_FOCUS : Shape.FIELD, alpha);
            GlassWidgets.searchGlyph(panelX + this.layout.inset * 1.5f + 7.0f * s, rowY + this.height() / 2.0f, 5.0f * s, AtmospherePalette.argb(AtmospherePalette.TEXT_VALUE, alpha));
        }
        float left = panelX + this.layout.padX + (this.layout.glass ? 6.0f * this.layout.scale : 0.0f);
        float room = Math.max(0.0f, panelX + width - this.layout.padX - left);
        float textY = AtmosphereDraw.labelY(font, rowY, this.height());
        String cursor = this.focused && System.currentTimeMillis() / 400L % 2L == 0L ? "|" : "";
        if (this.value.isEmpty()) {
            int color = AtmospherePalette.argb(this.focused || hovered ? AtmospherePalette.TEXT_VALUE : AtmospherePalette.ROW_RAIL_OFF);
            font.drawString(AtmosphereDraw.truncate(font, PLACEHOLDER, room), left, textY, AtmospherePalette.fade(color, alpha));
            if (!cursor.isEmpty()) {
                font.drawString(cursor, left - 1.0f, textY, AtmospherePalette.fade(accent, alpha));
            }
            return;
        }
        // keep the end of a long query (where the caret is) visible
        String shown = font.trimStringToWidth(this.value, (int)Math.max(0.0f, room - font.getStringWidth("|")), true);
        int color = this.focused ? AtmospherePalette.argb(AtmospherePalette.TEXT_TITLE) : AtmospherePalette.argb(AtmospherePalette.TEXT);
        font.drawString(shown + cursor, left, textY, AtmospherePalette.fade(color, alpha));
    }

    @Override
    public void mouseClicked(int mouseX, int mouseY, int mouseButton) {
        if (mouseButton == 0) {
            this.focused = true;
        } else if (mouseButton == 1) {
            this.value = "";
        }
    }

    @Override
    public void keyTyped(char typedChar, int keyCode) {
        if (!this.focused) {
            return;
        }
        boolean control = GuiScreen.isCtrlKeyDown();
        if (keyCode == 28 || keyCode == 156) {
            this.focused = false;
        } else if (keyCode == 14) {
            // plain backspace repeats from render(); ctrl+backspace wipes the query
            if (control) {
                this.value = "";
            }
        } else if (control && keyCode == 47) {
            this.append(GuiScreen.getClipboardString());
        } else if (!control && typedChar != '§' && ChatAllowedCharacters.isAllowedCharacter(typedChar)) {
            this.append(String.valueOf(typedChar));
        }
    }

    private void append(String text) {
        if (text == null) {
            return;
        }
        String cleaned = ChatAllowedCharacters.filterAllowedCharacters(text.replace("\n", " "));
        this.value = (this.value + cleaned).length() > MAX_LENGTH ? (this.value + cleaned).substring(0, MAX_LENGTH) : this.value + cleaned;
    }
}

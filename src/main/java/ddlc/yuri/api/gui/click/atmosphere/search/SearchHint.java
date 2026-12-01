package ddlc.yuri.api.gui.click.atmosphere.search;

import ddlc.yuri.api.font.CustomFontRenderer;
import ddlc.yuri.api.gui.click.atmosphere.AtmosphereDraw;
import ddlc.yuri.api.gui.click.atmosphere.AtmosphereLayout;
import ddlc.yuri.api.gui.click.atmosphere.AtmospherePalette;
import ddlc.yuri.api.gui.click.atmosphere.ColumnRow;

/** Non-interactive, dimmed line of text (e.g. "No modules found"). */
public class SearchHint
implements ColumnRow {
    private final String text;
    private AtmosphereLayout layout;
    private float layoutY;

    public SearchHint(String text) {
        this.text = text;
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
    public void render(float panelX, float rowY, float width, boolean hovered, int accent, float alpha) {
        CustomFontRenderer font = this.layout.font();
        String shown = AtmosphereDraw.truncate(font, this.text, Math.max(0.0f, width - 2.0f * this.layout.padX));
        font.drawString(shown, panelX + this.layout.padX, AtmosphereDraw.labelY(font, rowY, this.height()), AtmospherePalette.argb(AtmospherePalette.ROW_RAIL_OFF, alpha));
    }

    @Override
    public void mouseClicked(int mouseX, int mouseY, int mouseButton) {
    }
}

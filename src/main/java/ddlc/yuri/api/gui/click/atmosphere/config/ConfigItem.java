package ddlc.yuri.api.gui.click.atmosphere.config;

import ddlc.yuri.api.font.CustomFontRenderer;
import ddlc.yuri.api.gui.click.atmosphere.AtmosphereDraw;
import ddlc.yuri.api.gui.click.atmosphere.AtmospherePalette;

public class ConfigItem
extends ConfigEntry {
    public ConfigItem(String name, ConfigTab parent) {
        super(name, parent);
    }

    @Override
    public boolean isActive() {
        return this.parent.isCurrent(this.name) || this.parent.getMenuTarget() == this;
    }

    @Override
    public void render(float panelX, float rowY, float width, boolean hovered, int accent, float alpha) {
        CustomFontRenderer font = this.layout.font();
        float left = panelX + this.layout.padX;
        float right = panelX + width - this.layout.padX;
        float textY = AtmosphereDraw.labelY(font, rowY, this.height());
        String status = this.parent.getStatus(this.name);
        String tag = status != null ? status : (this.parent.isCurrent(this.name) ? "current" : null);
        float tagWidth = 0.0f;
        if (tag != null) {
            int tagColor = status != null ? accent : AtmospherePalette.argb(AtmospherePalette.TEXT_VALUE);
            AtmosphereDraw.value(font, tag, right, textY, AtmospherePalette.fade(tagColor, alpha));
            tagWidth = font.getStringWidth(tag) + this.layout.padX;
        }
        int color = this.isActive() ? accent : (hovered ? AtmospherePalette.argb(AtmospherePalette.TEXT_TITLE) : AtmospherePalette.argb(AtmospherePalette.TEXT));
        font.drawString(AtmosphereDraw.truncate(font, this.name, right - left - tagWidth), left, textY, AtmospherePalette.fade(color, alpha));
    }

    @Override
    public void mouseClicked(int mouseX, int mouseY, int mouseButton) {
        if (mouseButton != 0 && mouseButton != 1) {
            return;
        }
        this.parent.openMenu(this, mouseX, mouseY);
    }
}

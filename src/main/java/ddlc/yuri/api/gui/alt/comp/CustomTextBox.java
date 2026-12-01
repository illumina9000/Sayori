/*
 * Decompiled with CFR 0.152.
 */
package ddlc.yuri.api.gui.alt.comp;

import ddlc.yuri.utils.render.FontUtils;
import ddlc.yuri.modules.impl.render.ClickGUIModule;
import ddlc.yuri.utils.render.RoundedUtils;
import ddlc.yuri.utils.render.glass.LiquidGlass;
import ddlc.yuri.utils.render.glass.Shape;
import java.awt.Color;
import java.util.Arrays;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.util.ChatAllowedCharacters;
import org.lwjgl.opengl.GL11;

public class CustomTextBox
extends Gui {
    private static final Color FIELD_BACKGROUND = new Color(255, 255, 255, 10);
    private final int maxStringLength = 9999;
    private final Minecraft mc = Minecraft.getMinecraft();
    public int xPosition;
    public int yPosition;
    private int width;
    private int height;
    private String text = "";
    private String placeholder = "";
    private boolean masked = false;
    private boolean focused;
    private int cursorPosition = 0;
    private int selectionEnd = 0;
    private int scrollOffset = 0;

    public CustomTextBox(int x, int y, int w, int h) {
        this.xPosition = x;
        this.yPosition = y;
        this.width = w;
        this.height = h;
    }

    public void drawTextBox() {
        boolean empty;
        String text = this.masked ? this.mask(this.text) : this.text;
        if (ClickGUIModule.liquidGlass()) {
            LiquidGlass.shape(this.xPosition, this.yPosition, this.width, this.height, (float)this.height / 2.0f, this.focused ? Shape.FIELD_FOCUS : Shape.FIELD, 1.0f);
        } else {
            RoundedUtils.drawRoundedRect(this.xPosition, this.yPosition, this.width, this.height, 12.0f, FIELD_BACKGROUND);
        }
        if (this.focused && !ClickGUIModule.liquidGlass()) {
            RoundedUtils.drawRoundedRect(this.xPosition, (float)(this.yPosition + this.height) - 1.2f, this.width, 1.2f, 12.0f, FIELD_BACKGROUND.brighter().brighter());
        }
        String renderText = (empty = text.isEmpty()) ? this.placeholder : text;
        int color = empty ? (ClickGUIModule.liquidGlass() ? 0x99FFFFFF : 0x777777) : 0xFFFFFF;
        int textX = this.xPosition + (ClickGUIModule.liquidGlass() ? 9 : 6);
        int textY = (int)((float)this.yPosition + (float)this.height / 2.0f - (float)FontUtils.getFont("sf", 12).getHeight() / 2.0f);
        int availableWidth = this.width - 12;
        if (!empty) {
            String displayText = text;
            int totalWidth = FontUtils.getFont("sf", 12).getStringWidth(displayText);
            if (totalWidth > availableWidth) {
                String beforeCursor = text.substring(0, Math.min(this.cursorPosition, text.length()));
                int cursorX = FontUtils.getFont("sf", 12).getStringWidth(beforeCursor);
                if (cursorX > this.scrollOffset + availableWidth) {
                    this.scrollOffset = cursorX - availableWidth;
                } else if (cursorX < this.scrollOffset) {
                    this.scrollOffset = cursorX;
                }
                int startIdx = 0;
                for (int i = 0; i < text.length(); ++i) {
                    String sub = text.substring(0, i + 1);
                    int subWidth = FontUtils.getFont("sf", 12).getStringWidth(sub);
                    if (subWidth <= this.scrollOffset) continue;
                    startIdx = i;
                    break;
                }
                int endIdx = text.length();
                for (int i = startIdx; i < text.length(); ++i) {
                    String sub = text.substring(startIdx, i + 1);
                    int subWidth = FontUtils.getFont("sf", 12).getStringWidth(sub);
                    if (subWidth <= availableWidth) continue;
                    endIdx = i;
                    break;
                }
                displayText = text.substring(startIdx, endIdx);
                textX = this.xPosition + 6;
                int selectionStart = Math.min(this.cursorPosition, this.selectionEnd);
                int selectionEndPos = Math.max(this.cursorPosition, this.selectionEnd);
                if (this.focused && this.cursorPosition != this.selectionEnd) {
                    int startSelX = textX;
                    int endSelX = textX;
                    if (selectionStart >= startIdx && selectionStart <= endIdx) {
                        String beforeSel = text.substring(startIdx, selectionStart);
                        startSelX = textX + FontUtils.getFont("sf", 12).getStringWidth(beforeSel);
                    }
                    if (selectionEndPos >= startIdx && selectionEndPos <= endIdx) {
                        String beforeSelEnd = text.substring(startIdx, selectionEndPos);
                        endSelX = textX + FontUtils.getFont("sf", 12).getStringWidth(beforeSelEnd);
                    } else if (selectionEndPos > endIdx) {
                        endSelX = this.xPosition + this.width - 6;
                    }
                    if (startSelX < endSelX) {
                        this.enableScissor(this.xPosition + 1, this.yPosition + 1, this.width - 2, this.height - 2);
                        CustomTextBox.drawRect(startSelX, this.yPosition + 2, endSelX, this.yPosition + this.height - 2, new Color(77, 166, 255, 100).getRGB());
                        this.disableScissor();
                    }
                }
                this.enableScissor(this.xPosition + 1, this.yPosition + 1, this.width - 2, this.height - 2);
                boolean showCursor = this.focused && System.currentTimeMillis() / 500L % 2L == 0L;
                String cursorText = displayText + (showCursor ? "|" : "");
                FontUtils.getFont("sf", 12).drawString(cursorText, textX, textY, color);
                this.disableScissor();
            } else {
                if (this.focused && this.cursorPosition != this.selectionEnd) {
                    int start = Math.min(this.cursorPosition, this.selectionEnd);
                    int end = Math.max(this.cursorPosition, this.selectionEnd);
                    String beforeSelection = text.substring(0, start);
                    String selected = text.substring(start, end);
                    int startX = this.xPosition + 6 + FontUtils.getFont("sf", 12).getStringWidth(beforeSelection);
                    int endX = this.xPosition + 6 + FontUtils.getFont("sf", 12).getStringWidth(beforeSelection + selected);
                    CustomTextBox.drawRect(startX, this.yPosition + 2, endX, this.yPosition + this.height - 2, new Color(77, 166, 255, 100).getRGB());
                }
                boolean showCursor = this.focused && !empty && System.currentTimeMillis() / 500L % 2L == 0L;
                FontUtils.getFont("sf", 12).drawString(renderText + (showCursor ? "|" : ""), textX, textY, color);
            }
        } else {
            FontUtils.getFont("sf", 12).drawString(this.placeholder, textX, textY, color);
        }
    }

    private void enableScissor(int x, int y, int w, int h) {
        ScaledResolution sr = new ScaledResolution(this.mc);
        int scale = sr.getScaleFactor();
        GL11.glEnable(3089);
        GL11.glScissor(x * scale, (sr.getScaledHeight() - y - h) * scale, w * scale, h * scale);
    }

    private void disableScissor() {
        GL11.glDisable(3089);
    }

    public void mouseClicked(int mouseX, int mouseY, int mouseButton) {
        boolean bl = this.focused = mouseButton == 0 && mouseX >= this.xPosition && mouseX <= this.xPosition + this.width && mouseY >= this.yPosition && mouseY <= this.yPosition + this.height;
        if (this.focused) {
            String displayText = this.masked ? this.mask(this.text) : this.text;
            int clickX = mouseX - this.xPosition - 6;
            int totalWidth = FontUtils.getFont("sf", 12).getStringWidth(displayText);
            if (clickX >= totalWidth) {
                this.selectionEnd = this.cursorPosition = displayText.length();
            } else {
                for (int i = 0; i <= displayText.length(); ++i) {
                    String sub = displayText.substring(0, i);
                    int subWidth = FontUtils.getFont("sf", 12).getStringWidth(sub);
                    if (clickX > subWidth) continue;
                    this.selectionEnd = this.cursorPosition = i;
                    break;
                }
            }
            this.scrollOffset = 0;
        }
    }

    public void keyTyped(char typedChar, int keyCode) {
        if (!this.focused) {
            return;
        }
        if (GuiScreen.isCtrlKeyDown() && keyCode == 30) {
            this.cursorPosition = this.text.length();
            this.selectionEnd = 0;
            return;
        }
        if (GuiScreen.isCtrlKeyDown() && keyCode == 46) {
            String selectedText = this.getSelectedText();
            if (!selectedText.isEmpty()) {
                GuiScreen.setClipboardString(selectedText);
            }
            return;
        }
        if (GuiScreen.isCtrlKeyDown() && keyCode == 47) {
            String clipboard = GuiScreen.getClipboardString();
            if (clipboard != null && !clipboard.isEmpty()) {
                StringBuilder filtered = new StringBuilder();
                for (char c : clipboard.toCharArray()) {
                    if (!ChatAllowedCharacters.isAllowedCharacter(c)) continue;
                    filtered.append(c);
                }
                String pasteText = filtered.toString();
                if (!pasteText.isEmpty()) {
                    if (this.cursorPosition != this.selectionEnd) {
                        this.deleteSelectedText();
                    }
                    int insertPos = Math.min(this.cursorPosition, this.text.length());
                    this.text = this.text.substring(0, insertPos) + pasteText + this.text.substring(insertPos);
                    if (this.text.length() > 9999) {
                        this.text = this.text.substring(0, 9999);
                    }
                    this.selectionEnd = this.cursorPosition = Math.min(insertPos + pasteText.length(), this.text.length());
                }
            }
            return;
        }
        if (GuiScreen.isCtrlKeyDown() && keyCode == 45) {
            String selectedText = this.getSelectedText();
            if (!selectedText.isEmpty()) {
                GuiScreen.setClipboardString(selectedText);
                this.deleteSelectedText();
            }
            return;
        }
        if (keyCode == 14) {
            if (this.cursorPosition != this.selectionEnd) {
                this.deleteSelectedText();
            } else if (this.cursorPosition > 0) {
                this.text = this.text.substring(0, this.cursorPosition - 1) + this.text.substring(this.cursorPosition);
                --this.cursorPosition;
                this.selectionEnd = this.cursorPosition;
            }
            return;
        }
        if (keyCode == 211) {
            if (this.cursorPosition != this.selectionEnd) {
                this.deleteSelectedText();
            } else if (this.cursorPosition < this.text.length()) {
                this.text = this.text.substring(0, this.cursorPosition) + this.text.substring(this.cursorPosition + 1);
                this.selectionEnd = this.cursorPosition;
            }
            return;
        }
        if (keyCode == 203) {
            this.selectionEnd = GuiScreen.isShiftKeyDown() ? Math.max(0, this.selectionEnd - 1) : (this.cursorPosition = Math.max(0, this.cursorPosition - 1));
            return;
        }
        if (keyCode == 205) {
            this.selectionEnd = GuiScreen.isShiftKeyDown() ? Math.min(this.text.length(), this.selectionEnd + 1) : (this.cursorPosition = Math.min(this.text.length(), this.cursorPosition + 1));
            return;
        }
        if (keyCode == 199) {
            this.selectionEnd = GuiScreen.isShiftKeyDown() ? 0 : (this.cursorPosition = 0);
            return;
        }
        if (keyCode == 207) {
            this.selectionEnd = GuiScreen.isShiftKeyDown() ? this.text.length() : (this.cursorPosition = this.text.length());
            return;
        }
        if (keyCode == 28 || keyCode == 1) {
            this.focused = false;
            return;
        }
        if (typedChar >= ' ' && typedChar != '\u007f') {
            if (this.cursorPosition != this.selectionEnd) {
                this.deleteSelectedText();
            }
            if (this.text.length() < 9999) {
                int insertPos = Math.min(this.cursorPosition, this.text.length());
                this.text = this.text.substring(0, insertPos) + typedChar + this.text.substring(insertPos);
                this.selectionEnd = this.cursorPosition = insertPos + 1;
            }
        }
    }

    private void deleteSelectedText() {
        if (this.cursorPosition == this.selectionEnd) {
            return;
        }
        int start = Math.min(this.cursorPosition, this.selectionEnd);
        int end = Math.max(this.cursorPosition, this.selectionEnd);
        this.text = this.text.substring(0, start) + this.text.substring(end);
        this.selectionEnd = this.cursorPosition = start;
    }

    public String getSelectedText() {
        if (this.cursorPosition == this.selectionEnd) {
            return "";
        }
        int start = Math.min(this.cursorPosition, this.selectionEnd);
        int end = Math.max(this.cursorPosition, this.selectionEnd);
        return this.text.substring(start, end);
    }

    public String getText() {
        return this.text;
    }

    public void setText(String text) {
        this.text = text.length() > 9999 ? text.substring(0, 9999) : text;
        this.selectionEnd = this.cursorPosition = this.text.length();
        this.scrollOffset = 0;
    }

    public void setPlaceholder(String placeholder) {
        this.placeholder = placeholder;
    }

    public void setMasked(boolean masked) {
        this.masked = masked;
    }

    public boolean isMasked() {
        return this.masked;
    }

    private String mask(String value) {
        char[] chars = new char[value.length()];
        Arrays.fill(chars, '*');
        return new String(chars);
    }

    public boolean isFocused() {
        return this.focused;
    }

    public void setFocused(boolean focused) {
        this.focused = focused;
        if (!focused) {
            this.selectionEnd = this.cursorPosition = this.text.length();
            this.scrollOffset = 0;
        }
    }

    public int getWidth() {
        return this.width;
    }

    public void setWidth(int width) {
        this.width = width;
    }

    public int getHeight() {
        return this.height;
    }

    public void setHeight(int height) {
        this.height = height;
    }

    public void setCursorPositionEnd() {
        this.selectionEnd = this.cursorPosition = this.text.length();
        this.scrollOffset = 0;
    }

    public void setSelectionPos(int position) {
        this.selectionEnd = Math.max(0, Math.min(this.text.length(), position));
    }

    public void writeText(String textToWrite) {
        if (textToWrite == null || textToWrite.isEmpty()) {
            return;
        }
        StringBuilder filtered = new StringBuilder();
        for (char c : textToWrite.toCharArray()) {
            if (!ChatAllowedCharacters.isAllowedCharacter(c)) continue;
            filtered.append(c);
        }
        String filteredText = filtered.toString();
        if (filteredText.isEmpty()) {
            return;
        }
        if (this.cursorPosition != this.selectionEnd) {
            this.deleteSelectedText();
        }
        int insertPos = Math.min(this.cursorPosition, this.text.length());
        this.text = this.text.substring(0, insertPos) + filteredText + this.text.substring(insertPos);
        if (this.text.length() > 9999) {
            this.text = this.text.substring(0, 9999);
        }
        this.selectionEnd = this.cursorPosition = Math.min(insertPos + filteredText.length(), this.text.length());
        this.scrollOffset = 0;
    }

    public int getCursorPosition() {
        return this.cursorPosition;
    }

    public void setCursorPosition(int position) {
        this.cursorPosition = Math.max(0, Math.min(this.text.length(), position));
    }

    public int getSelectionEnd() {
        return this.selectionEnd;
    }

    public void setSelectionEnd(int position) {
        this.selectionEnd = Math.max(0, Math.min(this.text.length(), position));
    }
}


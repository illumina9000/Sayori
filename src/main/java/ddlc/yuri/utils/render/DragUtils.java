/*
 * Decompiled with CFR 0.152.
 */
package ddlc.yuri.utils.render;

import com.google.gson.JsonObject;
import ddlc.yuri.api.font.CustomFontRenderer;
import ddlc.yuri.utils.render.FontUtils;
import java.awt.Color;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.function.BiConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiChat;
import net.minecraft.client.gui.ScaledResolution;
import org.lwjgl.input.Mouse;

public class DragUtils {
    public static final Map<String, DraggableComponent> components = new HashMap<String, DraggableComponent>();
    public static final Map<String, JsonObject> pendingPositions = new HashMap<String, JsonObject>();
    private static String draggingComponent = null;
    private static double dragStartX;
    private static double dragStartY;
    private static final Minecraft mc;
    private static boolean prevLeftDown;
    private static boolean prevRightDown;
    private static boolean suppressDragUntilRelease;
    private static String contextTarget;
    private static String contextRender;
    private static float contextAlpha;
    private static double contextBoxX;
    private static double contextBoxY;
    private static final double CONTEXT_WIDTH = 60.0;
    private static final double CONTEXT_HEIGHT = 16.0;
    private static final double SNAP_THRESHOLD = 2.0;
    private static final double SNAP_PREVIEW = 26.0;
    private static double guideAlphaLineX;
    private static double guideAlphaLineY;
    private static double guideAlphaBR;
    private static double guideAlphaTC;
    private static double guideAlphaBC;
    private static float overlayAlpha;
    private static final int BG_MAX_ALPHA = 50;
    private static final Map<String, BiConsumer<Integer, Integer>> clickListeners;

    public static final double MIN_SCALE = 0.35;
    public static final double MAX_SCALE = 3.0;
    private static final double HANDLE = 7.0;
    private static String resizingComponent;
    private static double resizeAnchorX;
    private static double resizeAnchorY;
    private static String hoverComponent;
    private static float handleAlpha;
    private static final java.util.ArrayDeque<Boolean> scaleStack = new java.util.ArrayDeque<Boolean>();

    /**
     * Wrap a HUD element's drawing: everything drawn between begin/end is scaled by the element's
     * size around its top-left corner. Elements keep drawing at their natural size.
     */
    public static void begin(Object handle) {
        // Object so javassist-inserted calls (raw Map.get) resolve without a cast
        DraggableComponent component = handle instanceof DraggableComponent ? (DraggableComponent)handle : null;
        if (component == null || component.getScale() == 1.0) {
            scaleStack.push(Boolean.FALSE);
            return;
        }
        scaleStack.push(Boolean.TRUE);
        double s = component.getScale();
        net.minecraft.client.renderer.GlStateManager.pushMatrix();
        net.minecraft.client.renderer.GlStateManager.translate(component.getX(), component.getY(), 0.0);
        net.minecraft.client.renderer.GlStateManager.scale(s, s, 1.0);
        net.minecraft.client.renderer.GlStateManager.translate(-component.getX(), -component.getY(), 0.0);
    }

    public static void end() {
        Boolean pushed = scaleStack.isEmpty() ? Boolean.FALSE : scaleStack.pop();
        if (pushed.booleanValue()) {
            net.minecraft.client.renderer.GlStateManager.popMatrix();
        }
    }

    private static boolean overHandle(String key, DraggableComponent c, double mouseX, double mouseY) {
        double hx = DragUtils.getVisualX(key, c) + c.getVisualWidth();
        double hy = c.getY() + c.getVisualHeight();
        return mouseX >= hx - HANDLE && mouseX <= hx + 3.0 && mouseY >= hy - HANDLE && mouseY <= hy + 3.0;
    }

    /** Drawn after the chat screen (on top of the HUD): selection outline, resize handle, size %. */
    public static void drawHandles() {
        if (!(DragUtils.mc.currentScreen instanceof GuiChat)) {
            handleAlpha = 0.0f;
            return;
        }
        ScaledResolution sr = new ScaledResolution(mc);
        int mouseX = Mouse.getX() * sr.getScaledWidth() / DragUtils.mc.displayWidth;
        int mouseY = sr.getScaledHeight() - Mouse.getY() * sr.getScaledHeight() / DragUtils.mc.displayHeight - 1;
        String key = resizingComponent != null ? resizingComponent : (draggingComponent != null ? draggingComponent : DragUtils.findComponentAt(mouseX, mouseY));
        if (key != null) {
            hoverComponent = key;
        }
        handleAlpha += ((key != null ? 1.0f : 0.0f) - handleAlpha) * 0.3f;
        if (handleAlpha < 0.02f || hoverComponent == null) {
            return;
        }
        DraggableComponent c = components.get(hoverComponent);
        if (c == null || c.getVisualWidth() <= 1.0 && c.getVisualHeight() <= 1.0) {
            return;
        }
        float a = handleAlpha;
        float x = (float)DragUtils.getVisualX(hoverComponent, c);
        float y = (float)c.getY();
        float w = (float)c.getVisualWidth();
        float h = (float)c.getVisualHeight();
        boolean glass = ddlc.yuri.modules.impl.render.ClickGUIModule.liquidGlass();
        // selection outline
        ddlc.yuri.utils.render.glass.LiquidGlass.shape(x - 2.0f, y - 2.0f, w + 4.0f, h + 4.0f, glass ? 8.0f : 2.0f, new ddlc.yuri.utils.render.glass.Shape(0).inner(0, 0, 0, 0.0f).ring(ddlc.yuri.utils.render.glass.Shape.white(0.45f)), a);
        // corner handle: milky knob with a diagonal double arrow
        boolean active = resizingComponent != null || DragUtils.overHandle(hoverComponent, c, mouseX, mouseY);
        float r = active ? 6.5f : 5.5f;
        float cx = x + w;
        float cy = y + h;
        ddlc.yuri.utils.render.glass.LiquidGlass.shape(cx - r, cy - r, r * 2.0f, r * 2.0f, r, active ? ddlc.yuri.utils.render.glass.Shape.CONTROL_HOVER : ddlc.yuri.utils.render.glass.Shape.CONTROL, a);
        float d = r * 0.42f;
        float t = r * 0.28f;
        int ink = 0xFF111111;
        ddlc.yuri.utils.render.glass.GlassWidgets.lines(ink, a, 1.1f, new float[]{cx - d, cy - d, cx + d, cy + d});
        ddlc.yuri.utils.render.glass.GlassWidgets.lines(ink, a, 1.1f, new float[]{cx - d, cy - d + t, cx - d, cy - d, cx - d + t, cy - d});
        ddlc.yuri.utils.render.glass.GlassWidgets.lines(ink, a, 1.1f, new float[]{cx + d - t, cy + d, cx + d, cy + d, cx + d, cy + d - t});
        if (resizingComponent != null) {
            CustomFontRenderer font = FontUtils.getFont("sf", 16);
            if (font != null) {
                String label = Math.round(c.getScale() * 100.0) + "%";
                float lw = font.getStringWidth(label) + 10.0f;
                float lh = font.getHeight() + 5.0f;
                float lx = cx + r + 3.0f;
                float ly = cy - lh / 2.0f;
                if (lx + lw > sr.getScaledWidth()) {
                    lx = cx - r - 3.0f - lw;
                }
                ddlc.yuri.utils.render.glass.LiquidGlass.shape(lx, ly, lw, lh, lh / 2.0f, ddlc.yuri.utils.render.glass.Shape.CONTROL, a);
                font.drawString(label, lx + 5.0f, ly + 2.5f, 0xFF111111);
            }
        }
        net.minecraft.client.renderer.GlStateManager.color(1.0f, 1.0f, 1.0f, 1.0f);
    }

    public static void registerClickListener(String componentKey, BiConsumer<Integer, Integer> listener) {
        clickListeners.put(componentKey, listener);
    }

    public static void unregisterClickListener(String componentKey) {
        clickListeners.remove(componentKey);
    }

    public static void registerComponent(String key, DraggableComponent component) {
        components.put(key, component);
        JsonObject pending = pendingPositions.remove(key);
        if (pending != null) {
            component.load(pending);
        }
    }

    public static void update() {
        if (DragUtils.mc.currentScreen instanceof GuiChat) {
            DragUtils.handleDragging();
        } else {
            draggingComponent = null;
            contextTarget = null;
            contextRender = null;
            contextAlpha = 0.0f;
            prevLeftDown = Mouse.isButtonDown(0);
            prevRightDown = Mouse.isButtonDown(1);
        }
    }

    private static int fadedBgColor() {
        return new Color(0, 0, 0, (int)(50.0f * overlayAlpha)).getRGB();
    }

    public static void renderOverlay() {
        boolean inChat = DragUtils.mc.currentScreen instanceof GuiChat;
        float target = inChat && Mouse.isButtonDown(0) ? 1.0f : 0.0f;
        if (Math.abs(target - (overlayAlpha += (target - overlayAlpha) * 0.2f)) < 0.001f) {
            overlayAlpha = target;
        }
        if (overlayAlpha > 0.001f) {
            ScaledResolution sr = new ScaledResolution(mc);
            Gui.drawRect(0, 0, sr.getScaledWidth(), sr.getScaledHeight(), DragUtils.fadedBgColor());
        }
    }

    private static void handleDragging() {
        float targetAlpha;
        ScaledResolution sr = new ScaledResolution(mc);
        float overlayTarget = Mouse.isButtonDown(0) ? 1.0f : 0.0f;
        if (Math.abs(overlayTarget - (overlayAlpha += (overlayTarget - overlayAlpha) * 0.015f)) < 0.001f) {
            overlayAlpha = overlayTarget;
        }
        Gui.drawRect(0, 0, sr.getScaledWidth(), sr.getScaledHeight(), DragUtils.fadedBgColor());
        int mouseX = Mouse.getX() * sr.getScaledWidth() / DragUtils.mc.displayWidth;
        int mouseY = sr.getScaledHeight() - Mouse.getY() * sr.getScaledHeight() / DragUtils.mc.displayHeight - 1;
        boolean isLeftMouseDown = Mouse.isButtonDown(0);
        boolean isRightMouseDown = Mouse.isButtonDown(1);
        boolean leftClicked = isLeftMouseDown && !prevLeftDown;
        boolean rightClicked = isRightMouseDown && !prevRightDown;
        for (Map.Entry<String, DraggableComponent> entry : components.entrySet()) {
            DraggableComponent draggableComponent = entry.getValue();
            if (draggableComponent.getVisualWidth() <= 1.0 && draggableComponent.getVisualHeight() <= 1.0) continue;
            double x = draggableComponent.getX();
            double y = draggableComponent.getY();
            double width = draggableComponent.getVisualWidth();
            double height = draggableComponent.getVisualHeight();
            if (x > (double)sr.getScaledWidth()) {
                draggableComponent.setX((double)sr.getScaledWidth() - width);
            }
            if (!(y > (double)sr.getScaledHeight())) continue;
            draggableComponent.setY((double)sr.getScaledHeight() - height);
        }
        if (rightClicked) {
            String hit = DragUtils.findComponentAt(mouseX, mouseY);
            if (hit != null) {
                contextTarget = hit;
                contextBoxX = DragUtils.clamp(mouseX + 6, 4.0, (double)sr.getScaledWidth() - 60.0 - 4.0);
                contextBoxY = DragUtils.clamp(mouseY + 6, 4.0, (double)sr.getScaledHeight() - 32.0 - 4.0);
            } else {
                contextTarget = null;
            }
        }
        if (leftClicked && contextTarget != null) {
            if (DragUtils.isInsideContextBox(mouseX, mouseY)) {
                if ((double)mouseY < contextBoxY + 16.0) {
                    DragUtils.centerComponent(contextTarget, components.get(contextTarget), sr);
                } else {
                    components.get(contextTarget).setScale(1.0);
                }
                suppressDragUntilRelease = true;
            }
            contextTarget = null;
        }
        boolean onHandle = hoverComponent != null && components.get(hoverComponent) != null && DragUtils.overHandle(hoverComponent, components.get(hoverComponent), mouseX, mouseY);
        if (leftClicked && !suppressDragUntilRelease && contextTarget == null && !onHandle) {
            DragUtils.fireClickListeners(mouseX, mouseY);
        }
        if (resizingComponent != null) {
            DraggableComponent component = components.get(resizingComponent);
            if (isLeftMouseDown && component != null) {
                // project the cursor onto the element's diagonal: scale follows the corner
                double w = component.getWidth();
                double h = component.getHeight();
                double dx = (double)mouseX - resizeAnchorX;
                double dy = (double)mouseY - resizeAnchorY;
                double s = (dx * w + dy * h) / Math.max(1.0, w * w + h * h);
                if (Math.abs(s - 1.0) < 0.04) {
                    s = 1.0;
                }
                component.setScale(s);
            } else {
                resizingComponent = null;
            }
        } else if (leftClicked && !suppressDragUntilRelease && contextTarget == null && hoverComponent != null && components.get(hoverComponent) != null && DragUtils.overHandle(hoverComponent, components.get(hoverComponent), mouseX, mouseY)) {
            resizingComponent = hoverComponent;
            DraggableComponent component = components.get(hoverComponent);
            resizeAnchorX = DragUtils.getVisualX(hoverComponent, component);
            resizeAnchorY = component.getY();
        }
        if (resizingComponent != null) {
            // resizing owns the mouse this frame
        } else if (draggingComponent != null) {
            if (isLeftMouseDown) {
                DraggableComponent component = components.get(draggingComponent);
                double rawX = (double)mouseX - dragStartX;
                double rawY = (double)mouseY - dragStartY;
                DragUtils.applyClamping(draggingComponent, component, rawX, rawY, sr);
            } else {
                draggingComponent = null;
            }
        } else if (isLeftMouseDown && !suppressDragUntilRelease) {
            ArrayList<Map.Entry<String, DraggableComponent>> reversed = new ArrayList<Map.Entry<String, DraggableComponent>>(components.entrySet());
            Collections.reverse(reversed);
            for (Map.Entry entry : reversed) {
                DraggableComponent component = (DraggableComponent)entry.getValue();
                if (component.getVisualWidth() <= 1.0 && component.getVisualHeight() <= 1.0) continue;
                double x = DragUtils.getVisualX((String)entry.getKey(), component);
                double y = component.getY();
                double width = component.getVisualWidth();
                double height = component.getVisualHeight();
                if (!((double)mouseX >= x - 2.0) || !((double)mouseX <= x + width + 2.0) || !((double)mouseY >= y - 2.0) || !((double)mouseY <= y + height + 2.0)) continue;
                draggingComponent = (String)entry.getKey();
                dragStartX = (double)mouseX - component.getX();
                dragStartY = (double)mouseY - component.getY();
                break;
            }
        }
        if (!isLeftMouseDown) {
            suppressDragUntilRelease = false;
        }
        if (draggingComponent == null) {
            DragUtils.decayGuides();
            DragUtils.drawGuides(sr);
        }
        if (contextTarget != null) {
            contextRender = contextTarget;
        }
        if ((contextAlpha += ((targetAlpha = contextTarget != null ? 1.0f : 0.0f) - contextAlpha) * 0.25f) > 0.01f && contextRender != null) {
            DragUtils.drawContextBox(sr, contextAlpha);
        }
        prevLeftDown = isLeftMouseDown;
        prevRightDown = isRightMouseDown;
    }

    private static void fireClickListeners(int mouseX, int mouseY) {
        for (Map.Entry<String, BiConsumer<Integer, Integer>> entry : clickListeners.entrySet()) {
            DraggableComponent comp = components.get(entry.getKey());
            if (comp == null || comp.getVisualWidth() <= 1.0 || comp.getVisualHeight() <= 1.0) continue;
            double cx = DragUtils.getVisualX(entry.getKey(), comp);
            double cy = comp.getY();
            if (!((double)mouseX >= cx) || !((double)mouseX <= cx + comp.getVisualWidth()) || !((double)mouseY >= cy) || !((double)mouseY <= cy + comp.getVisualHeight())) continue;
            int relX = (int)(((double)mouseX - cx) / comp.getScale());
            int relY = (int)(((double)mouseY - cy) / comp.getScale());
            entry.getValue().accept(relX, relY);
        }
    }

    private static String findComponentAt(double mouseX, double mouseY) {
        ArrayList<Map.Entry<String, DraggableComponent>> reversed = new ArrayList<Map.Entry<String, DraggableComponent>>(components.entrySet());
        Collections.reverse(reversed);
        for (Map.Entry entry : reversed) {
            DraggableComponent component = (DraggableComponent)entry.getValue();
            if (component.getVisualWidth() <= 1.0 && component.getVisualHeight() <= 1.0) continue;
            double x = DragUtils.getVisualX((String)entry.getKey(), component);
            double y = component.getY();
            double width = component.getVisualWidth();
            double height = component.getVisualHeight();
            if (!(mouseX >= x - 2.0) || !(mouseX <= x + width + 2.0) || !(mouseY >= y - 2.0) || !(mouseY <= y + height + 2.0)) continue;
            return (String)entry.getKey();
        }
        return null;
    }

    private static boolean isInsideContextBox(double mouseX, double mouseY) {
        return mouseX >= contextBoxX && mouseX <= contextBoxX + 60.0 && mouseY >= contextBoxY && mouseY <= contextBoxY + 32.0;
    }

    private static double toVisualX(String key, double storedX, double width) {
        return "Arraylist".equals(key) ? storedX - width : storedX;
    }

    private static double fromVisualX(String key, double visualX, double width) {
        return "Arraylist".equals(key) ? visualX + width : visualX;
    }

    private static double getVisualX(String key, DraggableComponent component) {
        return DragUtils.toVisualX(key, component.getX(), component.getVisualWidth());
    }

    private static void centerComponent(String key, DraggableComponent component, ScaledResolution sr) {
        double width = component.getVisualWidth();
        double height = component.getVisualHeight();
        double centerVisualX = ((double)sr.getScaledWidth() - width) / 2.0;
        double centerVisualY = ((double)sr.getScaledHeight() - height) / 2.0;
        component.setX(DragUtils.fromVisualX(key, centerVisualX, width));
        component.setY(centerVisualY);
    }

    private static void applyClamping(String key, DraggableComponent component, double rawX, double rawY, ScaledResolution sr) {
        double width = component.getVisualWidth();
        double height = component.getVisualHeight();
        double visualX = DragUtils.toVisualX(key, rawX, width);
        double visualY = rawY;
        double screenWidth = sr.getScaledWidth();
        double screenHeight = sr.getScaledHeight();
        double centerLineX = screenWidth / 2.0;
        double centerLineY = screenHeight / 2.0;
        double centerDistanceX = DragUtils.nearestCenterDistance(visualX, width, centerLineX);
        double centerDistanceY = DragUtils.nearestCenterDistance(visualY, height, centerLineY);
        guideAlphaLineX += (DragUtils.proximity(centerDistanceX) - guideAlphaLineX) * 0.3;
        guideAlphaLineY += (DragUtils.proximity(centerDistanceY) - guideAlphaLineY) * 0.3;
        guideAlphaBR *= 0.7;
        guideAlphaTC *= 0.7;
        guideAlphaBC *= 0.7;
        double finalVisualX = DragUtils.snapAxis(visualX, width, screenWidth, centerLineX);
        double finalVisualY = DragUtils.snapAxis(visualY, height, screenHeight, centerLineY);
        component.setX(DragUtils.fromVisualX(key, finalVisualX, width));
        component.setY(finalVisualY);
        DragUtils.drawGuides(sr);
    }

    private static double snapAxis(double position, double size, double screenSize, double centerLine) {
        double[] snapPositions = new double[]{0.0, screenSize - size, centerLine, centerLine - size / 2.0, centerLine - size};
        double closest = position;
        double closestDistance = 2.0;
        for (double snapPosition : snapPositions) {
            double distance = Math.abs(position - snapPosition);
            if (!(distance <= closestDistance)) continue;
            closest = snapPosition;
            closestDistance = distance;
        }
        return closest;
    }

    private static double nearestCenterDistance(double position, double size, double centerLine) {
        return Math.min(Math.abs(position - centerLine), Math.min(Math.abs(position + size / 2.0 - centerLine), Math.abs(position + size - centerLine)));
    }

    private static double proximity(double distance) {
        if (distance >= 26.0) {
            return 0.0;
        }
        return 1.0 - distance / 26.0;
    }

    private static void decayGuides() {
        guideAlphaLineX *= 0.8;
        guideAlphaLineY *= 0.8;
        guideAlphaBR *= 0.8;
        guideAlphaTC *= 0.8;
        guideAlphaBC *= 0.8;
    }

    private static void drawGuides(ScaledResolution sr) {
        int w = sr.getScaledWidth();
        int h = sr.getScaledHeight();
        if (guideAlphaLineX > 0.01) {
            int cx = w / 2;
            Gui.drawRect(cx, 0, cx + 1, h, new Color(200, 200, 210, (int)(guideAlphaLineX * 70.0)).getRGB());
        }
        if (guideAlphaLineY > 0.01) {
            int cy = h / 2;
            Gui.drawRect(0, cy, w, cy + 1, new Color(200, 200, 210, (int)(guideAlphaLineY * 70.0)).getRGB());
        }
        DragUtils.drawCornerMarker(guideAlphaBR, w, h, w, h);
        DragUtils.drawCornerMarker(guideAlphaTC, w / 2, 0, w, h);
        DragUtils.drawCornerMarker(guideAlphaBC, w / 2, h, w, h);
    }

    private static void drawCornerMarker(double strength, int px, int py, int w, int h) {
        if (strength <= 0.01) {
            return;
        }
        int alpha = (int)(strength * 90.0);
        int color = new Color(200, 200, 210, alpha).getRGB();
        int size = 5;
        Gui.drawRect(Math.max(0, px - size), Math.max(0, py - 1), Math.min(w, px + size), Math.min(h, py + 1), color);
        Gui.drawRect(Math.max(0, px - 1), Math.max(0, py - size), Math.min(w, px + 1), Math.min(h, py + size), color);
    }

    private static double clamp(double val, double min, double max) {
        return Math.max(min, Math.min(max, val));
    }

    private static void drawContextBox(ScaledResolution sr, float alpha) {
        int left = (int)contextBoxX;
        int top = (int)contextBoxY;
        int right = (int)(contextBoxX + 60.0);
        int bottom = (int)(contextBoxY + 32.0);
        Gui.drawRect(left, top, right, bottom, new Color(68, 68, 68, (int)(alpha * 255.0f)).getRGB());
        Gui.drawRect(left + 1, top + 1, right - 1, bottom - 1, new Color(28, 28, 28, (int)(alpha * 235.0f)).getRGB());
        CustomFontRenderer font = FontUtils.getScaledFont("sf", 18, (float)sr.getScaleFactor() / 2.0f);
        if (font == null) {
            return;
        }
        String label = "Center";
        float textWidth = font.getStringWidth(label);
        float textHeight = font.getHeight();
        float textX = (float)(contextBoxX + (60.0 - (double)textWidth) / 2.0);
        float textY = (float)(contextBoxY + (16.0 - (double)textHeight) / 2.0);
        font.drawString(label, textX, textY, new Color(196, 199, 199, (int)(alpha * 255.0f)).getRGB());
        String reset = "Reset size";
        float resetX = (float)(contextBoxX + (60.0 - (double)font.getStringWidth(reset)) / 2.0);
        Gui.drawRect(left + 4, top + 16, right - 4, top + 17, new Color(255, 255, 255, (int)(alpha * 30.0f)).getRGB());
        font.drawString(reset, resetX, textY + 16.0f, new Color(196, 199, 199, (int)(alpha * 255.0f)).getRGB());
    }

    static {
        mc = Minecraft.getMinecraft();
        prevLeftDown = false;
        prevRightDown = false;
        suppressDragUntilRelease = false;
        contextTarget = null;
        contextRender = null;
        contextAlpha = 0.0f;
        guideAlphaLineX = 0.0;
        guideAlphaLineY = 0.0;
        guideAlphaBR = 0.0;
        guideAlphaTC = 0.0;
        guideAlphaBC = 0.0;
        overlayAlpha = 0.0f;
        clickListeners = new HashMap<String, BiConsumer<Integer, Integer>>();
    }

    public static class DraggableComponent {
        private double x;
        private double y;
        private double width;
        private double height;
        /** Size multiplier set with the corner handle in the chat edit mode (1 = natural size). */
        private double scale = 1.0;

        public DraggableComponent(double x, double y) {
            this.x = x;
            this.y = y;
        }

        public double getX() {
            return this.x;
        }

        public void setX(double x) {
            this.x = x;
        }

        public double getY() {
            return this.y;
        }

        public void setY(double y) {
            this.y = y;
        }

        public double getWidth() {
            return this.width;
        }

        public void setWidth(double width) {
            this.width = width;
        }

        public double getHeight() {
            return this.height;
        }

        public void setHeight(double height) {
            this.height = height;
        }

        public double getScale() {
            return this.scale;
        }

        public void setScale(double scale) {
            this.scale = Math.max(MIN_SCALE, Math.min(MAX_SCALE, scale));
        }

        /** Width/height as drawn on screen (natural size x scale). */
        public double getVisualWidth() {
            return this.width * this.scale;
        }

        public double getVisualHeight() {
            return this.height * this.scale;
        }

        public JsonObject save() {
            JsonObject object = new JsonObject();
            object.addProperty("x", this.x);
            object.addProperty("y", this.y);
            object.addProperty("scale", this.scale);
            return object;
        }

        public void load(JsonObject object) {
            if (object.has("x")) {
                this.x = object.get("x").getAsDouble();
            }
            if (object.has("y")) {
                this.y = object.get("y").getAsDouble();
            }
            if (object.has("scale")) {
                this.setScale(object.get("scale").getAsDouble());
            }
        }
    }
}


package ddlc.yuri.modules.impl.misc;

import ddlc.yuri.Yuri;
import ddlc.yuri.api.events.annotations.EventHook;
import ddlc.yuri.api.events.impl.player.PreUpdateEvent;
import ddlc.yuri.api.events.impl.render.Render2DEvent;
import ddlc.yuri.api.events.impl.render.Render3DEvent;
import ddlc.yuri.api.events.impl.world.WorldJoinEvent;
import ddlc.yuri.api.properties.Property;
import ddlc.yuri.modules.Module;
import ddlc.yuri.modules.ModuleCategory;
import ddlc.yuri.modules.ModuleInfo;
import ddlc.yuri.utils.client.LoggingUtils;
import ddlc.yuri.utils.render.WorldRenderHelper;
import ddlc.yuri.utils.world.IdList;
import java.awt.Color;
import java.util.HashSet;
import java.util.Set;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.Item;
import net.minecraft.item.ItemBow;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ItemSword;

@ModuleInfo(label="Murderer Finder", description="Finds the murderer (and bow holders) in Murder Mystery", category=ModuleCategory.MISC)
public final class MurdererFinderModule
extends Module {
    private static final Color MURDERER = new Color(255, 40, 40);
    private static final Color DETECTIVE = new Color(60, 140, 255);
    private final Property<Boolean> swords = new Property<Boolean>("Swords", true);
    private final Property<String> items = new Property<String>("Murderer Items", "shears,blaze_rod,stick,carrot_on_a_stick,bone,golden_carrot,cooked_beef,pumpkin_pie,feather,quartz,name_tag");
    private final Property<Boolean> showDetective = new Property<Boolean>("Show Bow Holders", true);
    private final Property<Boolean> chatAlert = new Property<Boolean>("Chat Alert", true);
    private final Property<Boolean> box = new Property<Boolean>("Box", true);
    private final Set<String> murderers = new HashSet<String>();
    private final Set<String> detectives = new HashSet<String>();
    private Set<Item> knives = new HashSet<Item>();
    private String parsedFrom;

    @EventHook
    public void onUpdate(PreUpdateEvent event) {
        String raw = this.items.getValue();
        if (!raw.equals(this.parsedFrom)) {
            this.parsedFrom = raw;
            this.knives = IdList.items(raw);
        }
        this.setSuffix((this.swords.getValue() != false ? "Swords +" : "") + this.knives.size() + " Items");
        for (EntityPlayer player : mc.theWorld.playerEntities) {
            if (player == mc.thePlayer) continue;
            ItemStack held = player.getHeldItem();
            if (held == null) continue;
            String name = player.getName();
            if (this.isKnife(held) && this.murderers.add(name)) {
                if (this.chatAlert.getValue().booleanValue()) {
                    LoggingUtils.sendChatMessage("§c" + name + " §7is the murderer (holding §f" + held.getDisplayName() + "§7)");
                }
                Yuri.INSTANCE.getNotificationHandler().pop(this.getLabel(), name + " is the murderer");
                continue;
            }
            if (!(held.getItem() instanceof ItemBow) || !this.detectives.add(name) || !this.showDetective.getValue().booleanValue() || !this.chatAlert.getValue().booleanValue()) continue;
            LoggingUtils.sendChatMessage("§9" + name + " §7has a bow");
        }
    }

    private boolean isKnife(ItemStack stack) {
        return this.swords.getValue() != false && stack.getItem() instanceof ItemSword || this.knives.contains(stack.getItem());
    }

    @EventHook
    public void onRender3D(Render3DEvent event) {
        if (!this.box.getValue().booleanValue()) {
            return;
        }
        WorldRenderHelper.begin3D(true, 2.0f);
        for (EntityPlayer player : mc.theWorld.playerEntities) {
            Color color = this.colorOf(player);
            if (color == null) continue;
            WorldRenderHelper.outlineBox(WorldRenderHelper.renderBox(player).expand(0.1, 0.1, 0.1), color, 230);
            WorldRenderHelper.filledBox(WorldRenderHelper.renderBox(player).expand(0.1, 0.1, 0.1), color, 40);
        }
        WorldRenderHelper.end3D();
    }

    @EventHook
    public void onRender2D(Render2DEvent event) {
        for (EntityPlayer player : mc.theWorld.playerEntities) {
            float[] screen;
            Color color = this.colorOf(player);
            if (color == null) continue;
            double[] pos = WorldRenderHelper.interpolate(player);
            if ((screen = WorldRenderHelper.project(pos[0], pos[1] + (double)player.height + 0.75, pos[2])) == null) continue;
            WorldRenderHelper.label(this.murderers.contains(player.getName()) ? "MURDERER" : "BOW", screen[0], screen[1], 1.0f, color.getRGB(), true);
        }
    }

    private Color colorOf(EntityPlayer player) {
        if (player == mc.thePlayer) {
            return null;
        }
        if (this.murderers.contains(player.getName())) {
            return MURDERER;
        }
        if (this.showDetective.getValue().booleanValue() && this.detectives.contains(player.getName())) {
            return DETECTIVE;
        }
        return null;
    }

    @EventHook
    public void onWorldJoin(WorldJoinEvent event) {
        this.murderers.clear();
        this.detectives.clear();
    }

    @Override
    public void onDisable() {
        this.murderers.clear();
        this.detectives.clear();
    }
}

package ddlc.yuri.modules.impl.render;

import ddlc.yuri.Yuri;
import ddlc.yuri.api.properties.Property;
import ddlc.yuri.modules.Module;
import ddlc.yuri.modules.ModuleCategory;
import ddlc.yuri.modules.ModuleInfo;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;

@ModuleInfo(label="Chams", description="Renders players through walls", category=ModuleCategory.RENDER)
public class ChamsModule
extends Module {
    private static final Property<Boolean> tileEntities = new Property<Boolean>("Tile Entities", false);
    private static final Property<Boolean> invisibles = new Property<Boolean>("Invisibles", true);
    private static final float INVISIBLE_ALPHA = 0.5f;

    public boolean shouldRender(Entity entity) {
        return entity instanceof EntityPlayer && !mc.thePlayer.canEntityBeSeen(entity) && (!(entity instanceof EntityPlayerSP) || mc.gameSettings.thirdPersonView != 0);
    }

    public boolean doRenderTileEntities() {
        return tileEntities.getValue();
    }

    private static boolean showInvisibles() {
        ChamsModule module = Yuri.INSTANCE == null || Yuri.INSTANCE.getModuleManager() == null ? null : Yuri.INSTANCE.getModuleManager().getModule(ChamsModule.class);
        return module != null && module.isEnabled() && invisibles.getValue().booleanValue();
    }

    /**
     * Patched over the isInvisibleToPlayer call in RendererLivingEntity.renderModel. Reporting an
     * invisible player as visible sends it down vanilla's translucent teammate path instead of skipping it.
     */
    public static boolean invisibleToPlayer(EntityLivingBase entity, boolean vanilla) {
        return vanilla && !(entity instanceof EntityPlayer && showInvisibles());
    }

    /** Patched over the alpha of that translucent path's GlStateManager.color call (vanilla 0.15). */
    public static float invisibleAlpha(float vanilla) {
        return showInvisibles() ? INVISIBLE_ALPHA : vanilla;
    }
}

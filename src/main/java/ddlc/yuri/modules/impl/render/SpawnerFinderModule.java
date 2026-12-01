package ddlc.yuri.modules.impl.render;

import ddlc.yuri.api.events.annotations.EventHook;
import ddlc.yuri.api.events.impl.render.Render2DEvent;
import ddlc.yuri.api.events.impl.render.Render3DEvent;
import ddlc.yuri.api.properties.Property;
import ddlc.yuri.api.properties.impl.MultiModeProperty;
import ddlc.yuri.api.properties.impl.NumberProperty;
import ddlc.yuri.modules.Module;
import ddlc.yuri.modules.ModuleCategory;
import ddlc.yuri.modules.ModuleInfo;
import ddlc.yuri.utils.render.WorldRenderHelper;
import java.awt.Color;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityList;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.tileentity.TileEntityMobSpawner;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.BlockPos;

@ModuleInfo(label="Spawner Finder", description="Renders name tags on mob spawners", category=ModuleCategory.RENDER)
public final class SpawnerFinderModule
extends Module {
    private static final Color SPAWNER = new Color(255, 90, 200);
    private final NumberProperty scale = new NumberProperty("Scale", 1.0, 0.5, 3.0, 0.1);
    private final Property<Boolean> showDistance = new Property<Boolean>("Show Distance", true);
    private final Property<Boolean> box = new Property<Boolean>("Box", true);
    private final MultiModeProperty<Mob> mobs = new MultiModeProperty<Mob>("Spawners", Mob.ZOMBIE, Mob.SKELETON, Mob.SPIDER, Mob.CAVE_SPIDER);

    @EventHook
    public void onRender3D(Render3DEvent event) {
        if (!this.box.getValue().booleanValue()) {
            return;
        }
        WorldRenderHelper.begin3D(true, 1.5f);
        for (TileEntityMobSpawner spawner : this.spawners()) {
            BlockPos pos = spawner.getPos();
            AxisAlignedBB bb = new AxisAlignedBB(pos, pos.add(1, 1, 1)).offset(-WorldRenderHelper.viewerX(), -WorldRenderHelper.viewerY(), -WorldRenderHelper.viewerZ());
            WorldRenderHelper.filledBox(bb, SPAWNER, 40);
            WorldRenderHelper.outlineBox(bb, SPAWNER, 220);
        }
        WorldRenderHelper.end3D();
    }

    @EventHook
    public void onRender2D(Render2DEvent event) {
        List<TileEntityMobSpawner> spawners = this.spawners();
        this.setSuffix(spawners.size() + " Spawners");
        for (TileEntityMobSpawner spawner : spawners) {
            BlockPos pos = spawner.getPos();
            float[] screen = WorldRenderHelper.project((double)pos.getX() + 0.5, (double)pos.getY() + 1.3, (double)pos.getZ() + 0.5);
            if (screen == null) continue;
            String text = Mob.nameOf(spawner) + " Spawner";
            if (this.showDistance.getValue().booleanValue()) {
                text = text + " §7" + (int)Math.sqrt(mc.thePlayer.getDistanceSqToCenter(pos)) + "m";
            }
            WorldRenderHelper.label(text, screen[0], screen[1], ((Double)this.scale.getValue()).floatValue(), SPAWNER.getRGB(), true);
        }
    }

    private List<TileEntityMobSpawner> spawners() {
        ArrayList<TileEntityMobSpawner> list = new ArrayList<TileEntityMobSpawner>();
        if (mc.theWorld == null) {
            return list;
        }
        for (TileEntity tile : mc.theWorld.loadedTileEntityList) {
            if (!(tile instanceof TileEntityMobSpawner) || !this.mobs.isSelected(Mob.of((TileEntityMobSpawner)tile))) continue;
            list.add((TileEntityMobSpawner)tile);
        }
        return list;
    }

    public static enum Mob {
        ZOMBIE("Zombie", "Zombie"),
        SKELETON("Skeleton", "Skeleton"),
        SPIDER("Spider", "Spider"),
        CAVE_SPIDER("Cave Spider", "CaveSpider"),
        BLAZE("Blaze", "Blaze"),
        SILVERFISH("Silverfish", "Silverfish"),
        MAGMA_CUBE("Magma Cube", "LavaSlime"),
        PIG("Pig", "Pig"),
        OTHER("Other", null);

        private final String name;
        private final String entityId;

        private Mob(String name, String entityId) {
            this.name = name;
            this.entityId = entityId;
        }

        static Mob of(TileEntityMobSpawner spawner) {
            String id = Mob.entityId(spawner);
            for (Mob mob : Mob.values()) {
                if (mob.entityId == null || !mob.entityId.equals(id)) continue;
                return mob;
            }
            return OTHER;
        }

        static String nameOf(TileEntityMobSpawner spawner) {
            Mob mob = Mob.of(spawner);
            if (mob != OTHER) {
                return mob.name;
            }
            String id = Mob.entityId(spawner);
            return id == null ? "Mob" : id;
        }

        private static String entityId(TileEntityMobSpawner spawner) {
            try {
                Entity entity = spawner.getSpawnerBaseLogic().func_180612_a(mc().theWorld);
                return entity == null ? null : EntityList.getEntityString(entity);
            }
            catch (Exception e) {
                return null;
            }
        }

        private static net.minecraft.client.Minecraft mc() {
            return net.minecraft.client.Minecraft.getMinecraft();
        }

        public String toString() {
            return this.name;
        }
    }
}

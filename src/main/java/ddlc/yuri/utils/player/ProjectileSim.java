package ddlc.yuri.utils.player;

import ddlc.yuri.utils.misc.IMinecraft;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.block.material.Material;
import net.minecraft.entity.Entity;
import net.minecraft.entity.item.EntityEnderPearl;
import net.minecraft.entity.projectile.EntityArrow;
import net.minecraft.entity.projectile.EntityEgg;
import net.minecraft.entity.projectile.EntityFireball;
import net.minecraft.entity.projectile.EntityPotion;
import net.minecraft.entity.projectile.EntitySnowball;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.BlockPos;
import net.minecraft.util.MathHelper;
import net.minecraft.util.MovingObjectPosition;
import net.minecraft.util.Vec3;

// Vanilla 1.8 projectile physics, used to predict where thrown/shot entities land.
public final class ProjectileSim
implements IMinecraft {
    private static Field arrowInGround;

    private ProjectileSim() {
    }

    public static final class Physics {
        public final float gravity;
        public final float drag;
        public final float waterDrag;
        public final float size;

        public Physics(float gravity, float drag, float waterDrag, float size) {
            this.gravity = gravity;
            this.drag = drag;
            this.waterDrag = waterDrag;
            this.size = size;
        }
    }

    public static final Physics ARROW = new Physics(0.05f, 0.99f, 0.6f, 0.5f);
    public static final Physics THROWABLE = new Physics(0.03f, 0.99f, 0.8f, 0.25f);
    public static final Physics POTION = new Physics(0.05f, 0.99f, 0.8f, 0.25f);

    public static final class Result {
        public final List<Vec3> points = new ArrayList<Vec3>();
        public Vec3 landing;
        public Entity hitEntity;
        public int ticks;
    }

    /** Physics for an in-flight projectile entity, or null if it is not one we can predict. */
    public static Physics physicsOf(Entity entity) {
        if (entity instanceof EntityArrow) {
            return ProjectileSim.isArrowInGround((EntityArrow)entity) ? null : ARROW;
        }
        if (entity instanceof EntityPotion) {
            return POTION;
        }
        if (entity instanceof EntityEnderPearl || entity instanceof EntitySnowball || entity instanceof EntityEgg) {
            return THROWABLE;
        }
        return null;
    }

    public static boolean isArrowInGround(EntityArrow arrow) {
        try {
            if (arrowInGround == null) {
                arrowInGround = EntityArrow.class.getDeclaredField("inGround");
                arrowInGround.setAccessible(true);
            }
            return arrowInGround.getBoolean(arrow);
        }
        catch (Exception e) {
            return arrow.motionX * arrow.motionX + arrow.motionY * arrow.motionY + arrow.motionZ * arrow.motionZ < 1.0E-4;
        }
    }

    public static boolean isProjectile(Entity entity) {
        return ProjectileSim.physicsOf(entity) != null || entity instanceof EntityFireball;
    }

    /** Simulates an existing projectile entity forward from its current state. */
    public static Result simulate(Entity entity, int maxTicks, boolean hitEntities) {
        if (entity instanceof EntityFireball) {
            EntityFireball fireball = (EntityFireball)entity;
            return ProjectileSim.simulateFireball(fireball, maxTicks);
        }
        Physics physics = ProjectileSim.physicsOf(entity);
        if (physics == null) {
            return null;
        }
        return ProjectileSim.simulate(entity.posX, entity.posY, entity.posZ, entity.motionX, entity.motionY, entity.motionZ, physics, maxTicks, hitEntities ? entity : null, hitEntities);
    }

    public static Result simulate(double x, double y, double z, double mx, double my, double mz, Physics physics, int maxTicks, Entity exclude, boolean hitEntities) {
        Result result = new Result();
        for (int tick = 0; tick < maxTicks && y > -10.0; ++tick) {
            Vec3 current = new Vec3(x, y, z);
            Vec3 next = new Vec3(x + mx, y + my, z + mz);
            result.points.add(current);
            MovingObjectPosition blockHit = mc.theWorld.rayTraceBlocks(current, next, false, true, false);
            if (blockHit != null && blockHit.hitVec != null) {
                result.landing = blockHit.hitVec;
                result.points.add(blockHit.hitVec);
                result.ticks = tick;
                return result;
            }
            if (hitEntities) {
                AxisAlignedBB sweep = new AxisAlignedBB(Math.min(x, x + mx), Math.min(y, y + my), Math.min(z, z + mz), Math.max(x, x + mx), Math.max(y, y + my), Math.max(z, z + mz)).expand(1.0, 1.0, 1.0);
                for (Entity other : mc.theWorld.getEntitiesWithinAABBExcludingEntity(exclude, sweep)) {
                    MovingObjectPosition hit;
                    if (!other.canBeCollidedWith() || tick < 2 && other == mc.thePlayer && exclude == null || (hit = other.getEntityBoundingBox().expand(0.3, 0.3, 0.3).calculateIntercept(current, next)) == null) continue;
                    result.landing = hit.hitVec;
                    result.hitEntity = other;
                    result.points.add(hit.hitVec);
                    result.ticks = tick;
                    return result;
                }
            }
            x += mx;
            y += my;
            z += mz;
            Material material = mc.theWorld.getBlockState(new BlockPos(x, y, z)).getBlock().getMaterial();
            float drag = material == Material.water ? physics.waterDrag : physics.drag;
            mx *= (double)drag;
            my *= (double)drag;
            mz *= (double)drag;
            my -= (double)physics.gravity;
        }
        result.ticks = maxTicks;
        return result;
    }

    private static Result simulateFireball(EntityFireball fireball, int maxTicks) {
        Result result = new Result();
        double x = fireball.posX;
        double y = fireball.posY;
        double z = fireball.posZ;
        double mx = fireball.motionX;
        double my = fireball.motionY;
        double mz = fireball.motionZ;
        for (int tick = 0; tick < maxTicks; ++tick) {
            Vec3 current = new Vec3(x, y, z);
            Vec3 next = new Vec3(x + mx, y + my, z + mz);
            result.points.add(current);
            MovingObjectPosition blockHit = mc.theWorld.rayTraceBlocks(current, next, false, true, false);
            if (blockHit != null && blockHit.hitVec != null) {
                result.landing = blockHit.hitVec;
                result.points.add(blockHit.hitVec);
                result.ticks = tick;
                return result;
            }
            x += mx;
            y += my;
            z += mz;
            mx = (mx + fireball.accelerationX) * 0.95;
            my = (my + fireball.accelerationY) * 0.95;
            mz = (mz + fireball.accelerationZ) * 0.95;
        }
        result.ticks = maxTicks;
        return result;
    }

    /**
     * Initial position/motion of a throwable (pearl, potion, snowball) thrown by the local player
     * with the given rotation, mirroring EntityThrowable's constructor.
     */
    public static double[] throwState(float yaw, float pitch, float velocity, float pitchOffset) {
        double x = mc.thePlayer.posX - (double)(MathHelper.cos(yaw / 180.0f * (float)Math.PI) * 0.16f);
        double y = mc.thePlayer.posY + (double)mc.thePlayer.getEyeHeight() - 0.1;
        double z = mc.thePlayer.posZ - (double)(MathHelper.sin(yaw / 180.0f * (float)Math.PI) * 0.16f);
        double mx = -MathHelper.sin(yaw / 180.0f * (float)Math.PI) * MathHelper.cos(pitch / 180.0f * (float)Math.PI) * 0.4f;
        double mz = MathHelper.cos(yaw / 180.0f * (float)Math.PI) * MathHelper.cos(pitch / 180.0f * (float)Math.PI) * 0.4f;
        double my = -MathHelper.sin((pitch + pitchOffset) / 180.0f * (float)Math.PI) * 0.4f;
        double length = Math.sqrt(mx * mx + my * my + mz * mz);
        return new double[]{x, y, z, mx / length * (double)velocity, my / length * (double)velocity, mz / length * (double)velocity};
    }

    /**
     * Finds the rotation that lands a throwable closest to `target`. Returns {yaw, pitch, error}
     * or null if nothing gets within `tolerance` blocks.
     */
    public static float[] solveThrow(Vec3 target, float velocity, float pitchOffset, Physics physics, double tolerance) {
        double dx = target.xCoord - mc.thePlayer.posX;
        double dz = target.zCoord - mc.thePlayer.posZ;
        float yaw = (float)(Math.toDegrees(Math.atan2(dz, dx)) - 90.0);
        float bestPitch = Float.NaN;
        double bestError = Double.MAX_VALUE;
        for (float pitch = 89.0f; pitch >= -89.0f; pitch -= 1.0f) {
            double error = ProjectileSim.throwError(yaw, pitch, velocity, pitchOffset, physics, target);
            if (!(error < bestError)) continue;
            bestError = error;
            bestPitch = pitch;
        }
        if (Float.isNaN(bestPitch)) {
            return null;
        }
        // refine around the best whole-degree pitch
        for (float pitch = bestPitch - 1.0f; pitch <= bestPitch + 1.0f; pitch += 0.1f) {
            double error = ProjectileSim.throwError(yaw, pitch, velocity, pitchOffset, physics, target);
            if (!(error < bestError)) continue;
            bestError = error;
            bestPitch = pitch;
        }
        if (bestError > tolerance) {
            return null;
        }
        return new float[]{yaw, bestPitch, (float)bestError};
    }

    private static double throwError(float yaw, float pitch, float velocity, float pitchOffset, Physics physics, Vec3 target) {
        double[] s = ProjectileSim.throwState(yaw, pitch, velocity, pitchOffset);
        Result result = ProjectileSim.simulate(s[0], s[1], s[2], s[3], s[4], s[5], physics, 160, null, false);
        if (result.landing == null) {
            return Double.MAX_VALUE;
        }
        return result.landing.distanceTo(target);
    }
}

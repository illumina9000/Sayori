package ddlc.yuri.utils.world;

import ddlc.yuri.utils.misc.IMinecraft;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedList;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.multiplayer.WorldClient;
import net.minecraft.util.BlockPos;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.chunk.storage.ExtendedBlockStorage;

/**
 * Finds matching blocks around the player a few chunks per tick, so a large search radius never
 * stalls a frame. Results are kept per chunk and refreshed every pass.
 */
public final class BlockScanner
implements IMinecraft {
    private final Map<Long, List<BlockPos>> found = new HashMap<Long, List<BlockPos>>();
    private final LinkedList<long[]> queue = new LinkedList<long[]>();
    private Predicate<IBlockState> matcher;
    private WorldClient world;

    public BlockScanner(Predicate<IBlockState> matcher) {
        this.matcher = matcher;
    }

    public void setMatcher(Predicate<IBlockState> matcher) {
        this.matcher = matcher;
        this.reset();
    }

    public void reset() {
        this.found.clear();
        this.queue.clear();
    }

    public void tick(int radiusBlocks, int chunksPerTick) {
        if (mc.theWorld == null || mc.thePlayer == null) {
            this.reset();
            return;
        }
        if (this.world != mc.theWorld) {
            this.world = mc.theWorld;
            this.reset();
        }
        int radius = Math.max(1, (radiusBlocks + 15) >> 4);
        int pcx = (int)Math.floor(mc.thePlayer.posX) >> 4;
        int pcz = (int)Math.floor(mc.thePlayer.posZ) >> 4;
        if (this.queue.isEmpty()) {
            ArrayList<long[]> next = new ArrayList<long[]>();
            for (int dx = -radius; dx <= radius; ++dx) {
                for (int dz = -radius; dz <= radius; ++dz) {
                    next.add(new long[]{pcx + dx, pcz + dz, dx * dx + dz * dz});
                }
            }
            next.sort((a, b) -> Long.compare(a[2], b[2]));
            this.queue.addAll(next);
            // forget chunks that drifted out of range
            this.found.keySet().removeIf(key -> Math.abs((int)(key >> 32) - pcx) > radius + 1 || Math.abs((int)(long)key - pcz) > radius + 1);
        }
        for (int i = 0; i < chunksPerTick && !this.queue.isEmpty(); ++i) {
            long[] next = this.queue.poll();
            this.scanChunk((int)next[0], (int)next[1]);
        }
    }

    private void scanChunk(int cx, int cz) {
        long key = (long)cx << 32 | (long)cz & 0xFFFFFFFFL;
        if (!this.world.getChunkProvider().chunkExists(cx, cz)) {
            this.found.remove(key);
            return;
        }
        Chunk chunk = this.world.getChunkFromChunkCoords(cx, cz);
        if (chunk == null || !chunk.isLoaded()) {
            this.found.remove(key);
            return;
        }
        ArrayList<BlockPos> hits = new ArrayList<BlockPos>();
        ExtendedBlockStorage[] sections = chunk.getBlockStorageArray();
        for (int s = 0; s < sections.length; ++s) {
            ExtendedBlockStorage section = sections[s];
            if (section == null || section.isEmpty()) continue;
            for (int y = 0; y < 16; ++y) {
                for (int z = 0; z < 16; ++z) {
                    for (int x = 0; x < 16; ++x) {
                        IBlockState state = section.get(x, y, z);
                        if (state == null || !this.matcher.test(state)) continue;
                        hits.add(new BlockPos((cx << 4) + x, (s << 4) + y, (cz << 4) + z));
                    }
                }
            }
        }
        if (hits.isEmpty()) {
            this.found.remove(key);
        } else {
            this.found.put(key, hits);
        }
    }

    public List<BlockPos> results() {
        ArrayList<BlockPos> all = new ArrayList<BlockPos>();
        for (List<BlockPos> list : this.found.values()) {
            all.addAll(list);
        }
        return all;
    }

    public Collection<List<BlockPos>> chunks() {
        return this.found.values();
    }
}

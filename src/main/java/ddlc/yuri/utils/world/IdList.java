package ddlc.yuri.utils.world;

import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;
import net.minecraft.block.Block;
import net.minecraft.init.Blocks;
import net.minecraft.item.Item;

// Parses comma separated registry names ("diamond_ore, minecraft:chest") typed into string settings.
public final class IdList {
    private IdList() {
    }

    public static Set<Block> blocks(String raw) {
        LinkedHashSet<Block> blocks = new LinkedHashSet<Block>();
        for (String name : IdList.split(raw)) {
            Block block = Block.getBlockFromName(name);
            if (block == null || block == Blocks.air) continue;
            blocks.add(block);
        }
        return Collections.unmodifiableSet(blocks);
    }

    public static Set<Item> items(String raw) {
        LinkedHashSet<Item> items = new LinkedHashSet<Item>();
        for (String name : IdList.split(raw)) {
            Item item = Item.getByNameOrId(name);
            if (item == null) continue;
            items.add(item);
        }
        return Collections.unmodifiableSet(items);
    }

    private static String[] split(String raw) {
        if (raw == null || raw.trim().isEmpty()) {
            return new String[0];
        }
        String[] parts = raw.split("[,;]");
        for (int i = 0; i < parts.length; ++i) {
            String part = parts[i].trim().toLowerCase().replace(' ', '_');
            parts[i] = part.contains(":") ? part : "minecraft:" + part;
        }
        return parts;
    }

    /** "Gold Ore +8" style summary used as module suffix. */
    public static String summary(Set<?> entries, String noun) {
        if (entries.isEmpty()) {
            return "None";
        }
        Object first = entries.iterator().next();
        String name = first instanceof Block ? ((Block)first).getLocalizedName() : (first instanceof Item ? new net.minecraft.item.ItemStack((Item)first).getDisplayName() : String.valueOf(first));
        return entries.size() == 1 ? name : name + " +" + (entries.size() - 1) + " " + noun;
    }
}

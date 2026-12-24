package dev.alan.cultivation.bag;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.alan.cultivation.CultivationMod;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Predicate;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

/** The contents of every bag, saved with the world. The item itself only carries the number of its contents. */
public final class BagStore extends SavedData {
    private record Entry(int slot, ItemStack stack) {
        static final Codec<Entry> CODEC = RecordCodecBuilder.create(i -> i.group(Codec.intRange(0, BagTier.MAX_SIZE - 1).fieldOf("slot").forGetter(Entry::slot),
            ItemStack.CODEC.fieldOf("item").forGetter(Entry::stack)).apply(i, Entry::new));
    }

    private record Saved(UUID id, boolean refill, List<Entry> items) {
        static final Codec<Saved> CODEC = RecordCodecBuilder.create(i -> i.group(UUIDUtil.CODEC.fieldOf("id").forGetter(Saved::id),
            Codec.BOOL.fieldOf("refill").forGetter(Saved::refill), Entry.CODEC.listOf().fieldOf("items").forGetter(Saved::items)).apply(i, Saved::new));
    }

    private static final Codec<BagStore> CODEC = Saved.CODEC.listOf().xmap(BagStore::new, BagStore::saved);
    private static final SavedDataType<BagStore> TYPE = new SavedDataType<>(CultivationMod.id("storage_bags"), () -> new BagStore(List.of()), CODEC, DataFixTypes.SAVED_DATA_COMMAND_STORAGE);

    /** One bag's contents. */
    public static class Contents extends SimpleContainer {
        private boolean refill = true;

        Contents() { super(BagTier.MAX_SIZE); }

        /** Whether it fills up the hand when something runs out. */
        public boolean refills() { return refill; }

        public void setRefill(boolean on) {
            refill = on;
            setChanged();
        }

        /** Puts in as much as fits into the first {@code size} places, taking it off the stack. Returns how many went in. */
        public int insert(ItemStack stack, int size) {
            int before = stack.getCount();
            for (int i = 0; i < size && !stack.isEmpty(); i++) {
                ItemStack there = getItem(i);
                if (there.isEmpty() || !ItemStack.isSameItemSameComponents(there, stack)) continue;
                int moved = Math.min(stack.getCount(), there.getMaxStackSize() - there.getCount());
                if (moved <= 0) continue;
                there.grow(moved);
                stack.shrink(moved);
            }
            for (int i = 0; i < size && !stack.isEmpty(); i++) if (getItem(i).isEmpty()) items.set(i, stack.split(stack.getMaxStackSize()));
            if (stack.getCount() != before) setChanged();
            return before - stack.getCount();
        }

        /** Takes a full stack of the first thing that matches, gathered from as many places as needed. */
        public ItemStack take(Predicate<ItemStack> wanted, int size) {
            ItemStack out = ItemStack.EMPTY;
            for (int i = 0; i < size; i++) {
                ItemStack there = getItem(i);
                if (there.isEmpty()) continue;
                if (out.isEmpty()) {
                    if (wanted.test(there)) out = there.split(there.getMaxStackSize());
                } else if (out.getCount() < out.getMaxStackSize() && ItemStack.isSameItemSameComponents(out, there)) out.grow(there.split(out.getMaxStackSize() - out.getCount()).getCount());
                if (there.isEmpty()) items.set(i, ItemStack.EMPTY);
            }
            if (!out.isEmpty()) setChanged();
            return out;
        }

        public int count(Predicate<ItemStack> wanted, int size) {
            int count = 0;
            for (int i = 0; i < size; i++) if (wanted.test(getItem(i))) count += getItem(i).getCount();
            return count;
        }

        /** Joins what belongs together and puts the same kinds next to each other. */
        public void sort(int size) {
            var stacks = new ArrayList<ItemStack>();
            for (int i = 0; i < size; i++) {
                if (!getItem(i).isEmpty()) stacks.add(getItem(i));
                items.set(i, ItemStack.EMPTY);
            }
            stacks.sort(Comparator.<ItemStack>comparingInt(s -> BuiltInRegistries.ITEM.getId(s.getItem())).thenComparingInt(s -> s.getComponentsPatch().hashCode())
                .thenComparingInt(s -> -s.getCount()));
            for (ItemStack stack : stacks) insert(stack, size);
            setChanged();
        }
    }

    private final Map<UUID, Contents> bags = new HashMap<>();

    private BagStore(List<Saved> saved) {
        for (Saved bag : saved) {
            Contents contents = create(bag.id);
            contents.refill = bag.refill;
            for (Entry entry : bag.items) contents.items.set(entry.slot, entry.stack);
        }
    }

    private List<Saved> saved() {
        var out = new ArrayList<Saved>();
        bags.forEach((id, contents) -> {
            var items = new ArrayList<Entry>();
            for (int i = 0; i < BagTier.MAX_SIZE; i++) if (!contents.getItem(i).isEmpty()) items.add(new Entry(i, contents.getItem(i)));
            out.add(new Saved(id, contents.refill, items));
        });
        return out;
    }

    private Contents create(UUID id) {
        var contents = new Contents() {
            @Override public void setChanged() {
                super.setChanged();
                BagStore.this.setDirty();
            }
        };
        bags.put(id, contents);
        return contents;
    }

    public static Contents get(MinecraftServer server, UUID id) {
        BagStore store = server.getDataStorage().computeIfAbsent(TYPE);
        Contents contents = store.bags.get(id);
        return contents != null ? contents : store.create(id);
    }
}

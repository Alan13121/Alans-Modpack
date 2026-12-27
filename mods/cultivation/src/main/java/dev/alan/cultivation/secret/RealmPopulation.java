package dev.alan.cultivation.secret;

import dev.alan.cultivation.garden.SeedSources;
import dev.alan.cultivation.alchemy.AlchemyContent;
import dev.alan.cultivation.alchemy.HerbBlock;
import dev.alan.cultivation.beast.BeastKind;
import dev.alan.cultivation.beast.BeastSpawner;
import dev.alan.cultivation.spell.Element;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Container;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.phys.Vec3;

/** Puts into a new realm what lives and lies there. */
final class RealmPopulation {
    /** Beasts of the realm's own element, in percent. */
    private static final int OWN = 70;
    /** How far a beast strolls from where it lives. */
    private static final int HOME = 9;
    private RealmPopulation() {}

    static BeastKind kind(RandomSource random, Element element) { return random.nextInt(100) < OWN ? BeastKind.of(element) : other(random, element); }

    private static BeastKind other(RandomSource random, Element element) {
        var kinds = java.util.Arrays.stream(BeastKind.values()).filter(k -> k.element != element).toList();
        return kinds.get(random.nextInt(kinds.size()));
    }

    /** Whose move the king has learned: always the same one in the same realm. */
    static BeastKind borrowed(SecretRealm realm) { return other(RandomSource.create(realm.seed() ^ 0x4B1A6L), realm.element()); }

    static void fill(ServerLevel level, SecretRealm realm, RealmTerrain terrain) {
        var random = RandomSource.create(realm.seed() ^ 0x70B0L);
        // The gate back out: the same as outside, but nothing can be taken from it.
        Isle entrance = realm.layout().entrance();
        BlockPos base = realm.world(terrain.gate);
        Direction out = Direction.getApproximateNearest(-entrance.dx(), 0, -entrance.dz());
        GateShape.build(level, base, out, pos -> true);
        level.setBlock(GateShape.core(base), Blocks.CHISELED_DEEPSLATE.defaultBlockState(), GateShape.FLAGS);
        for (BlockPos pos : GateShape.doorway(base, out)) level.setBlock(pos, VortexBlock.of(out, realm.element()), GateShape.FLAGS);

        level.setBlock(realm.world(terrain.stele), SecretContent.STELE.defaultBlockState(), GateShape.FLAGS);
        for (BlockPos chest : terrain.chests) chest(level, realm.world(chest), RealmLoot.wayside(random, realm.element(), realm.grade()));
        if (terrain.slip != null) {
            var things = new java.util.ArrayList<>(RealmLoot.wayside(random, realm.element(), realm.grade()).subList(0, 2));
            things.add(JadeSlipItem.stack(random.nextInt(JadeSlipItem.MESSAGES)));
            chest(level, realm.world(terrain.slip), things);
        }
        for (BlockPos herb : terrain.herbs)
            level.setBlock(realm.world(herb), AlchemyContent.HERBS.get(RealmLoot.herb(random, realm.grade())).defaultBlockState().setValue(HerbBlock.AGE, 3), GateShape.FLAGS);
        // Seeds of spirit plants, with a chance of their own so that the rest of a realm stays as it is.
        if (!terrain.herbs.isEmpty() && SeedSources.inGarden(realm.element(), RandomSource.create(realm.seed() ^ 0x5EEDL))) chest(level, realm.world(terrain.herbs.getFirst()), SeedSources.garden());
        if (realm.grade() == RealmLoot.PALACE) {
            var things = new java.util.ArrayList<>(RealmLoot.wayside(RandomSource.create(realm.seed() ^ 0x9A1ACEL), realm.element(), realm.grade()));
            things.add(SeedSources.palace());
            chest(level, realm.world(terrain.throne).offset(0, 0, 4), things);
        }
        for (BlockPos sword : terrain.swords)
            Displays.sword(level, random.nextInt(4) == 0 ? Items.GOLDEN_SWORD : random.nextInt(3) == 0 ? Items.STONE_SWORD : Items.IRON_SWORD, Vec3.atBottomCenterOf(realm.world(sword)).add(0, 0.45, 0),
                random.nextFloat() * 360, 135 + random.nextInt(30) - 15, 1.3f, "cultivation_scenery");
        for (var lair : terrain.lairs) {
            var at = realm.world(lair.at());
            var beast = BeastSpawner.spawn(level, Vec3.atBottomCenterOf(at), kind(random, realm.element()), realm.grade(), EntitySpawnReason.STRUCTURE);
            // Nobody has to hurry to find it.
            beast.setPersistenceRequired();
            beast.setHomeTo(at, HOME);
        }
    }

    static void chest(ServerLevel level, BlockPos pos, List<ItemStack> things) {
        level.setBlock(pos, Blocks.CHEST.defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, Direction.from2DDataValue(level.getRandom().nextInt(4))), Block.UPDATE_ALL);
        if (!(level.getBlockEntity(pos) instanceof Container chest)) return;
        for (ItemStack stack : things) {
            int slot = level.getRandom().nextInt(chest.getContainerSize());
            while (!chest.getItem(slot).isEmpty()) slot = (slot + 1) % chest.getContainerSize();
            chest.setItem(slot, stack);
        }
    }

    /** The nearest place towards a goal where something can stand. */
    static BlockPos dry(ServerLevel level, BlockPos from, BlockPos goal) {
        for (double way = 0; way < 0.8; way += 0.1) {
            var at = BlockPos.containing(Vec3.atCenterOf(from).lerp(Vec3.atCenterOf(goal), way));
            for (int up : new int[] {0, 1, -1, 2}) if (level.getBlockState(at.above(up - 1)).isFaceSturdy(level, at.above(up - 1), Direction.UP) && level.getBlockState(at.above(up)).getCollisionShape(level, at.above(up)).isEmpty()) return at.above(up);
        }
        return from;
    }
}

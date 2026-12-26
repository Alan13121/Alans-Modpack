package dev.alan.cultivation.secret;

import dev.alan.cultivation.spell.Element;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CaveVines;
import net.minecraft.world.level.block.GrowingPlantHeadBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.state.BlockState;

/** Which blocks the five kinds of realm are made of. */
final class RealmPalette {
    private RealmPalette() {}

    static BlockState of(Element element, Matter matter, BlockPos pos) {
        int noise = RealmTerrain.noise(pos.getX(), pos.getZ());
        return switch (matter) {
            case GROUND -> ground(element, noise);
            case SOIL -> state(switch (element) {
                case METAL -> Blocks.TUFF;
                case WOOD -> noise % 5 == 0 ? Blocks.ROOTED_DIRT : Blocks.DIRT;
                case WATER -> noise % 3 == 0 ? Blocks.PACKED_ICE : Blocks.SNOW_BLOCK;
                case FIRE -> noise % 3 == 0 ? Blocks.SMOOTH_BASALT : Blocks.BLACKSTONE;
                case EARTH -> noise % 3 == 0 ? Blocks.PACKED_MUD : Blocks.TERRACOTTA;
            });
            case ROCK -> state(switch (element) {
                case METAL -> band(pos, 4) ? Blocks.DEEPSLATE : Blocks.TUFF;
                case WOOD -> noise % 4 == 0 ? Blocks.MOSSY_COBBLESTONE : Blocks.STONE;
                case WATER -> band(pos, 5) ? Blocks.PACKED_ICE : Blocks.CALCITE;
                case FIRE -> noise % 4 == 0 ? Blocks.SMOOTH_BASALT : Blocks.BLACKSTONE;
                case EARTH -> layer(pos.getY());
            });
            case GLOW -> state(switch (element) {
                case METAL, EARTH -> Blocks.OCHRE_FROGLIGHT;
                case WOOD -> Blocks.VERDANT_FROGLIGHT;
                case WATER -> Blocks.SEA_LANTERN;
                case FIRE -> Blocks.SHROOMLIGHT;
            });
            case PATH -> state(switch (element) {
                case METAL -> Blocks.POLISHED_TUFF;
                case WOOD -> noise % 3 == 0 ? Blocks.MOSSY_STONE_BRICKS : Blocks.STONE_BRICKS;
                case WATER -> Blocks.PRISMARINE_BRICKS;
                case FIRE -> noise % 4 == 0 ? Blocks.CRACKED_POLISHED_BLACKSTONE_BRICKS : Blocks.POLISHED_BLACKSTONE_BRICKS;
                case EARTH -> Blocks.MUD_BRICKS;
            });
            case BRIDGE, BRICK -> state(switch (element) {
                case METAL -> Blocks.TUFF_BRICKS;
                case WOOD -> noise % 3 == 0 ? Blocks.MOSSY_STONE_BRICKS : Blocks.STONE_BRICKS;
                case WATER -> Blocks.PRISMARINE_BRICKS;
                case FIRE -> noise % 5 == 0 ? Blocks.CRACKED_POLISHED_BLACKSTONE_BRICKS : Blocks.POLISHED_BLACKSTONE_BRICKS;
                case EARTH -> Blocks.MUD_BRICKS;
            });
            case BRIDGE_SLAB -> state(switch (element) {
                case METAL -> Blocks.TUFF_BRICK_SLAB;
                case WOOD -> Blocks.MOSSY_STONE_BRICK_SLAB;
                case WATER -> Blocks.PRISMARINE_BRICK_SLAB;
                case FIRE -> Blocks.POLISHED_BLACKSTONE_BRICK_SLAB;
                case EARTH -> Blocks.MUD_BRICK_SLAB;
            });
            case RAIL -> state(switch (element) {
                case METAL -> Blocks.TUFF_BRICK_WALL;
                case WOOD -> Blocks.MOSSY_STONE_BRICK_WALL;
                case WATER -> Blocks.PRISMARINE_WALL;
                case FIRE -> Blocks.POLISHED_BLACKSTONE_BRICK_WALL;
                case EARTH -> Blocks.MUD_BRICK_WALL;
            });
            case CARVED -> state(switch (element) {
                case METAL -> Blocks.CHISELED_TUFF_BRICKS;
                case WOOD -> Blocks.CHISELED_STONE_BRICKS;
                case WATER -> Blocks.DARK_PRISMARINE;
                case FIRE -> Blocks.CHISELED_POLISHED_BLACKSTONE;
                case EARTH -> Blocks.CHISELED_RED_SANDSTONE;
            });
            case PILLAR -> state(switch (element) {
                case METAL -> Blocks.POLISHED_DEEPSLATE;
                case WOOD -> Blocks.STRIPPED_DARK_OAK_LOG;
                case WATER -> Blocks.QUARTZ_PILLAR;
                case FIRE -> Blocks.POLISHED_BASALT;
                case EARTH -> Blocks.CUT_RED_SANDSTONE;
            });
            case LANTERN -> state(element == Element.WATER || element == Element.METAL ? Blocks.SOUL_LANTERN : Blocks.LANTERN);
            case GLASS -> state(switch (element) {
                case METAL -> Blocks.STAINED_GLASS.yellow();
                case WOOD -> Blocks.STAINED_GLASS.lime();
                case WATER -> Blocks.STAINED_GLASS.lightBlue();
                case FIRE -> Blocks.STAINED_GLASS.orange();
                case EARTH -> Blocks.STAINED_GLASS.brown();
            });
            case HERB_SOIL -> state(Blocks.GRASS_BLOCK);
            case BLADE -> state((noise + pos.getY() * 7) % 6 == 0 ? Blocks.IRON_BLOCK : Blocks.POLISHED_ANDESITE);
            case HILT -> state(Blocks.STRIPPED_DARK_OAK_LOG);
            case GUARD_X -> state(Blocks.STRIPPED_DARK_OAK_LOG).setValue(RotatedPillarBlock.AXIS, Direction.Axis.X);
            case GUARD_Z -> state(Blocks.STRIPPED_DARK_OAK_LOG).setValue(RotatedPillarBlock.AXIS, Direction.Axis.Z);
            case LOG -> state(Blocks.DARK_OAK_WOOD);
            case LEAVES -> state((noise + pos.getY() * 3) % 7 == 0 ? Blocks.FLOWERING_AZALEA_LEAVES : noise % 3 == 0 ? Blocks.AZALEA_LEAVES : Blocks.OAK_LEAVES).setValue(LeavesBlock.PERSISTENT, true);
            // Fully grown: they stay as long as they are.
            case VINE_TIP -> state(Blocks.CAVE_VINES).setValue(CaveVines.BERRIES, true).setValue(GrowingPlantHeadBlock.AGE, GrowingPlantHeadBlock.MAX_AGE);
            case VINE -> state(Blocks.CAVE_VINES_PLANT).setValue(CaveVines.BERRIES, (noise + pos.getY()) % 2 == 0);
            case ICE -> state(Blocks.PACKED_ICE);
            case BLUE_ICE -> state(Blocks.BLUE_ICE);
            case COLUMN -> state(element == Element.EARTH ? layer(pos.getY()) : noise % 3 == 0 ? Blocks.SMOOTH_BASALT : Blocks.BASALT);
            case WATER -> state(Blocks.WATER);
            case LAVA -> state(Blocks.LAVA);
            case PLANT -> plant(element, noise, ground(element, noise));
        };
    }

    private static BlockState state(Block block) { return block.defaultBlockState(); }
    private static boolean band(BlockPos pos, int every) { return Math.floorMod(pos.getY() + RealmTerrain.noise(pos.getX() >> 2, pos.getZ() >> 2) % 3, every) < 2; }

    /** Coloured bands, like in the badlands. */
    private static Block layer(int y) {
        return switch (Math.floorMod(y, 11)) {
            case 0, 6 -> Blocks.DYED_TERRACOTTA.yellow();
            case 3 -> Blocks.DYED_TERRACOTTA.white();
            case 4, 9 -> Blocks.DYED_TERRACOTTA.orange();
            case 7 -> Blocks.DYED_TERRACOTTA.brown();
            default -> Blocks.TERRACOTTA;
        };
    }

    private static BlockState ground(Element element, int noise) {
        return state(switch (element) {
            case METAL -> noise % 5 < 2 ? Blocks.TUFF : noise % 5 == 2 ? Blocks.ANDESITE : Blocks.COARSE_DIRT;
            case WOOD -> noise % 4 == 0 ? Blocks.MOSS_BLOCK : Blocks.GRASS_BLOCK;
            case WATER -> noise % 9 == 0 ? Blocks.PACKED_ICE : Blocks.SNOW_BLOCK;
            case FIRE -> noise % 6 == 0 ? Blocks.NETHERRACK : noise % 6 < 3 ? Blocks.SMOOTH_BASALT : Blocks.BLACKSTONE;
            case EARTH -> noise % 5 == 0 ? Blocks.COARSE_DIRT : noise % 5 == 1 ? Blocks.DYED_TERRACOTTA.orange() : Blocks.TERRACOTTA;
        });
    }

    private static BlockState plant(Element element, int noise, BlockState below) {
        int kind = noise / 64 % 8;
        return state(switch (element) {
            case METAL -> below.is(Blocks.COARSE_DIRT) ? kind < 3 ? Blocks.DEAD_BUSH : Blocks.SHORT_DRY_GRASS : Blocks.AIR;
            case WOOD -> switch (kind) {
                case 0 -> Blocks.LILY_OF_THE_VALLEY;
                case 1 -> Blocks.FLOWERING_AZALEA;
                case 2, 3 -> Blocks.FERN;
                case 4 -> Blocks.BROWN_MUSHROOM;
                default -> Blocks.SHORT_GRASS;
            };
            case WATER -> Blocks.SNOW;
            case FIRE -> kind < 4 ? Blocks.DEAD_FIRE_CORAL_FAN : Blocks.AIR;
            case EARTH -> kind < 4 ? Blocks.DEAD_BUSH : Blocks.SHORT_DRY_GRASS;
        });
    }
}

package dev.endascended.design;

/** Every block the island is made of. Plain ids, so the whole design can be drawn and tested without the game. */
public enum B {
    NONE(""),                       // nothing drawn here, terrain decides
    AIR("air"),                     // carved open on purpose
    END_STONE("end_stone"),
    BRICK("end_stone_bricks"),
    PURPUR("purpur_block"),
    PILLAR("purpur_pillar[axis=y]"),
    OBSIDIAN("obsidian"),
    CRYING("crying_obsidian"),
    AMETHYST("amethyst_block"),
    BLACKBRICK("polished_blackstone_bricks"),
    POLBLACK("polished_blackstone"),
    BLACKSTONE("blackstone"),
    DTILE("deepslate_tiles"),
    DBRICK("deepslate_bricks"),
    BLACK("black_concrete"),
    PURPLE("purple_concrete"),
    PURPLE_TERRA("purple_terracotta"),
    PGLASS("purple_stained_glass"),
    MGLASS("magenta_stained_glass"),
    CGLASS("cyan_stained_glass"),
    LGLASS("light_blue_stained_glass"),
    FROG("pearlescent_froglight[axis=y]"),
    SEA("sea_lantern"),
    BONE("bone_block[axis=y]"),
    CALCITE("calcite"),
    SCULK("sculk"),
    TRUNK("basalt[axis=y]"),
    LEAVES("cherry_leaves[persistent=true,distance=7]"),
    SOUL_SOIL("soul_soil"),
    SOUL_FIRE("soul_fire"),
    CHAIN("iron_chain[axis=y]"),
    LANTERN("soul_lantern[hanging=true]"),
    ROD_UP("end_rod[facing=up]"),
    ROD_DOWN("end_rod[facing=down]"),
    CLUSTER("amethyst_cluster[facing=up]"),
    CLUSTER_DOWN("amethyst_cluster[facing=down]"),
    GILDED("gilded_blackstone"),
    BRICK_STAIR_W("end_stone_brick_stairs[facing=west]"),
    BRICK_STAIR_E("end_stone_brick_stairs[facing=east]"),
    BRICK_STAIR_N("end_stone_brick_stairs[facing=north]"),
    BRICK_STAIR_S("end_stone_brick_stairs[facing=south]"),
    PURPUR_STAIR_W("purpur_stairs[facing=west]"),
    PURPUR_STAIR_E("purpur_stairs[facing=east]"),
    BRICK_SLAB("end_stone_brick_slab[type=bottom]"),
    PURPUR_SLAB("purpur_slab[type=bottom]"),
    DTILE_SLAB("deepslate_tile_slab[type=bottom]"),
    CARPET("magenta_carpet"),
    PINK_CARPET("pink_carpet"),
    PINK("pink_concrete"),
    BASALT("smooth_basalt"),
    CHEST_E("chest[facing=east]"),
    CHEST_N("chest[facing=north]"),
    CHEST_S("chest[facing=south]"),
    CHORUS("chorus_flower");        // grown into a full plant by the game side

    public final String id;

    B(String id) {
        this.id = id;
    }

    public static final B[] ALL = values();
}

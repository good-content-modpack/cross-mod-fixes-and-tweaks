package com.goodcontent.crossmodfixes.compat.deepvoid;

import com.google.common.collect.ImmutableList;
import java.util.List;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;

/** Typed views implemented by actual field-alias Mixins; ordinary interfaces, not fake SDK types. */
public interface FleshTemplateMetadata {
    interface Template {
        List<StructureTemplate.Palette> cross_mod_fixes$palettes();
        List<StructureTemplate.StructureEntityInfo> cross_mod_fixes$entities();
    }
    interface Ignore { ImmutableList<Block> cross_mod_fixes$ignored(); }
    interface Region { int cross_mod_fixes$writeRadius(); }
}

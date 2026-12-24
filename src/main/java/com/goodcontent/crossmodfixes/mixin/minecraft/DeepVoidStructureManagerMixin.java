package com.goodcontent.crossmodfixes.mixin.minecraft;

import com.goodcontent.crossmodfixes.deepvoid.DeepVoidStructureLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.structure.StructureCheck;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = StructureManager.class, remap = false)
public abstract class DeepVoidStructureManagerMixin implements DeepVoidStructureLevel {
    // Retain the constructor's level without shadowing its name: Forge dev uses
    // 'level' while production uses 'f_220460_'. No registry or save data changes.
    @Unique private LevelAccessor cross_mod_fixes$level;

    @Inject(method = "<init>", at = @At("RETURN"), remap = false)
    private void cross_mod_fixes$captureLevel(LevelAccessor level, WorldOptions options,
            StructureCheck check, CallbackInfo callback) {
        cross_mod_fixes$level = level;
    }

    @Override public boolean cross_mod_fixes$isOverworld() {
        return cross_mod_fixes$level instanceof ServerLevelAccessor server
                && server.getLevel().dimension().equals(Level.OVERWORLD);
    }
}

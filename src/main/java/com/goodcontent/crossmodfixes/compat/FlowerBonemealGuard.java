package com.goodcontent.crossmodfixes.compat;

import com.goodcontent.crossmodfixes.BetterContentFixes;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.event.entity.player.BonemealEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = BetterContentFixes.MOD_ID)
public final class FlowerBonemealGuard {
    private static final ResourceLocation BUMBLEZONE = new ResourceLocation("the_bumblezone", "the_bumblezone");
    private FlowerBonemealGuard() {}

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onBonemeal(BonemealEvent event) {
        // The native flowers tag also contains food crops and tree foliage. Use the reviewed
        // decorative membership supplied by Cultivars; ordinary item placement is not intercepted.
        if (!event.getLevel().dimension().location().equals(BUMBLEZONE)
                && DecorativeFlowerPolicy.isDecorative(event.getBlock())) {
            // Forge's hook returns zero for DENY, which still executes the vanilla grow path.
            event.setCanceled(true);
        }
    }
}
